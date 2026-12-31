package com.maxaseel.mybudgetpro.activity

import android.net.Uri
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.view.updateLayoutParams
import androidx.viewpager2.widget.ViewPager2
import com.evernote.android.state.State
import com.google.android.material.appbar.AppBarLayout
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.dialog.ConfirmationDialogFragment
import com.maxaseel.mybudgetpro.dialog.ConfirmationDialogFragment.ConfirmationDialogListener
import com.maxaseel.mybudgetpro.dialog.MessageDialogFragment
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.fragment.CsvImportDataFragment
import com.maxaseel.mybudgetpro.fragment.CsvImportParseFragment
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.model.ContribFeatureNotAvailableException
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.viewmodel.AccountConfiguration
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel.Companion.KEY_HEADER_LINE_POSITION
import java.io.FileNotFoundException
import javax.inject.Inject
import org.apache.commons.csv.CSVRecord

class CsvImportActivity : TabbedActivity(), ConfirmationDialogListener {

    @State
    var mUsageRecorded = false

    @State
    var idle = true

    @Inject
    lateinit var repository: Repository

    private val csvImportViewModel: CsvImportViewModel by viewModels()

    private lateinit var onBackPressedCallback: OnBackPressedCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A collapsing app bar makes the pager taller than the visible area while expanded.
        binding.toolbar.updateLayoutParams<AppBarLayout.LayoutParams> { scrollFlags = 0 }
        supportActionBar?.title = getString(R.string.pref_import_title, "CSV")
        with(injector) {
            inject(csvImportViewModel)
            inject(this@CsvImportActivity)
        }
        onBackPressedCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                val currentItem = binding.viewPager.currentItem
                if (currentItem > 0) {
                    binding.viewPager.currentItem = currentItem - 1
                } else {
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, onBackPressedCallback)
        binding.viewPager.isUserInputEnabled = false
        binding.viewPager.registerOnPageChangeCallback(object :
            ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                onBackPressedCallback.isEnabled = position > 0
            }
        })
    }

    override fun dispatchCommand(command: Int, tag: Any?) = when {
        super.dispatchCommand(command, tag) -> true

        command == R.id.CLOSE_COMMAND -> {
            finish()
            true
        }

        else -> false
    }

    override fun doHome() {
        if (binding.viewPager.currentItem == 1) {
            binding.viewPager.currentItem = 0
        } else {
            super.doHome()
        }
    }

    override fun createFragment(position: Int) = when (position) {
        0 -> CsvImportParseFragment.newInstance()
        1 -> CsvImportDataFragment.newInstance()
        else -> throw IllegalArgumentException()
    }

    override fun getItemCount() = 2

    override fun getTitle(position: Int) = when (position) {
        0 -> getString(R.string.csv_setup_tab)
        1 -> getString(R.string.csv_review_tab)
        else -> throw IllegalArgumentException()
    }

    override fun onPositive(args: Bundle, checked: Boolean) {
        super.onPositive(args, checked)
        if (args.getInt(ConfirmationDialogFragment.KEY_COMMAND_POSITIVE) ==
            R.id.SET_HEADER_COMMAND
        ) {
            dataFragment!!.setHeader(args.getInt(KEY_HEADER_LINE_POSITION))
        }
    }

    private fun showProgress() {
        showProgressSnackBar(getString(R.string.pref_import_title, "CSV"))
        idle = false
        parseFragment?.onImportBusyChanged()
        dataFragment?.onImportBusyChanged()
    }

    private fun hideProgress() {
        dismissSnackBar()
        idle = true
        parseFragment?.onImportBusyChanged()
        dataFragment?.onImportBusyChanged()
    }

    fun parseFile(uri: Uri, delimiter: Char, encoding: String) {
        val source = parseFragment ?: return
        val settings = source.previewSettings() ?: return
        if (!idle) return
        csvImportViewModel.reviewSettings = null
        showProgress()
        csvImportViewModel.withAccountColumn = accountId == 0L
        csvImportViewModel.parseFile(
            uri,
            delimiter,
            encoding,
            source.statementCategory,
            source.selectedAccountLabel,
            accountId,
            source.keepStatementNotes
        ).observe(this) { result ->
            hideProgress()
            result.onSuccess {
                csvImportViewModel.reviewSettings = settings
                if (source.previewSettings() == settings) {
                    binding.viewPager.currentItem = 1
                } else {
                    showSnackBar(R.string.csv_review_settings_changed)
                }
            }.onFailure {
                showSnackBar(
                    when (it) {
                        is FileNotFoundException -> getString(
                            R.string.parse_error_file_not_found,
                            uri
                        )

                        else -> getString(R.string.parse_error_other_exception, it.message)
                    }
                )
            }
        }
    }

    // Keep the existing import dialog lifecycle and callbacks together.
    @Suppress("LongMethod")
    fun importData(dataSet: List<CSVRecord>, columnToFieldMap: IntArray, discardedRows: Int) {
        if (!idle || dataSet.isEmpty()) return
        val source = parseFragment ?: return
        val settings = source.previewSettings()
        val uri = source.uri
        if (settings == null || settings != csvImportViewModel.reviewSettings ||
            uri == null || uri != csvImportViewModel.uri
        ) {
            binding.viewPager.currentItem = 0
            showSnackBar(R.string.csv_review_settings_changed)
            return
        }
        val accountId = source.getSelectedAccountId()
        if (source.needsImportCurrency) {
            val reviewed = csvImportViewModel.dataFlow.value
            source.chooseImportCurrency { selected ->
                val updated = source.previewSettings()
                val unchanged = updated != null && updated.size == settings.size &&
                    updated.indices.all { it == 2 || updated[it] == settings[it] } &&
                    updated[2] == selected && !source.needsImportCurrency &&
                    csvImportViewModel.dataFlow.value === reviewed && idle
                if (unchanged) {
                    csvImportViewModel.reviewSettings = updated
                    importData(dataSet, columnToFieldMap, discardedRows)
                } else if (!isFinishing && !isDestroyed) {
                    binding.viewPager.currentItem = 0
                    showSnackBar(R.string.csv_review_settings_changed)
                }
            }
            return
        }
        run {
            showProgress()
            csvImportViewModel.importData(
                dataSet,
                columnToFieldMap,
                source.dateFormat,
                source.autoFillCategories,
                AccountConfiguration(accountId, source.getSelectedCurrency(), source.accountType),
                uri,
                source.ignoreExistingTransactions
            ).observe(this) { result ->
                hideProgress()
                result.onSuccess { resultList ->
                    if (!mUsageRecorded) {
                        recordUsage(ContribFeature.CSV_IMPORT)
                        mUsageRecorded = true
                    }
                    val msg = StringBuilder()
                    if (discardedRows > 0) {
                        msg.append(
                            " ${
                                getString(
                                    R.string.csv_import_records_discarded,
                                    discardedRows
                                )
                            }"
                        )
                    }
                    msg.append(
                        resultList.joinToString(" ") {
                            resources.getQuantityString(
                                R.plurals.import_transactions_result,
                                it.successCount,
                                it.successCount,
                                it.label
                            )
                        }
                    )
                    val skipped = resultList.sumOf { it.skippedCount }
                    if (skipped > 0) {
                        msg.append("\n").append(getString(R.string.csv_duplicates_skipped, skipped))
                    }

                    showMessage(
                        msg,
                        neutral = MessageDialogFragment.nullButton(R.string.button_label_continue),
                        positive = MessageDialogFragment.Button(
                            R.string.button_label_close,
                            R.id.CLOSE_COMMAND,
                            null
                        )
                    )
                }.onFailure {
                    if (it !is ContribFeatureNotAvailableException) {
                        CrashHandler.report(it)
                    }
                    showSnackBar(it.message ?: it.javaClass.simpleName)
                }
            }
        }
    }

    val reviewAllowsDuplicates: Boolean
        get() = csvImportViewModel.reviewSettings?.lastOrNull()?.toBoolean() == true

    private val dataFragment: CsvImportDataFragment?
        get() = supportFragmentManager.findFragmentByTag(
            mSectionsPagerAdapter.getFragmentName(1)
        ) as CsvImportDataFragment?

    private val parseFragment: CsvImportParseFragment?
        get() = supportFragmentManager.findFragmentByTag(
            mSectionsPagerAdapter.getFragmentName(0)
        ) as? CsvImportParseFragment

    val accountId: Long
        get() {
            return parseFragment!!.getSelectedAccountId()
        }

    val currency: String
        get() = parseFragment!!.getSelectedCurrency()

    val dateFormat: QifDateFormat
        get() {
            return parseFragment!!.dateFormat
        }

    val accountType: AccountType
        get() {
            return parseFragment!!.accountType
        }
}
