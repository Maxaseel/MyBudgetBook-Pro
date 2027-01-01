/*   This file is part of My Expenses.
 *   My Expenses is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU General Public License as published by
 *   the Free Software Foundation, either version 3 of the License, or
 *   (at your option) any later version.
 *
 *   My Expenses is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU General Public License for more details.
 *
 *   You should have received a copy of the GNU General Public License
 *   along with My Expenses.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.maxaseel.mybudgetpro.dialog

import android.app.DatePickerDialog
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.content.DialogInterface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.CompoundButton
import android.widget.EditText
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.IdRes
import androidx.appcompat.app.AlertDialog
import androidx.core.os.BundleCompat
import androidx.core.text.HtmlCompat
import androidx.core.view.isVisible
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.appbar.MaterialToolbar
import java.io.Serializable
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.util.AmountDisplay
import com.maxaseel.mybudgetpro.util.InputMediaFolder
import com.maxaseel.mybudgetpro.util.ExportFolder
import com.maxaseel.mybudgetpro.activity.BaseMyExpenses
import com.maxaseel.mybudgetpro.activity.PickCategoryContract
import com.maxaseel.mybudgetpro.databinding.ExportDialogBinding
import com.maxaseel.mybudgetpro.export.AbstractExporter.Companion.ENCODING_LATIN_1
import com.maxaseel.mybudgetpro.export.AbstractExporter.Companion.ENCODING_UTF_8
import com.maxaseel.mybudgetpro.export.AbstractExporter.Companion.ENCODING_UTF_8_BOM
import com.maxaseel.mybudgetpro.export.CSV_DATE_DISPLAY_FORMAT
import com.maxaseel.mybudgetpro.export.PdfHeaderStyle
import com.maxaseel.mybudgetpro.export.PdfColumn
import com.maxaseel.mybudgetpro.export.XlsxColumn
import com.maxaseel.mybudgetpro.export.restoreXlsxCategories
import com.maxaseel.mybudgetpro.export.xlsxHasAllColumns
import com.maxaseel.mybudgetpro.export.defaultPdfColumns
import com.maxaseel.mybudgetpro.export.defaultXlsxColumns
import com.maxaseel.mybudgetpro.export.pdfExportIsReady
import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.model.canResetAfterExport
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.preference.enumValueOrDefault
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.HOME_AGGREGATE_ID
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_FLAG
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.filter.DateCriterion
import com.maxaseel.mybudgetpro.provider.filter.AndCriterion
import com.maxaseel.mybudgetpro.provider.filter.CategoryCriterion
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.provider.filter.ExportTextCriterion
import com.maxaseel.mybudgetpro.provider.filter.ExportTextField
import com.maxaseel.mybudgetpro.provider.filter.Operation
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.useAndMapToList
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_EXPORT_DIRECTORY
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_EXPORT_PERIOD
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_EXPORT_ACCOUNTS
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_EXPORT_FILTER
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_EXPORT_NEWEST_FIRST
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_PDF_COLUMNS
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_XLSX_COLUMNS
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_PDF_HEADER_COLOR
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_PDF_HEADER_SIZE
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.timeFormatterPattern
import com.maxaseel.mybudgetpro.util.ui.configurePopupAnchor
import com.maxaseel.mybudgetpro.util.ui.postScrollToBottom
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.EXPORT_HANDLE_DELETED_CREATE_HELPER
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.EXPORT_HANDLE_DELETED_DO_NOTHING
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.EXPORT_HANDLE_DELETED_UPDATE_BALANCE
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_DATE_FORMAT
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_DECIMAL_SEPARATOR
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_DELETE_P
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_DELIMITER
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_ENCODING
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_EXPORT_HANDLE_DELETED
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_FILE_NAME
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_FORMAT
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_MERGE_P
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_NOT_YET_EXPORTED_P
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_TIME_FORMAT

class ExportDialogFragment :
    DialogViewBinding<ExportDialogBinding>(),
    DialogInterface.OnClickListener {

    override val fullScreenIfNotLarge = true

    private var selectedFormat = ExportFormat.CSV
    private var otherDateFormat: String? = null
    private var csvDateActive = false
    private var fromDate: LocalDate? = null
    private var untilDate: LocalDate? = null
    private var exportFolder: Uri? = null
    private var category: CategoryCriterion? = null
    private var selectedAccounts: LongArray? = null
    private var selectedAccountLabels: String? = null
    private var newestFirst = false
    private var pdfColumns: List<PdfColumn> = defaultPdfColumns
    private var xlsxColumns: List<XlsxColumn> = defaultXlsxColumns
    private var pdfColumnsConfirmed = false
    private var pdfHeaderColor = PdfHeaderStyle.DEFAULT_COLOR
    private var pdfHeaderSize = PdfHeaderStyle.DEFAULT_FONT_SIZE

    private val selectCategories = registerForActivityResult(PickCategoryContract()) { result ->
        val selected = result as? CategoryCriterion
        if (selected != null) {
            category = selected
            updateFilterDisplay()
        }
    }

    private val selectExportFolder = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching { ExportFolder.remember(requireContext(), uri) }
                .onSuccess {
                    exportFolder = uri
                    updateFolderDisplay()
                }
                .onFailure { showSnackBar(R.string.export_folder_access_error) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_FROM, fromDate?.toString())
        outState.putString(STATE_UNTIL, untilDate?.toString())
        outState.putParcelable(KEY_EXPORT_DIRECTORY, exportFolder)
        outState.putString(KEY_FORMAT, selectedFormat.name)
        outState.putParcelable(STATE_CATEGORY, category)
        outState.putLongArray(STATE_ACCOUNTS, selectedAccounts)
        outState.putString(STATE_ACCOUNT_LABELS, selectedAccountLabels)
        outState.putBoolean(KEY_EXPORT_NEWEST_FIRST, newestFirst)
        outState.putStringArray(KEY_PDF_COLUMNS, pdfColumns.map { it.name }.toTypedArray())
        outState.putStringArray(KEY_XLSX_COLUMNS, xlsxColumns.map { it.name }.toTypedArray())
        outState.putBoolean(STATE_XLSX_SEPARATE_CATEGORIES, true)
        outState.putBoolean(STATE_PDF_COLUMNS_CONFIRMED, pdfColumnsConfirmed)
        outState.putInt(KEY_PDF_HEADER_COLOR, pdfHeaderColor)
        outState.putInt(KEY_PDF_HEADER_SIZE, pdfHeaderSize)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (requireActivity().application as MyApplication).appComponent.inject(this)
    }

    fun getAccountInfo() =
        BundleCompat.getSerializable(requireArguments(), KEY_DATA, AccountInfo::class.java)!!

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val accountInfo = getAccountInfo()
        var allP = false
        var warningText: String
        val fileName: String
        val now = SimpleDateFormat("yyyMMdd-HHmmss", Locale.US)
            .format(Date())
        val builder = initBuilder {
            ExportDialogBinding.inflate(it)
        }

        when (accountInfo.id) {
            HOME_AGGREGATE_ID -> {
                allP = true
                warningText = getString(R.string.warning_reset_account_all, "")
                fileName = "export-$now"
            }

            0L -> {
                allP = true
                when (AccountGrouping.valueOf(accountInfo.aggregate!!.first)) {
                    AccountGrouping.CURRENCY -> {
                        fileName = "export-${accountInfo.currency}-$now"
                        warningText =
                            getString(
                                R.string.warning_reset_account_all,
                                " (${accountInfo.currency})"
                            )
                    }

                    AccountGrouping.FLAG -> {
                        val (flag, id) = accountInfo.aggregate.second!!
                        fileName = "export-FLAG-$id-$now"
                        warningText =
                            getString(R.string.warning_reset_account_all, " ($flag)")
                    }

                    AccountGrouping.NONE -> {
                        warningText = getString(R.string.warning_reset_account_all, "")
                        fileName = "export-$now"
                    }

                    AccountGrouping.TYPE -> {
                        val (type, id) = accountInfo.aggregate.second!!
                        fileName = "export-TYPE-$id-$now"
                        warningText =
                            getString(R.string.warning_reset_account_all, " ($type)")
                    }
                }
            }

            else -> {
                if (accountInfo.id < 0L) {
                    allP = true
                    fileName = "export-${accountInfo.currency}-$now"
                    warningText =
                        getString(R.string.warning_reset_account_all, " (${accountInfo.currency})")
                } else {
                    fileName = Utils.escapeForFileName(accountInfo.label) + "-" + now
                    warningText = getString(R.string.warning_reset_account)
                }
            }
        }
        if (accountInfo.isFiltered) {
            dialogView.findViewById<View>(R.id.with_filter).isVisible = true
            warningText = getString(R.string.warning_reset_account_matched)
        }

        selectedFormat = savedInstanceState?.getString(KEY_FORMAT)?.let { ExportFormat.valueOf(it) }
            ?: prefHandler.enumValueOrDefault(PrefKey.EXPORT_FORMAT, ExportFormat.CSV)
        fromDate = savedInstanceState?.getString(STATE_FROM)?.let(LocalDate::parse)
        untilDate = savedInstanceState?.getString(STATE_UNTIL)?.let(LocalDate::parse)
        exportFolder = savedInstanceState?.let {
            BundleCompat.getParcelable(it, KEY_EXPORT_DIRECTORY, Uri::class.java)
        } ?: ExportFolder.uri(requireContext())
        category = savedInstanceState?.let { BundleCompat.getParcelable(it, STATE_CATEGORY, CategoryCriterion::class.java) }
        selectedAccounts = savedInstanceState?.getLongArray(STATE_ACCOUNTS)
        selectedAccountLabels = savedInstanceState?.getString(STATE_ACCOUNT_LABELS)
        newestFirst = savedInstanceState?.getBoolean(KEY_EXPORT_NEWEST_FIRST) ?: false
        pdfColumns = savedInstanceState?.getStringArray(KEY_PDF_COLUMNS)?.mapNotNull { name ->
            PdfColumn.entries.firstOrNull { it.name == name }
        } ?: defaultPdfColumns
        xlsxColumns = savedInstanceState?.getStringArray(KEY_XLSX_COLUMNS)?.mapNotNull { name ->
            XlsxColumn.entries.firstOrNull { it.name == name }
        }?.let { restoreXlsxCategories(it, !savedInstanceState.getBoolean(STATE_XLSX_SEPARATE_CATEGORIES)) }
            ?: defaultXlsxColumns
        pdfColumnsConfirmed = savedInstanceState?.getBoolean(STATE_PDF_COLUMNS_CONFIRMED) ?: false
        pdfHeaderColor = savedInstanceState?.getInt(KEY_PDF_HEADER_COLOR, PdfHeaderStyle.DEFAULT_COLOR) ?: PdfHeaderStyle.DEFAULT_COLOR
        pdfHeaderSize = savedInstanceState?.getInt(KEY_PDF_HEADER_SIZE, PdfHeaderStyle.DEFAULT_FONT_SIZE) ?: PdfHeaderStyle.DEFAULT_FONT_SIZE
        binding.exportPdfHeaderColor.setOnClickListener { choosePdfHeaderColor() }
        binding.exportPdfHeaderSize.setOnClickListener { choosePdfHeaderSize() }
        updatePdfHeaderStyle()
        binding.format.setOnClickListener {
            val formats = listOf(ExportFormat.CSV, ExportFormat.XLSX, ExportFormat.HTML,
                ExportFormat.PDF, ExportFormat.PDF_SUMMARY, ExportFormat.QIF, ExportFormat.JSON)
            val choices = formats.map { formatLabel(it) }.toTypedArray()
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pref_export_format_title)
                .setSingleChoiceItems(choices, formats.indexOf(selectedFormat)) { picker, index ->
                    val wasCsv = selectedFormat == ExportFormat.CSV
                    selectedFormat = formats[index]
                    if (wasCsv != (selectedFormat == ExportFormat.CSV)) {
                        val separator = if (selectedFormat == ExportFormat.CSV) {
                            prefHandler.getInt("csv_export_decimal_separator", ','.code).toChar()
                        } else {
                            prefHandler.getInt(KEY_DECIMAL_SEPARATOR, Utils.getDefaultDecimalSeparator().code).toChar()
                        }
                        binding.separator.check(if (separator == ',') R.id.comma else R.id.dot)
                    }
                    updateFormatControls()
                    picker.dismiss()
                    if ((selectedFormat == ExportFormat.PDF || selectedFormat == ExportFormat.PDF_SUMMARY) && !pdfColumnsConfirmed) {
                        binding.exportPdfColumns.post { if (isAdded) showPdfColumns() }
                    } else if (selectedFormat == ExportFormat.XLSX) {
                        binding.exportXlsxColumns.post { if (isAdded) showXlsxColumns() }
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        binding.exportFolder.setOnClickListener { selectExportFolder.launch(exportFolder) }
        binding.exportSort.text = getString(if (newestFirst) R.string.export_date_newest else R.string.export_date_oldest)
        binding.exportSort.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.export_sort_per_account)
                .setSingleChoiceItems(arrayOf(getString(R.string.export_date_oldest), getString(R.string.export_date_newest)), if (newestFirst) 1 else 0) { picker, index ->
                    newestFirst = index == 1
                    binding.exportSort.text = getString(if (newestFirst) R.string.export_date_newest else R.string.export_date_oldest)
                    picker.dismiss()
                }.setNegativeButton(android.R.string.cancel, null).show()
        }
        binding.exportCategories.setOnClickListener {
            if (category == null) selectCategories.launch(null to null)
            else MaterialAlertDialogBuilder(requireContext())
                .setItems(arrayOf(getString(R.string.select), getString(R.string.export_clear_filter))) { _, index ->
                    if (index == 0) selectCategories.launch(null to category)
                    else { category = null; updateFilterDisplay() }
                }.show()
        }
        binding.exportAccounts.setOnClickListener { chooseAccounts() }
        binding.exportPdfColumns.setOnClickListener { showPdfColumns() }
        binding.exportXlsxColumns.setOnClickListener { showXlsxColumns() }
        val filterWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = updateResetAvailability()
            override fun afterTextChanged(s: Editable?) = Unit
        }
        binding.exportName.addTextChangedListener(filterWatcher)
        binding.exportReference.addTextChangedListener(filterWatcher)
        updateFilterDisplay()
        updateFolderDisplay()
        binding.exportFromDate.setOnClickListener { pickDate(true) }
        binding.exportUntilDate.setOnClickListener { pickDate(false) }
        binding.exportToday.setOnClickListener {
            LocalDate.now().let { setPeriod(it, it) }
        }
        binding.exportMonth.setOnClickListener {
            val start = LocalDate.now().withDayOfMonth(1)
            setPeriod(start, start.plusMonths(1).minusDays(1))
        }
        binding.exportYear.setOnClickListener {
            val start = LocalDate.now().withDayOfYear(1)
            setPeriod(start, start.plusYears(1).minusDays(1))
        }
        updatePeriodDisplay()

        class DateFormatWatcher(val editText: EditText) : TextWatcher {
            override fun afterTextChanged(s: Editable) {
                try {
                    DateTimeFormatter.ofPattern(s.toString())
                    editText.error = null
                } catch (_: IllegalArgumentException) {
                    editText.error = getString(R.string.date_format_illegal)
                }
                configureButton()
            }

            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
        }

        val dateFormat = prefHandler.getString(PREF_KEY_EXPORT_DATE_FORMAT, "")
            ?.takeIf {
                it.isNotEmpty() && (
                    try {
                        DateTimeFormatter.ofPattern(it)
                    } catch (_: IllegalArgumentException) {
                        null
                    }
                    ) != null
            } ?: DateTimeFormatterBuilder.getLocalizedDateTimePattern(
            FormatStyle.SHORT,
            null,
            IsoChronology.INSTANCE,
            Locale.getDefault()
        )
        binding.dateFormat.setText(dateFormat)
        binding.dateFormat.addTextChangedListener(DateFormatWatcher(binding.dateFormat))

        val timeFormat = prefHandler.getString(PREF_KEY_EXPORT_TIME_FORMAT, "")
            ?.takeIf {
                it.isNotEmpty() && (
                    try {
                        DateTimeFormatter.ofPattern(it)
                    } catch (_: IllegalArgumentException) {
                        null
                    }
                    ) != null
            } ?: requireContext().timeFormatterPattern
        binding.timeFormat.setText(timeFormat)
        binding.timeFormat.addTextChangedListener(DateFormatWatcher(binding.timeFormat))
        configureDateTimeFormat()

        binding.fileName.setText(fileName)
        binding.fileName.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable) {
                var error = 0
                if (s.toString().isNotEmpty()) {
                    if (s.toString().indexOf('/') > -1) {
                        error = R.string.slash_forbidden_in_filename
                    }
                } else {
                    error = R.string.required
                }
                binding.fileName.error = if (error != 0) getString(error) else null
                configureButton()
            }

            override fun beforeTextChanged(
                s: CharSequence,
                start: Int,
                count: Int,
                after: Int
            ) {
            }

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
        })
        binding.fileName.filters = arrayOf(
            InputFilter { source: CharSequence, start: Int, end: Int, _: Spanned?, _: Int, _: Int ->
                val sb = StringBuilder(end - start)
                for (i in start until end) {
                    val c = source[i]
                    val type = Character.getType(c)
                    if (type != Character.SURROGATE.toInt() &&
                        type != Character.OTHER_SYMBOL.toInt()
                    ) {
                        sb.append(c)
                    }
                }
                sb
            }
        )

        val encoding = prefHandler.getString(PREF_KEY_EXPORT_ENCODING, ENCODING_UTF_8)
        binding.Encoding.check(
            when (encoding) {
                ENCODING_UTF_8_BOM -> R.id.utf8_bom
                ENCODING_LATIN_1 -> R.id.iso88591
                else -> R.id.utf8
            }
        )

        updateFormatControls()

        val delimiter = prefHandler.getInt(KEY_DELIMITER, ';'.code)
            .toChar()

        @IdRes val delimiterButtonResId = when (delimiter) {
            ';' -> R.id.delimiter_semicolon
            '\t' -> R.id.delimiter_tab
            ',' -> R.id.delimiter_comma
            else -> R.id.delimiter_comma
        }
        binding.Delimiter.check(delimiterButtonResId)
        updateDelimiterDisplay()
        binding.exportDelimiter.setOnClickListener {
            val choices = arrayOf(",", ";", getString(R.string.delimiter_tab))
            val current = when (binding.Delimiter.checkedButtonId) {
                R.id.delimiter_semicolon -> 1
                R.id.delimiter_tab -> 2
                else -> 0
            }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pref_csv_import_delimiter)
                .setSingleChoiceItems(choices, current) { picker, index ->
                    binding.Delimiter.check(when (index) {
                        1 -> R.id.delimiter_semicolon
                        2 -> R.id.delimiter_tab
                        else -> R.id.delimiter_comma
                    })
                    updateDelimiterDisplay()
                    picker.dismiss()
                }.setNegativeButton(android.R.string.cancel, null).show()
        }
        val separator = prefHandler.getInt(
            if (selectedFormat == ExportFormat.CSV) "csv_export_decimal_separator" else KEY_DECIMAL_SEPARATOR,
            (if (selectedFormat == ExportFormat.CSV) ',' else Utils.getDefaultDecimalSeparator()).code
        )
            .toChar()
        binding.separator.check(if (separator == ',') R.id.comma else R.id.dot)

        if (savedInstanceState == null) {
            when (
                prefHandler.getInt(
                    KEY_EXPORT_HANDLE_DELETED,
                    EXPORT_HANDLE_DELETED_CREATE_HELPER
                )
            ) {
                EXPORT_HANDLE_DELETED_UPDATE_BALANCE -> {
                    binding.handleDeleted.check(R.id.update_balance)
                }

                EXPORT_HANDLE_DELETED_CREATE_HELPER -> {
                    binding.handleDeleted.check(R.id.create_helper)
                }
            }
        }
        if (accountInfo.cannotResetConditions.isEmpty()) {
            binding.exportDelete.setOnCheckedChangeListener { _, isChecked ->
                configure(isChecked)
                if (isChecked) {
                    binding.root.postScrollToBottom()
                }
                (dialog as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).setText(
                    if (isChecked) R.string.menu_reset else R.string.menu_export
                )
            }
        } else {
            binding.exportDelete.isEnabled = false
            binding.exportDeleteDisabledText.isVisible = true
            binding.exportDeleteDisabledText.text = accountInfo.cannotResetConditions.joinToString {
                getString(it)
            }
        }
        if (accountInfo.hasExported) {
            binding.exportNotYetExported.isChecked = true
            binding.exportNotYetExported.isVisible = true
        }
        binding.warningReset.text = warningText
        if (allP) {
            val mergeAccounts = prefHandler.getBoolean(KEY_MERGE_P, false)
            setFileNameLabel(false)
            binding.mergeAccounts.isVisible = true
            binding.mergeAccounts.setOnCheckedChangeListener {
                    _: CompoundButton?,
                    isChecked: Boolean
                ->
                setFileNameLabel(
                    isChecked
                )
            }
            binding.mergeAccounts.isChecked = mergeAccounts
        }

        binding.DateFormatHelp.configurePopupAnchor(
            infoText = this.buildDateFormatHelpText(
                dateFormat = true,
                timeFormat = !splitDateTimeConfigured
            )
        )
        if (splitDateTimeConfigured) {
            binding.TimeFormatHelp.configurePopupAnchor(
                infoText = this.buildDateFormatHelpText(dateFormat = false, timeFormat = true)
            )
        }

        val toolbar = MaterialToolbar(requireContext()).apply {
            title = getString(R.string.export_screen_title)
            setNavigationIcon(R.drawable.ic_menu_back)
            setNavigationOnClickListener { dismiss() }
            menu.add(android.R.string.cancel).setIcon(R.drawable.ic_menu_close_clear_cancel).apply {
                setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
                setOnMenuItemClickListener { dismiss(); true }
            }
        }
        builder.setCustomTitle(toolbar).setPositiveButton(R.string.menu_export, this)
        return builder.create()
    }

    private val splitDateTimeConfigured: Boolean
        get() = prefHandler.getBoolean(PrefKey.CSV_EXPORT_SPLIT_DATE_TIME, false)

    private val splitDateTimeActive: Boolean
        get() = splitDateTimeConfigured && selectedFormat == ExportFormat.CSV

    private fun configureDateTimeFormat() {
        binding.TimeFormatRow.isVisible = splitDateTimeActive
    }

    private fun setFileNameLabel(oneFile: Boolean) {
        binding.fileNameLabel.setText(if (oneFile) R.string.file_name else R.string.folder_name)
    }

    private fun buildDateFormatHelpText(dateFormat: Boolean, timeFormat: Boolean): CharSequence {
        val letters = buildList {
            if (dateFormat) {
                addAll(resources.getStringArray(R.array.help_ExportDialog_date_format_letters))
            }
            if (timeFormat) {
                addAll(resources.getStringArray(R.array.help_ExportDialog_time_format_letters))
            }
        }
        val components = buildList {
            if (dateFormat) {
                addAll(resources.getStringArray(R.array.help_ExportDialog_date_format_components))
            }
            if (timeFormat) {
                addAll(resources.getStringArray(R.array.help_ExportDialog_time_format_components))
            }
        }
        val sb = StringBuilder()
        for (i in letters.indices) {
            sb.append(letters[i])
            sb.append(" => ")
            sb.append(components[i])
            if (i < letters.size - 1) sb.append(", ") else sb.append(". ")
        }
        return TextUtils.concat(
            sb,
            HtmlCompat.fromHtml(
                getString(
                    R.string.help_ExportDialog_date_format,
                    "https://developer.android.com/reference/java/time/format/DateTimeFormatter"
                ),
                HtmlCompat.FROM_HTML_MODE_LEGACY
            )
        )
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        if (activity == null) {
            return
        }
        val accountInfo = getAccountInfo()
        val format = selectedFormat
        if (!isPeriodValid()) return
        if (!pdfExportIsReady(format, pdfColumns, pdfColumnsConfirmed)) return
        if (format == ExportFormat.XLSX && xlsxColumns.isEmpty()) return
        val dateFormat = binding.dateFormat.text.toString()
        val timeFormat = binding.timeFormat.text.toString()
        val decimalSeparator = if (binding.separator.checkedButtonId == R.id.dot) '.' else ','
        val delimiter = when (binding.Delimiter.checkedButtonId) {
            R.id.delimiter_tab -> {
                '\t'
            }

            R.id.delimiter_semicolon -> {
                ';'
            }

            else -> {
                ','
            }
        }
        val handleDeleted = when (binding.handleDeleted.checkedButtonId) {
            R.id.update_balance -> {
                EXPORT_HANDLE_DELETED_UPDATE_BALANCE
            }

            R.id.create_helper -> {
                EXPORT_HANDLE_DELETED_CREATE_HELPER
            }

            else -> {
                EXPORT_HANDLE_DELETED_DO_NOTHING
            }
        }
        val encoding = when (binding.Encoding.checkedButtonId) {
            R.id.utf8_bom -> ENCODING_UTF_8_BOM
            R.id.iso88591 -> ENCODING_LATIN_1
            else -> ENCODING_UTF_8
        }
        with(prefHandler) {
            putString(PrefKey.EXPORT_FORMAT, format.name)
            if (format != ExportFormat.CSV) putString(PREF_KEY_EXPORT_DATE_FORMAT, dateFormat)
            if (splitDateTimeActive) {
                putString(PREF_KEY_EXPORT_TIME_FORMAT, timeFormat)
            }
            putString(PREF_KEY_EXPORT_ENCODING, encoding)
            putInt(if (format == ExportFormat.CSV) "csv_export_decimal_separator" else KEY_DECIMAL_SEPARATOR, decimalSeparator.code)
            putInt(KEY_DELIMITER, delimiter.code)
            putInt(KEY_EXPORT_HANDLE_DELETED, handleDeleted)
        }
        (requireActivity() as BaseMyExpenses<*>).startExport(
            Bundle().apply {
                putInt(
                    ConfirmationDialogFragment.KEY_COMMAND_POSITIVE,
                    R.id.START_EXPORT_COMMAND
                )
                if (accountInfo.id > 0) {
                    putLong(KEY_ROWID, accountInfo.id)
                } else {
                    if (accountInfo.id != HOME_AGGREGATE_ID) {
                        if (accountInfo.id < 0) {
                            putString(KEY_CURRENCY, accountInfo.currency)
                        } else {
                            when (AccountGrouping.valueOf(accountInfo.aggregate!!.first)) {
                                AccountGrouping.CURRENCY -> {
                                    putString(KEY_CURRENCY, accountInfo.currency)
                                }

                                AccountGrouping.FLAG -> {
                                    putLong(KEY_FLAG, accountInfo.aggregate.second!!.second!!)
                                }

                                AccountGrouping.NONE -> {}

                                AccountGrouping.TYPE -> {
                                    putLong(KEY_TYPE, accountInfo.aggregate.second!!.second!!)
                                }
                            }
                        }
                    }
                    val mergeAccounts = binding.mergeAccounts.isChecked
                    putBoolean(KEY_MERGE_P, mergeAccounts)
                    prefHandler.putBoolean(KEY_MERGE_P, mergeAccounts)
                }
                selectedAccounts?.let { putLongArray(KEY_EXPORT_ACCOUNTS, it) }
                if (selectedAccounts != null && accountInfo.id > 0L) {
                    putBoolean(KEY_MERGE_P, binding.mergeAccounts.isChecked)
                }
                val extraFilters = buildSet<Criterion> {
                    binding.exportName.text?.toString()?.trim()?.takeIf(String::isNotEmpty)?.let {
                        add(ExportTextCriterion(it, ExportTextField.NAME))
                    }
                    binding.exportReference.text?.toString()?.trim()?.takeIf(String::isNotEmpty)?.let {
                        add(ExportTextCriterion(it, ExportTextField.REFERENCE))
                    }
                    category?.let(::add)
                }
                if (extraFilters.isNotEmpty()) {
                    putParcelable(KEY_EXPORT_FILTER, if (extraFilters.size == 1) extraFilters.single() else AndCriterion(extraFilters))
                }
                putBoolean(KEY_EXPORT_NEWEST_FIRST, newestFirst)
                if (format == ExportFormat.PDF || format == ExportFormat.PDF_SUMMARY) {
                    putStringArray(KEY_PDF_COLUMNS, pdfColumns.map { it.name }.toTypedArray())
                    putInt(KEY_PDF_HEADER_COLOR, pdfHeaderColor)
                    putInt(KEY_PDF_HEADER_SIZE, pdfHeaderSize)
                }
                if (format == ExportFormat.XLSX) {
                    putStringArray(KEY_XLSX_COLUMNS, xlsxColumns.map { it.name }.toTypedArray())
                }
                putSerializable(KEY_FORMAT, format)
                putParcelable(KEY_EXPORT_DIRECTORY, chosenExportFolder())
                putParcelable(KEY_EXPORT_PERIOD, exportPeriodCriterion(fromDate, untilDate))
                putBoolean(
                    KEY_DELETE_P,
                    canResetAfterExport(format, hasPeriod(), hasExtraFilters() || hasPartialXlsx()) &&
                        binding.exportDelete.isChecked
                )
                putBoolean(KEY_NOT_YET_EXPORTED_P, binding.exportNotYetExported.isChecked)
                putString(KEY_DATE_FORMAT, dateFormat)
                if (splitDateTimeActive) {
                    putString(KEY_TIME_FORMAT, timeFormat)
                }
                putChar(KEY_DECIMAL_SEPARATOR, decimalSeparator)
                putString(KEY_ENCODING, encoding)
                putInt(KEY_EXPORT_HANDLE_DELETED, handleDeleted)
                putString(KEY_FILE_NAME, binding.fileName.text.toString())
                putChar(KEY_DELIMITER, delimiter)
            }
        )
    }

    /*
     * if we are in the situation, where there are already exported transactions
     * we suggest to the user the default of again exporting without deleting
     * but if the user now changes to deleting, we enforce a complete export/reset
     * since a partial deletion of only transactions not yet exported would
     * lead to an inconsistent state
     */
    private fun configure(delete: Boolean) {
        binding.exportNotYetExported.isEnabled = !delete
        binding.exportNotYetExported.isChecked = !delete
        binding.warningReset.isVisible = delete
        binding.handleDeleted.isVisible = delete
    }

    private fun updateFormatControls() {
        binding.format.text = formatLabel(selectedFormat)
        updateFolderDisplay()
        val csv = selectedFormat == ExportFormat.CSV
        if (csv && !csvDateActive) {
            otherDateFormat = binding.dateFormat.text.toString()
            binding.dateFormat.setText(CSV_DATE_DISPLAY_FORMAT)
            csvDateActive = true
        } else if (!csv && csvDateActive) {
            binding.dateFormat.setText(otherDateFormat.orEmpty())
            csvDateActive = false
        }
        binding.dateFormat.isEnabled = !csv
        binding.DateFormatHelp.isVisible = !csv
        binding.DateFormatLabel.setText(if (csv) R.string.csv_export_date_label else R.string.date_format)
        if (csv && binding.Encoding.checkedButtonId == R.id.iso88591) {
            binding.Encoding.check(R.id.utf8)
        }
        binding.iso88591.isEnabled = !csv
        binding.DelimiterRow.isVisible = csv
        val isPdf = selectedFormat == ExportFormat.PDF || selectedFormat == ExportFormat.PDF_SUMMARY
        binding.exportDecimalSeparatorRow.isVisible = selectedFormat != ExportFormat.XLSX &&
            (selectedFormat !in listOf(ExportFormat.CSV, ExportFormat.HTML, ExportFormat.PDF,
                ExportFormat.PDF_SUMMARY) || AmountDisplay.read(prefHandler) == null)
        binding.exportPdfColumns.isVisible = isPdf
        binding.exportXlsxColumns.isVisible = selectedFormat == ExportFormat.XLSX
        binding.exportPdfHeaderColor.isVisible = isPdf
        binding.exportPdfHeaderSize.isVisible = isPdf
        binding.utf8Bom.isVisible = csv
        if (!csv && binding.Encoding.checkedButtonId == R.id.utf8_bom) {
            binding.Encoding.check(R.id.utf8)
        }
        configureDateTimeFormat()
        updateResetAvailability()
        configureButton()
    }

    private fun formatLabel(format: ExportFormat) = when (format) {
        ExportFormat.XLSX -> "Excel"
        ExportFormat.PDF_SUMMARY -> getString(R.string.export_pdf_summary)
        else -> format.name
    }

    private fun chosenExportFolder(): Uri? = exportFolder ?: if (
        selectedFormat == ExportFormat.PDF || selectedFormat == ExportFormat.PDF_SUMMARY
    ) InputMediaFolder.uri(requireContext()) else null

    private fun updateFolderDisplay() {
        val name = chosenExportFolder()?.let { uri ->
            runCatching { DocumentFile.fromTreeUri(requireContext(), uri)?.name }.getOrNull()
        }
        binding.exportFolder.text = name ?: getString(R.string.export_choose_folder)
    }

    private fun updateDelimiterDisplay() {
        binding.exportDelimiter.text = when (binding.Delimiter.checkedButtonId) {
            R.id.delimiter_semicolon -> ";"
            R.id.delimiter_tab -> getString(R.string.delimiter_tab)
            else -> ","
        }
    }

    private fun updateFilterDisplay() {
        binding.exportCategories.text = category?.let {
            it.label.ifBlank { getString(R.string.unmapped) }
        } ?: getString(R.string.budget_filter_all_categories)
        binding.exportAccounts.text = selectedAccountLabels ?: if (getAccountInfo().id > 0) {
            getAccountInfo().label
        } else getString(R.string.budget_filter_all_accounts)
        if (selectedAccounts != null) {
            binding.mergeAccounts.isVisible = selectedAccounts!!.size > 1
        }
        updateResetAvailability()
    }

    private fun hasExtraFilters(): Boolean = category != null ||
        !binding.exportName.text.isNullOrBlank() || !binding.exportReference.text.isNullOrBlank()

    private fun hasPartialXlsx() = selectedFormat == ExportFormat.XLSX && !xlsxHasAllColumns(xlsxColumns)

    private fun updateResetAvailability() {
        val reasons = getAccountInfo().cannotResetConditions.map { getString(it) } +
            if (hasPartialXlsx()) listOf(getString(R.string.export_xlsx_partial_no_reset)) else emptyList()
        val allowed = canResetAfterExport(selectedFormat, hasPeriod(), hasExtraFilters() || hasPartialXlsx()) &&
            reasons.isEmpty()
        if (!allowed) binding.exportDelete.isChecked = false
        binding.exportDelete.isEnabled = allowed
        binding.exportDeleteDisabledText.isVisible = reasons.isNotEmpty()
        binding.exportDeleteDisabledText.text = reasons.joinToString()
    }

    private fun updatePdfHeaderStyle() {
        val hex = String.format(Locale.ROOT, "#%06X", pdfHeaderColor and 0xffffff)
        binding.exportPdfHeaderColor.text = getString(R.string.export_pdf_header_color, hex)
        binding.exportPdfHeaderSize.text = getString(R.string.export_pdf_header_size, pdfHeaderSize)
    }

    private fun choosePdfHeaderColor() {
        val colors = intArrayOf(PdfHeaderStyle.DEFAULT_COLOR, Color.WHITE, Color.LTGRAY,
            Color.rgb(190, 225, 190), Color.rgb(255, 230, 160), Color.rgb(245, 190, 190),
            Color.rgb(31, 78, 121), Color.BLACK)
        val choices = colors.map { String.format(Locale.ROOT, "#%06X", it and 0xffffff) } +
            getString(R.string.export_pdf_custom_color)
        val adapter = object : ArrayAdapter<String>(requireContext(), android.R.layout.simple_list_item_1, choices) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = super.getView(position, convertView, parent) as TextView
                val swatch = colors.getOrNull(position)?.let { color ->
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(color)
                        setStroke((resources.displayMetrics.density * 1).toInt().coerceAtLeast(1), Color.GRAY)
                        val size = (resources.displayMetrics.density * 28).toInt()
                        setSize(size, size)
                    }
                }
                row.compoundDrawablePadding = (resources.displayMetrics.density * 12).toInt()
                row.setCompoundDrawablesRelativeWithIntrinsicBounds(swatch, null, null, null)
                return row
            }
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.export_pdf_color_picker)
            .setAdapter(adapter) { _, index ->
                if (index < colors.size) {
                    pdfHeaderColor = colors[index]
                    updatePdfHeaderStyle()
                } else chooseCustomPdfColor()
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun chooseCustomPdfColor() {
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setText(String.format(Locale.ROOT, "#%06X", pdfHeaderColor and 0xffffff))
            setSingleLine()
        }
        val picker = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.export_pdf_custom_color).setView(input)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null).create()
        picker.setOnShowListener {
            picker.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = input.text.toString().trim()
                if (!value.matches(Regex("#[0-9a-fA-F]{6}"))) {
                    input.error = getString(R.string.export_pdf_invalid_color)
                } else {
                    pdfHeaderColor = Color.parseColor(value)
                    updatePdfHeaderStyle()
                    picker.dismiss()
                }
            }
        }
        picker.show()
    }

    private fun choosePdfHeaderSize() {
        val sizes = intArrayOf(8, 10, 12, 14, 16, 18, 20, 24)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.export_pdf_size_picker)
            .setSingleChoiceItems(sizes.map { it.toString() }.toTypedArray(), sizes.indexOf(pdfHeaderSize)) { picker, index ->
                pdfHeaderSize = sizes[index]
                updatePdfHeaderStyle()
                picker.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun showPdfColumns() {
        val choices = PdfColumn.entries
        val checked = BooleanArray(choices.size) { choices[it] in pdfColumns }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.export_pdf_columns)
            .setMultiChoiceItems(choices.map { getString(it.label) }.toTypedArray(), checked) { _, index, value -> checked[index] = value }
            .setPositiveButton(android.R.string.ok) { _, _ ->
                pdfColumns = choices.filterIndexed { index, _ -> checked[index] }
                pdfColumnsConfirmed = true
                configureButton()
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun showXlsxColumns() {
        val choices = XlsxColumn.entries
        val checked = BooleanArray(choices.size) { choices[it] in xlsxColumns }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.export_xlsx_columns)
            .setMultiChoiceItems(choices.map { getString(it.label) }.toTypedArray(), checked) { _, index, value ->
                checked[index] = value
            }
            .setPositiveButton(android.R.string.ok) { _, _ ->
                xlsxColumns = choices.filterIndexed { index, _ -> checked[index] }
                updateResetAvailability()
                configureButton()
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun chooseAccounts() {
        lifecycleScope.launch {
            val accounts = withContext(Dispatchers.IO) {
                runCatching {
                    requireContext().contentResolver.query(
                        TransactionProvider.ACCOUNTS_URI,
                        arrayOf(KEY_ROWID, KEY_LABEL), null, null, "$KEY_LABEL COLLATE NOCASE"
                    )?.useAndMapToList { it.getLong(KEY_ROWID) to it.getString(KEY_LABEL) }
                        ?: error("Unable to load accounts")
                }
            }
            accounts.onFailure { showSnackBar(R.string.export_accounts_error) }.onSuccess { choices ->
                if (!isAdded || choices.isEmpty()) return@onSuccess
                val initial = selectedAccounts?.toSet()
                    ?: getAccountInfo().id.takeIf { it > 0 }?.let(::setOf)
                    ?: choices.map { it.first }.toSet()
                val checked = BooleanArray(choices.size) { choices[it].first in initial }
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.accounts)
                    .setMultiChoiceItems(choices.map { it.second }.toTypedArray(), checked) { _, index, value -> checked[index] = value }
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        val chosen = choices.filterIndexed { index, _ -> checked[index] }
                        if (chosen.isNotEmpty()) {
                            selectedAccounts = chosen.map { it.first }.toLongArray()
                            selectedAccountLabels = chosen.joinToString(", ") { it.second }
                            if (chosen.size > 1) binding.mergeAccounts.isChecked = true
                            updateFilterDisplay()
                        }
                    }
                    .setNeutralButton(R.string.budget_filter_all_accounts) { _, _ ->
                        selectedAccounts = choices.map { it.first }.toLongArray()
                        selectedAccountLabels = getString(R.string.budget_filter_all_accounts)
                        if (choices.size > 1) binding.mergeAccounts.isChecked = true
                        updateFilterDisplay()
                    }
                    .setNegativeButton(android.R.string.cancel, null).show()
            }
        }
    }

    private fun pickDate(from: Boolean) {
        val initial = (if (from) fromDate else untilDate) ?: LocalDate.now()
        DatePickerDialog(
            requireContext(),
            { _, year, month, day ->
                val date = LocalDate.of(year, month + 1, day)
                if (from) setPeriod(date, untilDate) else setPeriod(fromDate, date)
            },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth
        ).apply {
            setButton(DialogInterface.BUTTON_NEUTRAL, getString(R.string.export_clear_date)) { _, _ ->
                if (from) setPeriod(null, untilDate) else setPeriod(fromDate, null)
            }
        }.show()
    }

    private fun setPeriod(from: LocalDate?, until: LocalDate?) {
        fromDate = from
        untilDate = until
        updatePeriodDisplay()
    }

    private fun hasPeriod() = fromDate != null || untilDate != null

    private fun isPeriodValid(): Boolean {
        val from = fromDate ?: return true
        val until = untilDate ?: return true
        return !from.isAfter(until)
    }

    private fun updatePeriodDisplay() {
        val locale = resources.configuration.locales[0].let {
            if (it.language in setOf("en", "ar")) it else Locale.US
        }
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)
        binding.exportFromDate.text = fromDate?.let {
            getString(R.string.export_from_date_value, formatter.format(it))
        } ?: getString(R.string.export_from_date)
        binding.exportUntilDate.text = untilDate?.let {
            getString(R.string.export_until_date_value, formatter.format(it))
        } ?: getString(R.string.export_until_date)
        binding.exportUntilDate.error = if (isPeriodValid()) null else getString(R.string.export_invalid_period)
        updateResetAvailability()
        configureButton()
    }

    private fun configureButton() {
        val columnsValid = pdfExportIsReady(selectedFormat, pdfColumns, pdfColumnsConfirmed) &&
            (selectedFormat != ExportFormat.XLSX || xlsxColumns.isNotEmpty())
        binding.error.isVisible = !columnsValid
        if (!columnsValid) binding.error.setText(
            if (selectedFormat == ExportFormat.XLSX) R.string.export_xlsx_columns_error
            else R.string.export_pdf_columns_error
        )
        (dialog as? AlertDialog)?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled =
            binding.dateFormat.error == null && binding.timeFormat.error == null &&
            binding.fileName.error == null && isPeriodValid() && columnsValid
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        (dialog as? AlertDialog)?.getButton(AlertDialog.BUTTON_POSITIVE)?.let { button ->
            button.layoutParams = button.layoutParams.apply { width = ViewGroup.LayoutParams.MATCH_PARENT }
        }
        configure(binding.exportDelete.isChecked)
        updatePeriodDisplay()
    }

    data class AccountInfo(
        val id: Long,
        val label: String,
        val currency: String,
        val cannotResetConditions: List<Int>,
        val hasExported: Boolean,
        val isFiltered: Boolean,
        val aggregate: Pair<String, Pair<String, Long?>?>? = null
    ) : Serializable

    companion object {
        private const val KEY_DATA = "data"
        private const val STATE_FROM = "export_from"
        private const val STATE_UNTIL = "export_until"
        private const val STATE_CATEGORY = "export_category"
        private const val STATE_ACCOUNTS = "export_selected_accounts"
        private const val STATE_ACCOUNT_LABELS = "export_selected_account_labels"
        private const val STATE_PDF_COLUMNS_CONFIRMED = "export_pdf_columns_confirmed"
        private const val STATE_XLSX_SEPARATE_CATEGORIES = "export_xlsx_separate_categories"
        const val PREF_KEY_EXPORT_DATE_FORMAT = "export_date_format"
        const val PREF_KEY_EXPORT_TIME_FORMAT = "export_time_format"
        const val PREF_KEY_EXPORT_ENCODING = "export_encoding"

        fun newInstance(accountInfo: AccountInfo) = ExportDialogFragment().apply {
            arguments = Bundle().apply {
                putSerializable(KEY_DATA, accountInfo)
            }
        }
    }
}

internal fun exportPeriodCriterion(from: LocalDate?, until: LocalDate?) = when {
    from != null && until != null -> DateCriterion(from, until)
    from != null -> DateCriterion(Operation.GTE, from)
    until != null -> DateCriterion(Operation.LTE, until)
    else -> null
}
