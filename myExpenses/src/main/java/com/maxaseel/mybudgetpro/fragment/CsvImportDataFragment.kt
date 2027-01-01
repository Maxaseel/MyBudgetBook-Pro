package com.maxaseel.mybudgetpro.fragment

import android.content.Context
import android.content.res.Configuration
import android.app.DatePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.util.SparseBooleanArray
import android.view.Gravity
import android.view.LayoutInflater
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
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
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
import com.maxaseel.mybudgetpro.databinding.CsvStatementReviewCardBinding
import com.maxaseel.mybudgetpro.databinding.ImportCsvDataBinding
import com.maxaseel.mybudgetpro.databinding.ImportCsvDataRowBinding
import com.maxaseel.mybudgetpro.dialog.ConfirmationDialogFragment
import com.maxaseel.mybudgetpro.io.ArabicStatementCsv
import com.maxaseel.mybudgetpro.io.BankStatementCsv
import com.maxaseel.mybudgetpro.io.CsvImportReview
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel.Companion.KEY_HEADER_LINE_POSITION
import java.util.Locale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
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
    private var showTable = false
    private var showIssues = false
    private var selectingDates = false
    private var selectedDateColumn = -1
    private val selectedDateRows = mutableSetOf<Int>()
    private val emptyReview = CsvImportReview(emptyList(), emptyMap())
    private var review = emptyReview

    private val statementFields = listOf(
        R.string.date, R.string.payer_or_payee, R.string.reference_number, R.string.category,
        R.string.subcategory, R.string.account, R.string.amount, R.string.notes, R.string.notes_2,
        R.string.csv_original_text
    )

    @Inject
    lateinit var prefHandler: PrefHandler

    private val dataSet
        get() = viewModel.dataFlow.value

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (requireActivity().application as MyApplication).appComponent.inject(this)
        cellMinWidth = resources.getDimensionPixelSize(R.dimen.csv_import_header_text_size) * 8
        checkboxColumnWidth =
            resources.getDimensionPixelSize(R.dimen.csv_import_checkbox_column_width)
        cellMargin = resources.getDimensionPixelSize(R.dimen.csv_import_cell_margin)
        spinnerRightPadding =
            resources.getDimensionPixelSize(R.dimen.csv_import_spinner_right_padding)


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
        binding.csvCards.adapter = StatementCardsAdapter()
        showTable = savedInstanceState?.getBoolean("csv_review_table") == true
        showIssues = savedInstanceState?.getBoolean("csv_review_issues") == true
        selectingDates = savedInstanceState?.getBoolean("csv_selecting_dates") == true
        selectedDateColumn = savedInstanceState?.getInt("csv_date_column", -1) ?: -1
        savedInstanceState?.getIntegerArrayList("csv_date_rows")?.let(selectedDateRows::addAll)
        binding.csvDateSelect.setOnClickListener { toggleDateSelection() }
        binding.csvDateApply.setOnClickListener { chooseDateForSelectedRows() }
        binding.csvReviewToggle.setOnClickListener {
            showTable = !showTable
            if (showTable) showIssues = false
            renderReview()
        }
        binding.csvReviewIssues.setOnClickListener {
            showIssues = !showIssues
            showTable = false
            renderReview()
        }
        binding.csvReviewImport.setOnClickListener { requestImport() }

        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(safe.left, 0, safe.right, safe.bottom)
            WindowInsetsCompat.CONSUMED
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.dataFlow.collect(::setData)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (dataSet.isNotEmpty()) renderReview()
    }

    fun onImportBusyChanged() {
        if (_binding != null && dataSet.isNotEmpty()) renderReview()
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
            selectingDates = false
            selectedDateRows.clear()
            selectedDateColumn = -1
            (binding.switcher.getChildAt(0) as TextView).setText(
                if (viewModel.bankSourceUnavailable) {
                    R.string.bank_statement_source_unavailable
                } else {
                    R.string.csv_review_empty
                }
            )
            binding.switcher.displayedChild = 0
            review = emptyReview
            return
        }
        if (viewModel.bankSourceChanged) {
            selectingDates = false
            selectedDateRows.clear()
            selectedDateColumn = -1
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
        review = CsvImportReview.build(
            data, viewModel.headerLine, viewModel.bankStatement, viewModel::isSelected
        )
        renderReview()
        renderDateSelection()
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
        updateSelectedRows()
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
            updateSelectedRows()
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
            val activeCell = viewModel.activeCell
            val activeRow = activeCell?.first == position
            val highlightColor = MaterialColors.getColor(
                holder.itemView, androidx.appcompat.R.attr.colorPrimary
            )
            val density = resources.displayMetrics.density
            holder.itemView.foreground = if (activeRow) GradientDrawable().apply {
                setColor(ColorUtils.setAlphaComponent(highlightColor, 28))
                setStroke(
                    (density + 0.5f).toInt().coerceAtLeast(1),
                    ColorUtils.setAlphaComponent(highlightColor, 150)
                )
            } else null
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
                val dateSelected = selectingDates && i == selectedDateColumn && position in selectedDateRows
                cell.foreground = if (dateSelected || activeRow && activeCell?.second == i) GradientDrawable().apply {
                    setColor(if (dateSelected) ColorUtils.setAlphaComponent(highlightColor, 45) else Color.TRANSPARENT)
                    setStroke((2 * density + 0.5f).toInt().coerceAtLeast(1), highlightColor)
                } else null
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
                    if (selectingDates && !isHeader && i == selectedDateColumn &&
                        (!viewModel.bankStatement || position != 0)
                    ) {
                        if (!selectedDateRows.add(position)) selectedDateRows.remove(position)
                        notifyItemChanged(position)
                        renderDateSelection()
                        return@setOnClickListener
                    }
                    val previousRow = viewModel.activeCell?.first
                    viewModel.activateCell(position, i)
                    previousRow?.takeIf { it != position }?.let(::notifyItemChanged)
                    notifyItemChanged(position)
                    if (viewModel.bankStatement && !isHeader) {
                        showStatementCell(record, position, i)
                    } else {
                        (requireActivity() as ProtectedFragmentActivity).showSnackBar(cell.text)
                    }
                }
            }
            for (i in record.size() until nrOfColumns) {
                val cell = holder.itemBinding.root.getChildAt(i + 1) as TextView
                cell.text = ""
                cell.foreground = null
                cell.setOnClickListener(null)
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

    private fun updateSelectedRows() {
        review = review.copy(selected = dataSet.indices.filter { position ->
            position != viewModel.headerLine && (!viewModel.bankStatement || position > 0) &&
                viewModel.isSelected(position)
        })
        renderReview()
    }

    private fun renderReview() {
        if (dataSet.isEmpty()) return
        val statement = viewModel.bankStatement
        val cards = statement && !showTable
        binding.csvReviewControls.isVisible = statement
        binding.csvCards.isVisible = cards
        binding.csvTablePreview.isVisible = !cards
        val totalRows = dataSet.size - if (viewModel.headerLine in dataSet.indices || statement) 1 else 0
        binding.csvReviewSummary.text = if (statement) {
            getString(
                R.string.csv_statement_review_summary,
                review.selectedReady.size,
                review.selectedIssues.size,
                totalRows - review.selected.size
            )
        } else getString(R.string.csv_selected_summary, review.selected.size, totalRows)
        val host = activity as? CsvImportActivity
        binding.csvDuplicatePolicy.setText(
            if (host?.reviewAllowsDuplicates == true) R.string.csv_duplicate_policy_allow
            else R.string.csv_duplicate_policy_skip
        )
        binding.csvReviewToggle.setText(if (cards) R.string.csv_show_table else R.string.csv_show_cards)
        binding.csvReviewIssues.setText(if (showIssues) R.string.csv_show_all_rows else R.string.csv_show_issues)
        binding.csvReviewImport.isEnabled = review.selected.isNotEmpty() && host?.idle == true
        binding.csvReviewImport.setText(
            if (review.selectedIssues.isNotEmpty()) R.string.csv_review_selected_issues
            else R.string.menu_import
        )
        if (statement && !viewModel.bankSourceChanged) {
            binding.bankStatementPreviewHelp.setText(
                if (cards) R.string.csv_card_review_help else R.string.bank_statement_preview_help
            )
        }
        val adapter = binding.csvCards.adapter as StatementCardsAdapter
        if (cards) {
            adapter.submit(
                dataSet.indices.drop(1).filter { !showIssues || review.issues.containsKey(it) }
            )
        }
        binding.csvIssuesEmpty.isVisible = cards && showIssues && adapter.itemCount == 0
    }

    private inner class StatementCardsAdapter : RecyclerView.Adapter<StatementCardsAdapter.Holder>() {
        private var positions = emptyList<Int>()

        inner class Holder(val card: CsvStatementReviewCardBinding) : RecyclerView.ViewHolder(card.root)

        @Suppress("NotifyDataSetChanged")
        fun submit(next: List<Int>) {
            positions = next
            notifyDataSetChanged()
        }

        override fun getItemCount() = positions.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
            CsvStatementReviewCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val index = positions[position]
            val record = dataSet[index]
            val issues = review.issues[index].orEmpty()
            val editableIssue = issues.firstOrNull(BankStatementCsv::isEditableColumn)
            with(holder.card) {
                csvCardSelection.setOnCheckedChangeListener(null)
                csvCardSelection.text = record[1].ifBlank { getString(R.string.csv_missing_name) }
                csvCardSelection.isChecked = viewModel.isSelected(index)
                csvCardSelection.setOnCheckedChangeListener { _, checked ->
                    if (checked) viewModel.selectRow(index) else viewModel.unselectRow(index)
                    binding.myRecyclerView.adapter?.notifyItemChanged(index)
                    updateSelectedRows()
                }
                csvCardDetails.text = getString(R.string.csv_card_details, record[0], record[6])
                csvCardStatus.text = if (issues.isEmpty()) {
                    getString(R.string.csv_card_ready, index + 1)
                } else {
                    getString(R.string.csv_card_needs_review, index + 1, issueNames(issues))
                }
                csvCardStatus.setTextColor(MaterialColors.getColor(
                    csvCardStatus,
                    if (issues.isEmpty()) com.google.android.material.R.attr.colorOnSurface
                    else androidx.appcompat.R.attr.colorError
                ))
                csvCardCorrect.isVisible = editableIssue != null
                csvCardCorrect.setOnClickListener {
                    editableIssue?.let { showStatementCell(record, index, it) }
                }
                csvCardEdit.setOnClickListener { showStatementFields(record, index) }
            }
        }
    }

    private fun issueNames(issues: Set<Int>) =
        issues.joinToString(getString(R.string.csv_list_separator)) { getString(statementFields[it]) }

    private fun showStatementFields(record: CSVRecord, position: Int) {
        val options = statementFields.mapIndexed { index, label ->
            getString(R.string.csv_field_value, getString(label), record[index].ifBlank { "—" })
        }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.csv_review_row_number, position + 1))
            .setItems(options) { _, column -> showStatementCell(record, position, column) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showStatementCell(record: CSVRecord, position: Int, column: Int) {
        val title = getString(statementFields[column])
        val dialog = MaterialAlertDialogBuilder(requireContext()).setTitle(title)
        if (BankStatementCsv.isEditableColumn(column)) {
            val input = EditText(requireContext()).apply {
                hint = title
                setText(record[column])
                setSelection(text.length)
            }
            val original = TextView(requireContext()).apply {
                text = getString(R.string.csv_original_text_with_value, record[BankStatementCsv.ORIGINAL_NOTES_COLUMN])
            }
            val content = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                val margin = resources.getDimensionPixelSize(R.dimen.padding_form)
                setPaddingRelative(margin, 0, margin, margin)
                addView(input)
                addView(original)
            }
            val scroll = android.widget.ScrollView(requireContext()).apply { addView(content) }
            dialog.setView(scroll)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    if (dataSet.getOrNull(position) == record) {
                        viewModel.mapping = currentColumnPositions()
                        viewModel.editStatementCell(position, column, input.text.toString())
                    }
                }
                .setNegativeButton(android.R.string.cancel, null).show()
        } else {
            dialog.setMessage(record[column].ifBlank { getString(R.string.bank_statement_select_account) })
                .setPositiveButton(android.R.string.ok, null).show()
        }
    }

    private fun currentColumnPositions() = IntArray(nrOfColumns) {
        (binding.headerLine.getChildAt(it + 1) as Spinner).selectedItemPosition
    }

    private fun dateColumn(): Int = currentColumnPositions().indexOfFirst {
        fields.getOrNull(it)?.first in listOf(R.string.date, R.string.booking_date)
    }

    private fun renderDateSelection() {
        binding.csvDateSelect.setText(if (selectingDates) R.string.csv_finish_date_selection else R.string.csv_select_dates)
        binding.csvDateApply.isVisible = selectingDates
        binding.csvDateApply.isEnabled = selectedDateRows.isNotEmpty()
        binding.csvDateApply.text = getString(R.string.csv_apply_dates, selectedDateRows.size)
        binding.csvReviewToggle.isEnabled = !selectingDates
        binding.csvReviewIssues.isEnabled = !selectingDates
    }

    private fun toggleDateSelection() {
        if (!selectingDates) {
            val column = dateColumn()
            if (column < 0) {
                (requireActivity() as ProtectedFragmentActivity).showSnackBar(R.string.csv_date_mapping_required)
                return
            }
            selectedDateColumn = column
            selectedDateRows.clear()
            selectingDates = true
            showTable = true
            showIssues = false
            renderReview()
            (requireActivity() as ProtectedFragmentActivity).showSnackBar(R.string.csv_date_selection_help)
        } else {
            selectingDates = false
            selectedDateRows.clear()
            binding.myRecyclerView.adapter?.notifyDataSetChanged()
        }
        renderDateSelection()
    }

    private fun chooseDateForSelectedRows() {
        val host = activity as? CsvImportActivity ?: return
        val rows = dataSet
        val positions = selectedDateRows.toSet()
        val column = selectedDateColumn
        if (positions.isEmpty()) return
        if (dateColumn() != column) {
            selectingDates = false
            selectedDateRows.clear()
            binding.myRecyclerView.adapter?.notifyDataSetChanged()
            renderDateSelection()
            (requireActivity() as ProtectedFragmentActivity).showSnackBar(R.string.csv_date_mapping_required)
            return
        }
        val today = LocalDate.now()
        DatePickerDialog(requireContext(), { _, year, month, day ->
            if (_binding == null || dataSet !== rows || dateColumn() != column || selectedDateRows != positions) return@DatePickerDialog
            val pattern = if (viewModel.arabicStatement) "dd/MM/uuuu" else when (host.dateFormat) {
                QifDateFormat.US -> "MM/dd/uuuu"
                QifDateFormat.EU -> "dd/MM/uuuu"
                QifDateFormat.YMD -> "uuuu/MM/dd"
            }
            val value = LocalDate.of(year, month + 1, day).format(DateTimeFormatter.ofPattern(pattern, Locale.US))
            viewModel.mapping = currentColumnPositions()
            viewModel.applyDateToRows(positions, column, value)
            selectingDates = false
            selectedDateRows.clear()
            renderDateSelection()
        }, today.year, today.monthValue - 1, today.dayOfMonth).show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (dataSet.isNotEmpty()) viewModel.mapping = currentColumnPositions()
        outState.putBoolean("csv_review_table", showTable)
        outState.putBoolean("csv_review_issues", showIssues)
        outState.putBoolean("csv_selecting_dates", selectingDates)
        outState.putInt("csv_date_column", selectedDateColumn)
        outState.putIntegerArrayList("csv_date_rows", ArrayList(selectedDateRows))
    }

    private fun requestImport() {
        if (dataSet.isEmpty() || review.selected.isEmpty()) return
        val mapping = selectedFieldMapping()
        if (!validateMapping(mapping)) return
        val subcategoryColumn = mapping.indexOf(R.string.subcategory)
        val categoryColumn = mapping.indexOf(R.string.category)
        if (subcategoryColumn >= 0) {
            val rows = dataSet
            val selected = review.selected.toList()
            val positions = currentColumnPositions()
            val hasOrphanSubcategory = selected.any {
                rows[it].isSet(subcategoryColumn) && rows[it][subcategoryColumn].isNotBlank() &&
                    (categoryColumn < 0 || !rows[it].isSet(categoryColumn) || rows[it][categoryColumn].isBlank())
            }
            if (hasOrphanSubcategory) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.csv_optional_category_title)
                    .setMessage(R.string.csv_skip_subcategory_message)
                    .setPositiveButton(R.string.csv_skip_subcategory) { _, _ ->
                        if (_binding != null && dataSet === rows && review.selected == selected &&
                            currentColumnPositions().contentEquals(positions)
                        ) {
                            if (categoryColumn < 0) mapping[subcategoryColumn] = R.string.discard
                            requestImportWithMapping(mapping)
                        } else if (isAdded) {
                            (activity as? CsvImportActivity)?.showSnackBar(R.string.csv_review_settings_changed)
                        }
                    }
                    .setNegativeButton(R.string.csv_edit_mapping, null)
                    .show()
                return
            }
            if (categoryColumn < 0) mapping[subcategoryColumn] = R.string.discard
        }
        requestImportWithMapping(mapping)
    }

    private fun requestImportWithMapping(mapping: IntArray) {
        val selectedIssues = review.selectedIssues
        if (selectedIssues.isEmpty()) {
            confirmImport(review.selected, mapping)
            return
        }
        val first = selectedIssues.first()
        val fields = review.issues.getValue(first)
        val ready = review.selectedReady
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.csv_review_selected_issues)
            .setMessage(getString(R.string.csv_review_issue_message, first + 1, issueNames(fields)))
            .setPositiveButton(R.string.csv_correct_field) { _, _ ->
                val record = dataSet.getOrNull(first) ?: return@setPositiveButton
                val column = fields.firstOrNull(BankStatementCsv::isEditableColumn)
                if (column == null) showStatementFields(record, first)
                else showStatementCell(record, first, column)
            }
            .setNegativeButton(android.R.string.cancel, null)
        if (ready.isNotEmpty()) {
            dialog.setNeutralButton(R.string.csv_import_ready_only) { _, _ ->
                confirmImport(ready, mapping)
            }
        }
        dialog.show()
    }

    private fun confirmImport(positions: List<Int>, mapping: IntArray) {
        val rows = dataSet
        val records = positions.map(rows::get)
        val headerCount = if (viewModel.headerLine in rows.indices || viewModel.bankStatement) 1 else 0
        val skipped = rows.size - headerCount - records.size
        val host = activity as? CsvImportActivity ?: return
        val duplicatePolicy = getString(
            if (host.reviewAllowsDuplicates) R.string.csv_duplicate_policy_allow
            else R.string.csv_duplicate_policy_skip
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.menu_import)
            .setMessage(getString(R.string.csv_confirm_reviewed_import, records.size, skipped) + "\n\n" + duplicatePolicy)
            .setPositiveButton(R.string.menu_import) { _, _ ->
                if (dataSet === rows) {
                    prefHandler.putString(
                        PrefKey.CSV_IMPORT_HEADER_TO_FIELD_MAP,
                        header2FieldMap.toString()
                    )
                    (activity as? CsvImportActivity)?.importData(records, mapping, skipped)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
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
