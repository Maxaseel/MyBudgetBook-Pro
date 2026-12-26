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
import android.widget.CompoundButton
import android.widget.EditText
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.IdRes
import androidx.appcompat.app.AlertDialog
import androidx.core.os.BundleCompat
import androidx.core.text.HtmlCompat
import androidx.core.view.isVisible
import androidx.documentfile.provider.DocumentFile
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.Serializable
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.BaseMyExpenses
import com.maxaseel.mybudgetpro.databinding.ExportDialogBinding
import com.maxaseel.mybudgetpro.export.AbstractExporter.Companion.ENCODING_LATIN_1
import com.maxaseel.mybudgetpro.export.AbstractExporter.Companion.ENCODING_UTF_8
import com.maxaseel.mybudgetpro.export.AbstractExporter.Companion.ENCODING_UTF_8_BOM
import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.preference.enumValueOrDefault
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.HOME_AGGREGATE_ID
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_FLAG
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.filter.DateCriterion
import com.maxaseel.mybudgetpro.provider.filter.Operation
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_EXPORT_DIRECTORY
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_EXPORT_PERIOD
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

    private var selectedFormat = ExportFormat.QIF
    private var fromDate: LocalDate? = null
    private var untilDate: LocalDate? = null
    private var exportFolder: Uri? = null

    private val selectExportFolder = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            exportFolder = uri
            updateFolderDisplay()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_FROM, fromDate?.toString())
        outState.putString(STATE_UNTIL, untilDate?.toString())
        outState.putParcelable(KEY_EXPORT_DIRECTORY, exportFolder)
        outState.putString(KEY_FORMAT, selectedFormat.name)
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
            ?: prefHandler.enumValueOrDefault(PrefKey.EXPORT_FORMAT, ExportFormat.QIF)
        fromDate = savedInstanceState?.getString(STATE_FROM)?.let(LocalDate::parse)
        untilDate = savedInstanceState?.getString(STATE_UNTIL)?.let(LocalDate::parse)
        exportFolder = savedInstanceState?.let {
            BundleCompat.getParcelable(it, KEY_EXPORT_DIRECTORY, Uri::class.java)
        }
        binding.format.setOnClickListener {
            val formats = ExportFormat.entries
            val choices = formats.map { if (it == ExportFormat.XLSX) "Excel" else it.name }.toTypedArray()
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pref_export_format_title)
                .setSingleChoiceItems(choices, formats.indexOf(selectedFormat)) { picker, index ->
                    selectedFormat = formats[index]
                    updateFormatControls()
                    picker.dismiss()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        binding.exportFolder.setOnClickListener { selectExportFolder.launch(null) }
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

        val delimiter = prefHandler.getInt(KEY_DELIMITER, ','.code)
            .toChar()

        @IdRes val delimiterButtonResId = when (delimiter) {
            ';' -> R.id.delimiter_semicolon
            '\t' -> R.id.delimiter_tab
            ',' -> R.id.delimiter_comma
            else -> R.id.delimiter_comma
        }
        binding.Delimiter.check(delimiterButtonResId)
        val separator = prefHandler.getInt(
            KEY_DECIMAL_SEPARATOR,
            Utils.getDefaultDecimalSeparator().code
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

        builder.setTitle(R.string.export_screen_title)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.menu_export, this)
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
            putString(PREF_KEY_EXPORT_DATE_FORMAT, dateFormat)
            if (splitDateTimeActive) {
                putString(PREF_KEY_EXPORT_TIME_FORMAT, timeFormat)
            }
            putString(PREF_KEY_EXPORT_ENCODING, encoding)
            putInt(KEY_DECIMAL_SEPARATOR, decimalSeparator.code)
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
                putSerializable(KEY_FORMAT, format)
                putParcelable(KEY_EXPORT_DIRECTORY, exportFolder)
                putParcelable(KEY_EXPORT_PERIOD, exportPeriodCriterion(fromDate, untilDate))
                putBoolean(KEY_DELETE_P, !hasPeriod() && binding.exportDelete.isChecked)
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
        binding.format.text = if (selectedFormat == ExportFormat.XLSX) "Excel" else selectedFormat.name
        val csv = selectedFormat == ExportFormat.CSV
        binding.DelimiterRow.isVisible = csv
        binding.utf8Bom.isVisible = csv
        if (!csv && binding.Encoding.checkedButtonId == R.id.utf8_bom) {
            binding.Encoding.check(R.id.utf8)
        }
        configureDateTimeFormat()
    }

    private fun updateFolderDisplay() {
        val name = exportFolder?.let { uri ->
            runCatching { DocumentFile.fromTreeUri(requireContext(), uri)?.name }.getOrNull()
        }
        binding.exportFolder.text = name ?: getString(R.string.export_choose_folder)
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
        if (hasPeriod()) binding.exportDelete.isChecked = false
        binding.exportDelete.isEnabled = !hasPeriod() && getAccountInfo().cannotResetConditions.isEmpty()
        configureButton()
    }

    private fun configureButton() {
        (dialog as? AlertDialog)?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled =
            binding.dateFormat.error == null && binding.timeFormat.error == null &&
            binding.fileName.error == null && isPeriodValid()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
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
