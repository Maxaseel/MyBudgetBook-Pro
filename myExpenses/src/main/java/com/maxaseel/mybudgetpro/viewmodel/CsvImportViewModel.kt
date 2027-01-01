package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.lifecycle.LiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.liveData
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.extractTagIds
import com.maxaseel.mybudgetpro.db2.findAnyOpenByLabel
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.io.ArabicStatementCsv
import com.maxaseel.mybudgetpro.io.BankStatementCsv
import com.maxaseel.mybudgetpro.io.CSVParser
import com.maxaseel.mybudgetpro.io.CsvAmountFormat
import com.maxaseel.mybudgetpro.io.CsvImportHistory
import com.maxaseel.mybudgetpro.io.csvAtomicOperation
import com.maxaseel.mybudgetpro.util.AmountDisplay
import com.maxaseel.mybudgetpro.util.formatter
import com.maxaseel.mybudgetpro.dialog.getDisplayName
import com.maxaseel.mybudgetpro.io.replaceCsvCell
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.util.ResultUnit
import java.io.InputStreamReader
import java.io.PushbackInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVRecord

data class AccountConfiguration(val id: Long, val currency: String, val type: AccountType)

private fun BooleanArray.saveSelection() = bundleOf("selection" to this)

private fun Bundle.restoreSelection() = getBooleanArray("selection")

// Keep saved-state and import lifecycle methods on their owning ViewModel.
@Suppress("TooManyFunctions")
class CsvImportViewModel(application: Application, val savedStateHandle: SavedStateHandle) :
    ImportDataViewModel(application) {

    companion object {
        const val KEY_SELECTED_ROWS = "SELECTED_ROWS"
        const val KEY_WITH_ACCOUNT_COLUMN = "WITH_ACCOUNT_COLUMN"
        const val KEY_HEADER_LINE_POSITION = "HEADER_LINE_POSITION"
        const val KEY_MAPPING = "MAPPING"
        private const val KEY_STATEMENT_EDITS = "BANK_STATEMENT_EDITS"
        private const val KEY_STATEMENT_SOURCE = "BANK_STATEMENT_SOURCE"
        private const val KEY_ACTIVE_CELL = "CSV_ACTIVE_CELL"
        private const val KEY_CSV_DATE_EDITS = "CSV_DATE_EDITS"
        private const val KEY_CSV_DATE_SOURCE = "CSV_DATE_SOURCE"
    }

    override val format = "CSV"

    private val _dataFlow = MutableStateFlow<List<CSVRecord>>(emptyList())
    val dataFlow: StateFlow<List<CSVRecord>> = _dataFlow

    private fun setDataInternal(data: List<CSVRecord>, fromProcessDeath: Boolean) {
        if (!fromProcessDeath) {
            savedStateHandle.remove<IntArray>(KEY_ACTIVE_CELL)
            selectedRows = BooleanArray(data.size) { true }
            headerLine = -1
            mapping = null
        }
        _dataFlow.value = data
    }

    var selectedRows: BooleanArray

    fun selectRow(position: Int) {
        selectedRows[position] = true
    }

    fun unselectRow(position: Int) {
        selectedRows[position] = false
    }

    fun isSelected(position: Int) = selectedRows[position]

    val activeCell: Pair<Int, Int>?
        get() = savedStateHandle.get<IntArray>(KEY_ACTIVE_CELL)?.takeIf { it.size == 2 }
            ?.let { it[0] to it[1] }

    fun activateCell(row: Int, column: Int) {
        require(row in _dataFlow.value.indices && column in 0 until _dataFlow.value[row].size())
        savedStateHandle[KEY_ACTIVE_CELL] = intArrayOf(row, column)
    }

    init {
        if (uri != null) {
            if (savedStateHandle.get<Boolean>("BANK_STATEMENT") == true) {
                try {
                    doParse(uri!!, delimiter!!, encoding!!, true)
                        ?: throw java.io.FileNotFoundException()
                } catch (_: Exception) {
                    // A moved, revoked or malformed source cannot safely restore the preview.
                    savedStateHandle["BANK_SOURCE_UNAVAILABLE"] = true
                    savedStateHandle[KEY_SELECTED_ROWS] = BooleanArray(0).saveSelection()
                    savedStateHandle[KEY_HEADER_LINE_POSITION] = -1
                    savedStateHandle.remove<IntArray>(KEY_MAPPING)
                    savedStateHandle.remove<Uri>("uri")
                }
            } else {
                doParse(uri!!, delimiter!!, encoding!!, true)
            }
        }
        selectedRows =
            savedStateHandle.get<Bundle>(KEY_SELECTED_ROWS)?.restoreSelection() ?: BooleanArray(0)
        savedStateHandle.setSavedStateProvider(KEY_SELECTED_ROWS) {
            selectedRows.saveSelection()
        }
    }

    var arabicStatement: Boolean
        get() = savedStateHandle.get<Boolean>("ARABIC_STATEMENT") == true
        private set(value) {
            savedStateHandle.set("ARABIC_STATEMENT", value)
        }

    var bankStatement: Boolean
        get() = savedStateHandle.get<Boolean>("BANK_STATEMENT") == true
        private set(value) {
            savedStateHandle.set("BANK_STATEMENT", value)
        }

    val bankSourceChanged: Boolean
        get() = savedStateHandle.get<Boolean>("BANK_SOURCE_CHANGED") == true

    val bankSourceUnavailable: Boolean
        get() = savedStateHandle.get<Boolean>("BANK_SOURCE_UNAVAILABLE") == true

    fun editStatementCell(row: Int, column: Int, value: String) {
        require(
            bankStatement && row in 1 until _dataFlow.value.size &&
                BankStatementCsv.isEditableColumn(column)
        )
        val rows = _dataFlow.value.toMutableList()
        rows[row] = BankStatementCsv.replaceCell(rows[row], column, value)
        val edits = Bundle(savedStateHandle.get<Bundle>(KEY_STATEMENT_EDITS) ?: Bundle())
        edits.putString("$row:$column", value)
        savedStateHandle[KEY_STATEMENT_EDITS] = edits
        _dataFlow.value = rows
    }

    fun applyDateToRows(positions: Set<Int>, column: Int, value: String) {
        val rows = _dataFlow.value.toMutableList()
        require(positions.isNotEmpty() && positions.all {
            it in rows.indices && it != headerLine && (!bankStatement || it != 0) && column in 0 until rows[it].size()
        })
        require(!bankStatement || column == 0)
        val key = if (bankStatement) KEY_STATEMENT_EDITS else KEY_CSV_DATE_EDITS
        val edits = Bundle(savedStateHandle.get<Bundle>(key) ?: Bundle())
        positions.forEach { row ->
            rows[row] = replaceCsvCell(rows[row], column, value)
            edits.putString("$row:$column", value)
        }
        savedStateHandle[key] = edits
        _dataFlow.value = rows
    }

    var withAccountColumn: Boolean
        get() = savedStateHandle.get<Boolean>(KEY_WITH_ACCOUNT_COLUMN) == true
        set(value) {
            savedStateHandle.set(KEY_WITH_ACCOUNT_COLUMN, value)
        }

    var headerLine: Int
        get() = savedStateHandle.get<Int>(KEY_HEADER_LINE_POSITION) ?: -1
        set(value) {
            savedStateHandle.set(KEY_HEADER_LINE_POSITION, value)
        }

    var mapping: IntArray?
        get() = savedStateHandle.get<IntArray>(KEY_MAPPING)
        set(value) {
            savedStateHandle.set(KEY_MAPPING, value)
        }

    // The review screen must not save against a different file or destination.
    var reviewSettings: ArrayList<String>?
        get() = savedStateHandle.get<ArrayList<String>>("CSV_REVIEW_SETTINGS")
        set(value) {
            savedStateHandle["CSV_REVIEW_SETTINGS"] = value
        }

    var uri: Uri?
        get() = savedStateHandle.get<Uri>("uri")
        set(value) {
            savedStateHandle.set("uri", value)
        }

    var delimiter: Char?
        get() = savedStateHandle.get<Char>("delimiter")
        set(value) {
            savedStateHandle.set("delimiter", value)
        }

    var encoding: String?
        get() = savedStateHandle.get<String>("encoding")
        set(value) {
            savedStateHandle.set("encoding", value)
        }

    fun parseFile(
        uri: Uri,
        delimiter: Char,
        encoding: String,
        statementCategory: String = "",
        statementAccount: String = "",
        statementAccountId: Long = 0L,
        keepStatementNotes: Boolean = false
    ): LiveData<Result<Unit>> {
        // Never leave a previous preview importable after a new file fails to parse.
        setDataInternal(emptyList(), false)
        bankStatement = false
        arabicStatement = false
        this.uri = uri
        this.delimiter = delimiter
        this.encoding = encoding
        savedStateHandle["BANK_CATEGORY"] = statementCategory
        savedStateHandle["BANK_ACCOUNT"] = statementAccount
        savedStateHandle["BANK_ACCOUNT_ID"] = statementAccountId
        savedStateHandle["BANK_KEEP_NOTES"] = keepStatementNotes
        savedStateHandle[KEY_STATEMENT_EDITS] = Bundle()
        savedStateHandle[KEY_CSV_DATE_EDITS] = Bundle()
        savedStateHandle.remove<String>(KEY_CSV_DATE_SOURCE)
        savedStateHandle["BANK_SOURCE_CHANGED"] = false
        savedStateHandle["BANK_SOURCE_UNAVAILABLE"] = false
        return liveData(Dispatchers.IO) {
            try {
                doParse(uri, delimiter, encoding)
                    ?: throw java.lang.Exception("OpenInputStream returned null")
                emit(ResultUnit)
            } catch (e: Exception) {
                emit(Result.failure(e))
            }
        }
    }

    private fun doParse(
        uri: Uri,
        delimiter: Char,
        encoding: String,
        fromProcessDeath: Boolean = false
    ): Unit? = contentResolver.openInputStream(uri)?.use {
        val input = PushbackInputStream(it, ArabicStatementCsv.MAX_HEADER_BYTES)
        val bankLayout = BankStatementCsv.detectAndRewind(input, encoding)
        val wasBankStatement = bankStatement
        bankStatement = bankLayout != null
        arabicStatement = bankStatement || ArabicStatementCsv.detectAndRewind(input)
        val reader = InputStreamReader(
            input,
            if (arabicStatement &&
                !bankStatement
            ) {
                "UTF-8"
            } else {
                encoding
            }
        ).buffered()
        if (arabicStatement) {
            reader.mark(1)
            if (reader.read() != '\uFEFF'.code) reader.reset()
        }
        val parsed = CSVFormat.DEFAULT.withDelimiter(
            bankLayout?.delimiter ?: if (arabicStatement) ';' else delimiter
        )
            .parse(reader).records
        val fingerprint = BankStatementCsv.fingerprint(parsed)
        if (fromProcessDeath && savedStateHandle.get<String>(KEY_CSV_DATE_SOURCE) != null &&
            savedStateHandle.get<String>(KEY_CSV_DATE_SOURCE) != fingerprint
        ) {
            savedStateHandle[KEY_CSV_DATE_EDITS] = Bundle()
            clearStatementReview(parsed.size, header = -1)
        }
        savedStateHandle[KEY_CSV_DATE_SOURCE] = fingerprint
        if (fromProcessDeath && wasBankStatement && bankLayout == null) {
            clearStatementReview(parsed.size, header = -1)
        }
        val data = if (bankLayout ==
            null
        ) {
            parsed.toMutableList().also { if (fromProcessDeath) restoreCsvDateEdits(it) }
        } else {
            prepareStatement(parsed, bankLayout, fromProcessDeath)
        }
        setDataInternal(data, fromProcessDeath)
    }

    private fun restoreCsvDateEdits(rows: MutableList<CSVRecord>) {
        val edits = savedStateHandle.get<Bundle>(KEY_CSV_DATE_EDITS) ?: return
        for (key in edits.keySet()) {
            val indices = key.split(':').mapNotNull(String::toIntOrNull)
            if (indices.size != 2) continue
            val (row, column) = indices
            if (row in rows.indices && column in 0 until rows[row].size()) {
                rows[row] = replaceCsvCell(rows[row], column, edits.getString(key).orEmpty())
            }
        }
    }

    private fun clearStatementReview(rowCount: Int, header: Int) {
        savedStateHandle.remove<IntArray>(KEY_ACTIVE_CELL)
        savedStateHandle[KEY_STATEMENT_EDITS] = Bundle()
        savedStateHandle[KEY_SELECTED_ROWS] = BooleanArray(rowCount).saveSelection()
        savedStateHandle[KEY_HEADER_LINE_POSITION] = header
        savedStateHandle.remove<IntArray>(KEY_MAPPING)
        savedStateHandle["BANK_SOURCE_CHANGED"] = true
    }

    private fun prepareStatement(
        rows: List<CSVRecord>,
        layout: BankStatementCsv.Layout,
        restoring: Boolean
    ): List<CSVRecord> {
        require((savedStateHandle.get<Long>("BANK_ACCOUNT_ID") ?: 0L) > 0L) {
            getApplication<Application>().getString(R.string.bank_statement_select_account)
        }
        val transformed = BankStatementCsv.transform(
            rows,
            layout,
            savedStateHandle.get<String>("BANK_CATEGORY").orEmpty(),
            savedStateHandle.get<String>("BANK_ACCOUNT").orEmpty(),
            savedStateHandle.get<Boolean>("BANK_KEEP_NOTES") == true
        ).toMutableList()
        val sourceHash = BankStatementCsv.fingerprint(rows)
        if (restoring && savedStateHandle.get<String>(KEY_STATEMENT_SOURCE) != sourceHash) {
            clearStatementReview(transformed.size, header = 0)
        }
        savedStateHandle[KEY_STATEMENT_SOURCE] = sourceHash
        if (restoring) restoreStatementEdits(transformed)
        return transformed
    }

    private fun restoreStatementEdits(rows: MutableList<CSVRecord>) {
        val edits = savedStateHandle.get<Bundle>(KEY_STATEMENT_EDITS) ?: return
        for (key in edits.keySet()) {
            val indices = key.split(':').mapNotNull(String::toIntOrNull)
            if (indices.size != 2) continue
            val (row, column) = indices
            if (row in 1 until rows.size && BankStatementCsv.isEditableColumn(column)) {
                rows[row] =
                    BankStatementCsv.replaceCell(rows[row], column, edits.getString(key).orEmpty())
            }
        }
    }

    private fun validateStatementImport(accountId: Long, mapping: IntArray, rows: List<CSVRecord>) {
        require(accountId > 0L && accountId == savedStateHandle.get<Long>("BANK_ACCOUNT_ID")) {
            getApplication<Application>().getString(R.string.bank_statement_account_changed)
        }
        val expected = listOf(
            R.string.payer_or_payee, R.string.reference_number, R.string.category,
            R.string.subcategory, R.string.discard, R.string.amount, R.string.notes,
            R.string.notes_2, R.string.discard
        )
        val dateField = mapping.firstOrNull()
        val validMapping =
            dateField in listOf(R.string.date, R.string.booking_date) && mapping.drop(1) == expected
        require(
            validMapping && rows.isNotEmpty() &&
                rows.none { BankStatementCsv.invalidColumn(it) != null }
        ) {
            getApplication<Application>().getString(R.string.bank_statement_review_required)
        }
    }

    // Keep the database import and its bulk-operation cleanup together.
    @Suppress("LongMethod")
    fun importData(
        data: List<CSVRecord>,
        columnToFieldMap: IntArray,
        dateFormat: QifDateFormat,
        autoFill: Boolean,
        accountConfiguration: AccountConfiguration,
        uri: Uri,
        ignoreExistingTransactions: Boolean = false,
        amountFormat: CsvAmountFormat = CsvAmountFormat.LEGACY,
        discardedRows: Int = 0
    ): LiveData<Result<List<ImportResult>>> {
        val display = AmountDisplay.read(prefHandler)
        return liveData(context = coroutineContext()) {
            emit(
            runCatching {
                if (bankStatement) {
                    validateStatementImport(
                        accountConfiguration.id,
                        columnToFieldMap,
                        data
                    )
                }
                val currencyUnit = currencyContext[accountConfiguration.currency]
                require(currencyUnit.code != "XXX" || currencyUnit.fractionDigits >= 0) {
                    getApplication<Application>().getString(R.string.csv_no_currency_unavailable)
                }
                val categorySeparator = prefHandler.requireString(
                    PrefKey.CSV_EXPORT_CATEGORY_SEPARATOR,
                    " > "
                )
                val accountCurrencies = mutableMapOf<String, CurrencyUnit>()
                val currencyForAccount: ((String) -> CurrencyUnit)? =
                    if (columnToFieldMap.contains(R.string.account) &&
                        (currencyUnit.code == "XXX" || amountFormat == CsvAmountFormat.CURRENCY_DISPLAY)
                    ) {
                        { label ->
                            accountCurrencies.getOrPut(label) {
                                label.takeIf { it.isNotEmpty() }?.let(repository::findAnyOpenByLabel)
                                    ?.let(repository::loadAccount)
                                    ?.let { currencyContext[it.currency] } ?: currencyUnit
                            }
                        }
                    } else null
                val displayAmountFormatter = display?.let { configured ->
                    { unit: CurrencyUnit -> configured.formatter(unit, localizedContext) }
                }
                val parser = CSVParser(
                    localizedContext,
                    data,
                    columnToFieldMap,
                    dateFormat,
                    currencyUnit,
                    accountConfiguration.type,
                    categorySeparator,
                    arabicStatement,
                    currencyForAccount,
                    amountFormat,
                    displayAmountFormatter
                )
                parser.parse()
                val accounts = parser.accounts

                contentResolver.call(
                    TransactionProvider.DUAL_URI,
                    TransactionProvider.METHOD_BULK_START,
                    null,
                    null
                )

                try {
                    contentResolver.csvAtomicOperation { db ->
                        clearImportState()
                        val insertedIds = mutableListOf<Long>()
                        if (columnToFieldMap.indexOf(R.string.account) > -1) {
                            insertAccounts(accounts, currencyUnit, uri)
                        } else {
                            accountTitleToAccount[accounts[0].memo] =
                                if (accountConfiguration.id == 0L) {
                                    Account(
                                        label = getString(R.string.pref_import_title, "CSV"),
                                        currency = accountConfiguration.currency,
                                        openingBalance = 0,
                                        type = accountConfiguration.type
                                    ).createIn(repository)
                                } else {
                                    repository.loadAccount(accountConfiguration.id)!!
                                }
                        }

                        insertPayees(parser.payees)
                        repository.extractTagIds(parser.tags, tagToId)
                        insertCategories(parser.categories, false, categorySeparator)

                        val results = insertTransactions(
                            accounts,
                            currencyUnit,
                            autoFill,
                            skipExisting = !ignoreExistingTransactions,
                            mappedFields = columnToFieldMap.toSet(),
                            useAccountCurrency = columnToFieldMap.contains(R.string.account),
                            onInserted = { insertedIds.add(it) }
                        ).filterNotNull()
                        CsvImportHistory.record(
                            db, contentResolver.getDisplayName(uri), insertedIds,
                            results.sumOf { it.skippedCount } + discardedRows
                        )
                        results
                    }
                } finally {
                    contentResolver.call(
                        TransactionProvider.DUAL_URI,
                        TransactionProvider.METHOD_BULK_END,
                        null,
                        null
                    )
                }
            }
            )
        }
    }
}
