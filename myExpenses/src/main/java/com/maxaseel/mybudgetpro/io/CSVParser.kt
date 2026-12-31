package com.maxaseel.mybudgetpro.io

import android.content.Context
import java.math.BigDecimal
import java.time.LocalTime
import java.util.Calendar
import java.util.Date
import org.apache.commons.csv.CSVRecord
import org.apache.commons.text.StringTokenizer
import org.apache.commons.text.matcher.StringMatcherFactory
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.export.CSV_INDICATOR
import com.maxaseel.mybudgetpro.export.CSV_PART_INDICATOR
import com.maxaseel.mybudgetpro.export.CategoryInfo
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.export.qif.QifUtils
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.util.timeFormatter

class CSVParser(
    private val context: Context,
    private val data: List<CSVRecord>,
    private val columnToFieldMap: IntArray,
    private val dateFormat: QifDateFormat,
    private val currency: CurrencyUnit,
    private val type: AccountType,
    private val categorySeparator: String = ":",
    private val arabicStatement: Boolean = false,
    private val currencyForAccount: ((String) -> CurrencyUnit)? = null
) {

    private val accountBuilders: MutableSet<ImportAccount.Builder> = mutableSetOf()

    val accounts: List<ImportAccount> by lazy {
        accountBuilders.map { it.build() }
    }

    val categories: MutableSet<CategoryInfo> = mutableSetOf()
    val payees: MutableSet<String> = mutableSetOf()
    val tags: MutableSet<String> = mutableSetOf()

    private fun requireAccount(label: String) =
        accountBuilders.find { it.memo == label } ?: ImportAccount.Builder().memo(label)
            .typeInternal(type.name)
            .also {
                accountBuilders.add(it)
            }

    private fun saveGetFromRecord(record: CSVRecord, index: Int) =
        if (record.size() > index) record[index].trim() else ""

    private fun parseAmount(value: String, currency: CurrencyUnit): BigDecimal {
        val amount = if (arabicStatement) {
            ArabicStatementCsv.amount(value).also {
                require(it.precision() - it.scale() <= 18 - currency.fractionDigits) {
                    "Statement amount exceeds supported size"
                }
            }
        } else QifUtils.parseMoney(value, currency)
        if (currency.code == "XXX") {
            require(amount.stripTrailingZeros().scale() <= currency.fractionDigits) {
                context.getString(R.string.csv_no_currency_precision, currency.fractionDigits)
            }
        }
        return amount
    }

    private fun parseMappedDate(
        record: CSVRecord,
        column: Int,
        field: Int,
        useStatementFormat: Boolean = false
    ): Date {
        val value = saveGetFromRecord(record, column)
        return try {
            if (useStatementFormat) ArabicStatementCsv.date(value)
            else QifUtils.parseCsvDate(value, dateFormat)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: java.time.DateTimeException) {
            null
        } ?: throw CsvInvalidDateException(record.recordNumber, field)
    }

    fun parse() {
        val columnIndexAccount = columnToFieldMap.indexOf(R.string.account)
        val columnIndexAmount = columnToFieldMap.indexOf(R.string.amount)
        val columnIndexExpense = columnToFieldMap.indexOf(R.string.expense)
        val columnIndexIncome = columnToFieldMap.indexOf(R.string.income)
        val columnIndexDate = columnToFieldMap.indexOf(R.string.date).takeIf { it > -1 }
            ?: columnToFieldMap.indexOf(R.string.booking_date)
        val columnIndexValueDate = columnToFieldMap.indexOf(R.string.value_date)
        val columnIndexTime = columnToFieldMap.indexOf(R.string.time)
        val columnIndexPayee = columnToFieldMap.indexOf(R.string.payer_or_payee)
        val columnIndexNotes = columnToFieldMap.indexOf(R.string.notes)
        val columnIndexNotes2 = columnToFieldMap.indexOf(R.string.notes_2)
        val columnIndexNotes3 = columnToFieldMap.indexOf(R.string.notes_3)
        val columnIndexCategory = columnToFieldMap.indexOf(R.string.category)
        val columnIndexSubcategory = columnToFieldMap.indexOf(R.string.subcategory)
        val columnIndexMethod = columnToFieldMap.indexOf(R.string.method)
        val columnIndexStatus = columnToFieldMap.indexOf(R.string.status)
        val columnIndexNumber = columnToFieldMap.indexOf(R.string.reference_number)
        val columnIndexSplit = columnToFieldMap.indexOf(R.string.split_transaction)
        val defaultAccount = ImportAccount.Builder()

        var isSplitParent = false
        var isSplitPart = false
        var splitParent: ImportTransaction.Builder? = null
        var splitParentCurrency: CurrencyUnit? = null
        for (record in data) {
            val transaction = ImportTransaction.Builder()
            if (columnIndexSplit != -1) {
                val split = saveGetFromRecord(record, columnIndexSplit)
                isSplitPart = split == CSV_PART_INDICATOR
                isSplitParent = split == CSV_INDICATOR
            }
            val rowCurrency = if (isSplitPart && splitParent != null) {
                splitParentCurrency ?: currency
            } else if (columnIndexAccount >= 0 && currencyForAccount != null) {
                currencyForAccount.invoke(saveGetFromRecord(record, columnIndexAccount))
            } else currency
            if (isSplitParent) splitParentCurrency = rowCurrency

            transaction.amount(
                try {
                    if (columnIndexAmount != -1) {
                        parseAmount(saveGetFromRecord(record, columnIndexAmount), rowCurrency)
                    } else {
                        val income = if (columnIndexIncome != -1) {
                            saveGetFromRecord(record, columnIndexIncome).takeIf { it.isNotEmpty() }
                                ?.let { parseAmount(it, rowCurrency) }?.abs() ?: BigDecimal.ZERO
                        } else {
                            BigDecimal(0)
                        }
                        val expense = if (columnIndexExpense != -1) {
                            saveGetFromRecord(record, columnIndexExpense).takeIf { it.isNotEmpty() }
                                ?.let { parseAmount(it, rowCurrency) }?.abs() ?: BigDecimal.ZERO
                        } else {
                            BigDecimal(0)
                        }
                        income.subtract(expense)
                    }
                } catch (error: IllegalArgumentException) {
                    if (arabicStatement || currency.code == "XXX") throw error
                    BigDecimal.ZERO
                }
            )

            if (!isSplitParent && columnIndexCategory != -1) {
                val category: String = saveGetFromRecord(record, columnIndexCategory)
                if (category != "") {
                    val subCategory = if (columnIndexSubcategory != -1) {
                        saveGetFromRecord(
                            record,
                            columnIndexSubcategory
                        )
                    } else {
                        ""
                    }
                    if (category == context.getString(R.string.transfer) &&
                        subCategory != "" &&
                        QifUtils.isTransferCategory(subCategory)
                    ) {
                        transaction.toAccount(subCategory.substring(1, subCategory.length - 1))
                    } else if (QifUtils.isTransferCategory(category)) {
                        transaction.toAccount(category.substring(1, category.length - 1))
                    } else {
                        val category1 = category +
                            (
                                subCategory.takeIf { it.isNotEmpty() }
                                    ?.let { "$categorySeparator$it" } ?: ""
                                )
                        categories.add(CategoryInfo(category1))
                        transaction.category(category1)
                    }
                }
            }
            val date = columnIndexDate.takeIf { it != -1 }?.let {
                parseMappedDate(record, it, columnToFieldMap[it], arabicStatement)
            }
            if (columnIndexTime != -1) {
                val cal = Calendar.getInstance().apply { date?.let { time = it } }
                try {
                    LocalTime.parse(saveGetFromRecord(record, columnIndexTime), context.timeFormatter)
                } catch (_: java.time.DateTimeException) {
                    null
                }?.let {
                    cal[Calendar.HOUR_OF_DAY] = it.hour
                    cal[Calendar.MINUTE] = it.minute
                    cal[Calendar.SECOND] = it.second
                }
                transaction.date(cal.time)
            } else {
                date?.let(transaction::date)
            }
            if (columnIndexValueDate != -1 && saveGetFromRecord(record, columnIndexValueDate).isNotBlank()) {
                transaction.valueDate(parseMappedDate(record, columnIndexValueDate, R.string.value_date))
            }
            if (columnIndexPayee != -1) {
                saveGetFromRecord(record, columnIndexPayee).takeIf { it.isNotEmpty() }?.let {
                    payees.add(it)
                    transaction.payee(it)
                }
            }
            if (columnIndexNotes != -1) {
                transaction.memo(if (record.size() > columnIndexNotes) record[columnIndexNotes] else "")
            }
            if (columnIndexNotes2 != -1) {
                transaction.memo2(if (record.size() > columnIndexNotes2) record[columnIndexNotes2] else "")
            }
            if (columnIndexNotes3 != -1) {
                transaction.memo3(if (record.size() > columnIndexNotes3) record[columnIndexNotes3] else "")
            }
            if (columnIndexMethod != -1) {
                transaction.method(saveGetFromRecord(record, columnIndexMethod))
            }
            if (columnIndexStatus != -1) {
                transaction.status(saveGetFromRecord(record, columnIndexStatus))
            }
            if (columnIndexNumber != -1) {
                transaction.number(saveGetFromRecord(record, columnIndexNumber))
            }
            columnToFieldMap.indexOf(R.string.tags).takeIf { it != -1 }?.let { it ->
                saveGetFromRecord(record, it).takeIf { it.isNotEmpty() }?.let { tagList ->
                    val tokenizer = StringTokenizer(tagList)
                    tokenizer.quoteMatcher = StringMatcherFactory.INSTANCE.quoteMatcher()
                    tokenizer.delimiterMatcher = StringMatcherFactory.INSTANCE.commaMatcher()
                    with(tokenizer.tokenList.filterNotNull()) {
                        transaction.addTags(this)
                        tags.addAll(this)
                    }
                }
            }
            if (isSplitParent) {
                splitParent = transaction
            }
            if (isSplitPart) {
                splitParent?.addSplit(transaction)
            } else {
                (
                    if (columnIndexAccount != -1) {
                        requireAccount(saveGetFromRecord(record, columnIndexAccount))
                    } else {
                        defaultAccount
                    }
                    )
                    .addTransaction(transaction)
            }
        }
        if (columnIndexAccount == -1) {
            accountBuilders.add(defaultAccount)
        }
    }
}

internal class CsvInvalidDateException(val recordNumber: Long, val field: Int) : IllegalArgumentException()
