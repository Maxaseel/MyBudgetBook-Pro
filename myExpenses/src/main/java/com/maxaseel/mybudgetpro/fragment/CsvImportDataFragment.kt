package com.maxaseel.mybudgetpro.fragment

import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.util.SparseBooleanArray
import android.view.Gravity
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.widget.AppCompatSpinner
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.TextViewCompat
import androidx.core.widget.TextViewCompat.AUTO_SIZE_TEXT_TYPE_UNIFORM
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.activity.ProtectedFragmentActivity
import com.maxaseel.mybudgetpro.databinding.ImportCsvDataBinding
import com.maxaseel.mybudgetpro.databinding.ImportCsvDataRowBinding
import com.maxaseel.mybudgetpro.dialog.ConfirmationDialogFragment
import com.maxaseel.mybudgetpro.io.ArabicStatementCsv
import com.maxaseel.mybudgetpro.io.BankStatementCsv
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel.Companion.KEY_HEADER_LINE_POSITION
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.launch
import org.apache.commons.csv.CSVRecord
import org.json.JSONException
import org.json.JSONObject
import timber.log.Timber

class CsvImportDataFragment : Fragment() {

    private val viewModel: CsvImportViewModel by activityViewModels()

    private var _binding: ImportCsvDataBinding? = null
    private val binding get() = _binding!!
    private lateinit var cellParams: LinearLayout.LayoutParams
    private var nrOfColumns: Int = 0
    private val allFields: List<Pair<Int, String?>> = listOf(
        R.string.discard to null,
        R.string.account to "ACCOUNT",
        R.string.amount to "AMOUNT",
        R.string.expense to "EXPENSE",
        R.string.income to "INCOME",
        R.string.date to "DATE",
        R.string.booking_date to "BOOKING_DATE",
        R.string.value_date to "VALUE_DATE",
        R.string.time to "TIME",
        R.string.payer_or_payee to "PAYEE",
        R.string.notes to "COMMENT",
        R.string.notes_2 to "COMMENT_2",
        R.string.notes_3 to "COMMENT_3",
        R.string.category to "CATEGORY",
        R.string.subcategory to "SUB_CATEGORY",
        R.string.method to "METHOD",
        R.string.status to "STATUS",
        R.string.reference_number to "NUMBER",
        R.string.split_transaction to "SPLIT",
        R.string.tags to "TAGS"
    )

    private lateinit var fields: List<Pair<Int, String?>>
    private lateinit var header2FieldMap: JSONObject
    private var windowWidth = 0
    private var cellMinWidth = 0
    private var checkboxColumnWidth = 0
    private var cellMargin = 0
    private var spinnerRightPadding = 0

    @Inject
    lateinit var prefHandler: PrefHandler

    private val dataSet
        get() = viewModel.dataFlow.value

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (requireActivity().application as MyApplication).appComponent.inject(this)
        setHasOptionsMenu(true)
        cellMinWidth = resources.getDimensionPixelSize(R.dimen.csv_import_header_text_size) * 8
        checkboxColumnWidth =
            resources.getDimensionPixelSize(R.dimen.csv_import_checkbox_column_width)
        cellMargin = resources.getDimensionPixelSize(R.dimen.csv_import_cell_margin)
        spinnerRightPadding =
            resources.getDimensionPixelSize(R.dimen.csv_import_spinner_right_padding)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.dataFlow.collect {
                    setData(it)
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val displayMetrics = resources.displayMetrics
        windowWidth = displayMetrics.widthPixels
        header2FieldMap = prefHandler.getString(PrefKey.CSV_IMPORT_HEADER_TO_FIELD_MAP, null)?.let {
            try {
                JSONObject(it)
            } catch (_: JSONException) {
                null
            }
        } ?: JSONObject()

        _binding = ImportCsvDataBinding.inflate(inflater, container, false)

        // use this setting to improve performance if you know that changes
        // in content do not change the layout size of the RecyclerView
        // http://www.vogella.com/tutorials/AndroidRecyclerView/article.html
        binding.myRecyclerView.setHasFixedSize(true)

        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ViewCompat.setOnApplyWindowInsetsListener(binding.scrollViewContainer) { v, insets ->
            val systemBarsAndCutouts = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )

            v.updatePadding(
                left = systemBarsAndCutouts.left,
                right = systemBarsAndCutouts.right
            )

            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.myRecyclerView) { v, insets ->
            val navigationInsets = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars()
            )

            v.updatePadding(
                bottom = navigationInsets.bottom
            )

            WindowInsetsCompat.CONSUMED
        }
    }

    private fun createFieldAdapter(): ArrayAdapter<Pair<Int, String?>> {
        return object : ArrayAdapter<Pair<Int, String?>>(
            requireActivity(),
            R.layout.spinner_item_narrow,
            0,
            fields
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getView(position, convertView, parent) as TextView
                tv.text = getString(fields[position].first)
                return tv
            }

            override fun getDropDownView(
                position: Int,
                convertView: View?,
                parent: ViewGroup
            ): View {
                val tv = super.getDropDownView(position, convertView, parent) as TextView
                tv.text = getString(fields[position].first)
                return tv
            }
        }.also {
            it.setDropDownViewResource(
                androidx.appcompat.R.layout.support_simple_spinner_dropdown_item
            )
        }
    }

    private fun setData(data: List<CSVRecord>) {
        if (data.isEmpty()) {
            (binding.switcher.getChildAt(0) as TextView).setText(
                if (viewModel.bankSourceUnavailable) {
                    R.string.bank_statement_source_unavailable
                } else {
                    R.string.no_data
                }
            )
            binding.switcher.displayedChild = 0
            return
        }
        binding.switcher.displayedChild = 1
        binding.bankStatementPreviewHelp.isVisible =
            viewModel.bankStatement || viewModel.bankSourceChanged
        if (viewModel.bankStatement ||
            viewModel.bankSourceChanged
        ) {
            binding.bankStatementPreviewHelp.setText(
                if (viewModel.bankSourceChanged) {
                    R.string.bank_statement_source_changed
                } else {
                    R.string.bank_statement_preview_help
                }
            )
        }
        fields = availableFields()
        val fieldAdapter = createFieldAdapter()
        nrOfColumns = data.maxOf { it.size() }
        sizePreviewTable()

        // set up header
        with(binding.headerLine) {
            removeViews(1, childCount - 1)
            for (i in 0 until nrOfColumns) {
                val cell = AppCompatSpinner(requireContext())
                cell.id = View.generateViewId()
                cell.adapter = fieldAdapter
                cell.isEnabled = !viewModel.bankStatement
                cell.setPaddingRelative(0, 0, spinnerRightPadding, 0)
                addView(cell, cellParams)
                viewModel.mapping?.get(i)?.let { cell.setSelection(it) }
            }
        }
        if (viewModel.mapping == null) {
            val headerRow = viewModel.headerLine.takeIf { it in data.indices }
                ?: 0.takeIf {
                    viewModel.arabicStatement ||
                        hasCsvNotesHeader(requireContext(), data.first().toList(), fields)
                }
            headerRow?.let {
                viewModel.unselectRow(it)
                setHeader(it)
            }
        }
    }

    private fun availableFields(): List<Pair<Int, String?>> {
        val withValueDate = prefHandler.getBoolean(PrefKey.TRANSACTION_WITH_VALUE_DATE, false)
        val withTime =
            !withValueDate && prefHandler.getBoolean(PrefKey.TRANSACTION_WITH_TIME, false)
        return allFields.filter {
            when (it.first) {
                R.string.date -> !withValueDate
                R.string.time -> withTime
                R.string.booking_date, R.string.value_date -> withValueDate
                R.string.account -> viewModel.withAccountColumn
                else -> true
            }
        }
    }

    private fun sizePreviewTable() {
        val availableCellWidth =
            ((windowWidth - checkboxColumnWidth - cellMargin * nrOfColumns * 2) / nrOfColumns)
        val cellWidth: Int
        val tableWidth: Int
        if (availableCellWidth > cellMinWidth) {
            cellWidth = availableCellWidth
            tableWidth = windowWidth
        } else {
            cellWidth = cellMinWidth
            tableWidth =
                cellMinWidth * nrOfColumns + checkboxColumnWidth + cellMargin * nrOfColumns * 2
        }
        cellParams = LinearLayout.LayoutParams(cellWidth, WRAP_CONTENT).apply {
            setMargins(cellMargin, cellMargin, cellMargin, cellMargin)
        }
        with(binding.myRecyclerView) {
            val params = layoutParams
            params.width = tableWidth
            layoutParams = params
            adapter = MyAdapter()
        }
    }

    fun setHeader(rowPosition: Int) {
        viewModel.headerLine = rowPosition
        binding.myRecyclerView.adapter?.notifyItemChanged(rowPosition)
        // autoMap
        val record = dataSet[rowPosition]
        outer@ for (j in 0 until record.size()) {
            val headerLabel = Utils.normalize(record[j])
            val keys = header2FieldMap.keys()
            while (!viewModel.arabicStatement && keys.hasNext()) {
                val storedLabel = keys.next()
                if (storedLabel == headerLabel) {
                    try {
                        val fieldKey = header2FieldMap.getString(storedLabel)
                        val fieldPosition = fields.indexOfFirst { it.second == fieldKey }
                        if (fieldPosition != -1) {
                            (binding.headerLine.getChildAt(j + 1) as Spinner).setSelection(
                                fieldPosition
                            )
                            continue@outer
                        }
                    } catch (_: JSONException) {
                        // ignore
                    }
                }
            }
            val position = matchCsvHeader(requireContext(), record[j], fields)
            if (position > 0) {
                (binding.headerLine.getChildAt(j + 1) as Spinner).setSelection(position)
            }
        }
    }

    private inner class MyAdapter :
        RecyclerView.Adapter<MyAdapter.ViewHolder>(),
        CompoundButton.OnCheckedChangeListener {
        override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
            val position = buttonView.tag as Int
            Timber.d(
                "%s item at position %d",
                if (isChecked) "Selecting" else "Discarding",
                position
            )
            if (isChecked) {
                viewModel.selectRow(position)
                if (position == viewModel.headerLine) {
                    viewModel.headerLine = -1
                }
            } else {
                if (viewModel.headerLine == -1 && position == firstSelectedRow()) {
                    ConfirmationDialogFragment.newInstance(
                        Bundle().apply {
                            putInt(
                                ConfirmationDialogFragment.KEY_TITLE,
                                R.string.information
                            )
                            putString(
                                ConfirmationDialogFragment.KEY_MESSAGE,
                                getString(R.string.cvs_import_set_first_line_as_header)
                            )
                            putInt(
                                ConfirmationDialogFragment.KEY_COMMAND_POSITIVE,
                                R.id.SET_HEADER_COMMAND
                            )
                            putInt(KEY_HEADER_LINE_POSITION, position)
                            putInt(
                                ConfirmationDialogFragment.KEY_POSITIVE_BUTTON_LABEL,
                                R.string.response_yes
                            )
                            putInt(
                                ConfirmationDialogFragment.KEY_NEGATIVE_BUTTON_LABEL,
                                R.string.response_no
                            )
                        }
                    ).show(
                        parentFragmentManager,
                        "SET_HEADER_CONFIRMATION"
                    )
                }
                viewModel.unselectRow(position)
            }
            notifyItemChanged(position)
        }

        inner class ViewHolder(val itemBinding: ImportCsvDataRowBinding) :
            RecyclerView.ViewHolder(itemBinding.root)

        override fun onCreateViewHolder(
            parent: ViewGroup,
            viewType: Int
        ): ViewHolder {
            val itemBinding =
                ImportCsvDataRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            repeat(nrOfColumns) {
                val cell = AppCompatTextView(parent.context)
                cell.setSingleLine()
                TextViewCompat.setAutoSizeTextTypeWithDefaults(cell, AUTO_SIZE_TEXT_TYPE_UNIFORM)
                cell.ellipsize = TextUtils.TruncateAt.END
                cell.isSelected = true
                cell.gravity = Gravity.CENTER_HORIZONTAL
                if (viewType == 0) {
                    cell.setTypeface(null, Typeface.BOLD)
                }
                itemBinding.root.addView(cell, cellParams)
            }
            return ViewHolder(itemBinding)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val isSelected = viewModel.isSelected(position)
            val isHeader = position == viewModel.headerLine
            holder.itemView.isActivated = !isSelected && !isHeader
            val record = dataSet[position]
            val invalid = if (viewModel.bankStatement &&
                !isHeader
            ) {
                BankStatementCsv.invalidColumns(record)
            } else {
                emptySet()
            }
            for (i in 0 until record.size()) {
                val cell = holder.itemBinding.root.getChildAt(i + 1) as TextView
                cell.text = record[i]
                if (viewModel.bankStatement && !isHeader) {
                    cell.setTextColor(
                        MaterialColors.getColor(
                            cell,
                            if (i in invalid) {
                                androidx.appcompat.R.attr.colorError
                            } else {
                                com.google.android.material.R.attr.colorOnSurface
                            }
                        )
                    )
                }
                cell.setOnClickListener {
                    if (viewModel.bankStatement && !isHeader) {
                        showStatementCell(record, position, i)
                    } else {
                        (requireActivity() as ProtectedFragmentActivity).showSnackBar(cell.text)
                    }
                }
            }
            with(holder.itemBinding.checkBox) {
                tag = position
                setOnCheckedChangeListener(null)
                isChecked = isSelected
                isEnabled = !viewModel.bankStatement || !isHeader
                setOnCheckedChangeListener(this@MyAdapter)
            }
        }

        // Return the size of your dataSet (invoked by the layout manager)
        override fun getItemCount() = dataSet.size

        override fun getItemViewType(position: Int) = if (position == viewModel.headerLine) 0 else 1
    }

    private fun showStatementCell(record: CSVRecord, position: Int, column: Int) {
        val title = dataSet.first().get(column)
        val dialog = MaterialAlertDialogBuilder(requireContext()).setTitle(title)
        when {
            BankStatementCsv.isEditableColumn(column) -> {
                val input = EditText(requireContext()).apply {
                    setText(record[column])
                    setSelection(text.length)
                }
                dialog.setView(input)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        viewModel.mapping = currentColumnPositions()
                        viewModel.editStatementCell(position, column, input.text.toString())
                    }
                    .setNegativeButton(android.R.string.cancel, null).show()
            }

            column == BankStatementCsv.ORIGINAL_NOTES_COLUMN ->
                dialog.setMessage(record[column])
                    .setPositiveButton(android.R.string.ok, null)
                    .show()

            else -> (requireActivity() as ProtectedFragmentActivity).showSnackBar(record[column])
        }
    }

    private fun currentColumnPositions() = IntArray(nrOfColumns) {
        (binding.headerLine.getChildAt(it + 1) as Spinner).selectedItemPosition
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        viewModel.mapping = currentColumnPositions()
    }

    @Deprecated("Deprecated in Java")
    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.csv_import, menu)
    }

    @Deprecated("Deprecated in Java")
    // Return early when preview validation blocks the import action.
    @Suppress("ReturnCount")
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.IMPORT_COMMAND) {
            if (dataSet.isEmpty()) {
                (requireActivity() as ProtectedFragmentActivity).showSnackBar(R.string.no_data)
                return true
            }
            val columnToFieldMap = selectedFieldMapping()
            if (validateMapping(columnToFieldMap)) {
                if (viewModel.bankStatement) {
                    val invalid = dataSet.indices.firstOrNull { index ->
                        viewModel.isSelected(index) &&
                            BankStatementCsv.invalidColumn(dataSet[index]) != null
                    }
                    if (invalid != null) {
                        (requireActivity() as ProtectedFragmentActivity).showSnackBar(
                            getString(R.string.bank_statement_invalid_row, invalid + 1)
                        )
                        binding.myRecyclerView.scrollToPosition(invalid)
                        return true
                    }
                }
                prefHandler.putString(
                    PrefKey.CSV_IMPORT_HEADER_TO_FIELD_MAP,
                    header2FieldMap.toString()
                )
                val selectedData = dataSet.filterIndexed { index, _ -> viewModel.isSelected(index) }
                (activity as? CsvImportActivity)?.importData(
                    selectedData,
                    columnToFieldMap,
                    dataSet.size - selectedData.size
                )
            }
        }
        return super.onOptionsItemSelected(item)
    }

    private fun selectedFieldMapping(): IntArray {
        val header = viewModel.headerLine.takeIf { it > -1 }?.let { dataSet[it] }
        return currentColumnPositions().mapIndexed { index, position ->
            val (field, label) = fields[position]
            if (position > 0 && header != null && header.isSet(index)) {
                try {
                    header2FieldMap.put(Utils.normalize(header[index]), label)
                } catch (e: JSONException) {
                    CrashHandler.report(e)
                }
            }
            field
        }.toIntArray()
    }

    /**
     * Check mapping constraints:<br></br>
     *
     *  * No field mapped more than once
     *  * Subcategory cannot be mapped without category
     *  * One of amount, income or expense must be mapped.
     *
     * @param columnToFieldMap
     */
    private fun validateMapping(columnToFieldMap: IntArray): Boolean {
        val foundFields = SparseBooleanArray()
        val activity = requireActivity() as ProtectedFragmentActivity
        for (field in columnToFieldMap) {
            if (field != R.string.discard) {
                if (foundFields[field, false]) {
                    activity.showSnackBar(
                        getString(
                            R.string.csv_import_field_mapped_more_than_once,
                            getString(field)
                        )
                    )
                    return false
                }
                foundFields.put(field, true)
            }
        }
        if (foundFields[R.string.subcategory, false] && !foundFields[R.string.category, false]) {
            activity.showSnackBar(R.string.csv_import_subcategory_requires_category)
            return false
        }
        if (!(
                foundFields[R.string.amount, false] ||
                    foundFields[R.string.expense, false] ||
                    foundFields[R.string.income, false]
                )
        ) {
            activity.showSnackBar(R.string.csv_import_no_mapping_found_for_amount)
            return false
        }
        return true
    }

    private fun firstSelectedRow() = dataSet.indices.find { viewModel.isSelected(it) } ?: -1

    companion object {
        fun newInstance() = CsvImportDataFragment()
    }
}

// Recognize headers exported in either supported language, regardless of the current app language.
internal fun matchCsvHeader(
    context: Context,
    header: String,
    fields: List<Pair<Int, String?>>
): Int {
    fun normalized(value: String) = ArabicStatementCsv.header(value)
    val label = normalized(header)
    val localizedContexts = listOf(Locale.ENGLISH, Locale("ar")).map { locale ->
        context.createConfigurationContext(
            Configuration(context.resources.configuration).apply {
                setLocale(locale)
            }
        )
    }
    return fields.indexOfFirst { (resourceId, key) ->
        resourceId != R.string.discard &&
            (
                localizedContexts.any { normalized(it.getString(resourceId)) == label } ||
                    when (key) {
                        "COMMENT" -> ArabicStatementCsv.isNotesHeader(header)

                        "PAYEE" -> label == "الاسم"

                        "NUMBER" -> label == "رقم الحوالة"

                        "CATEGORY" -> label == normalized("الفئة الرئيسية") ||
                            localizedContexts.any {
                                normalized(it.getString(R.string.pdf_main_category)) ==
                                    label
                            }

                        "SUB_CATEGORY" -> label == normalized("فئة فرعية")

                        "BOOKING_DATE" -> label == "التاريخ" || label == "date"

                        else -> false
                    }
                )
    }
}

// Require a date and a monetary column before treating the first row as a header.
internal fun hasCsvNotesHeader(
    context: Context,
    row: List<String>,
    fields: List<Pair<Int, String?>>
): Boolean {
    if (row.none(ArabicStatementCsv::isNotesHeader)) return false
    val mapped = row.mapNotNull {
        fields.getOrNull(matchCsvHeader(context, it, fields))?.first
    }.toSet()
    return R.string.notes in mapped &&
        (R.string.date in mapped || R.string.booking_date in mapped) &&
        (R.string.amount in mapped || R.string.income in mapped || R.string.expense in mapped)
}
