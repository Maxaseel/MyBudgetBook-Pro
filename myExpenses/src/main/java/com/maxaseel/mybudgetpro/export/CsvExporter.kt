package com.maxaseel.mybudgetpro.export

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import java.time.format.DateTimeFormatter
import java.nio.charset.Charset
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.util.AmountDisplay
import com.maxaseel.mybudgetpro.util.amountDisplay
import com.maxaseel.mybudgetpro.util.formatter
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.model.TransactionDTO
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.Criterion

const val CSV_INDICATOR = "*"
const val CSV_PART_INDICATOR = "-"
const val CSV_DATE_DISPLAY_FORMAT = "dd/MM/yyyy"
private val CSV_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd'\u200F'/MM'\u200F'/uuuu")

/**
 * @param account          Account to print
 * @param filter           only transactions matched by filter will be considered
 * @param notYetExportedP  if true only transactions not marked as exported will be handled
 * @param dateFormat       legacy export format; CSV dates use the fixed day/month/year layout
 * @param decimalSeparator , or .
 * @param encoding         the string describing the desired character encoding.
 * @param delimiter   , or ; or \t
 * @param withAccountColumn put account in column
 */
class CsvExporter(
    account: Account,
    currencyContext: CurrencyContext,
    filter: Criterion?,
    notYetExportedP: Boolean,
    dateFormat: String,
    decimalSeparator: Char,
    encoding: String,
    private val withHeader: Boolean,
    private val delimiter: Char,
    private val withAccountColumn: Boolean,
    private val splitCategoryLevels: Boolean = false,
    private val splitAmount: Boolean = true,
    timeFormat: String? = null,
    private val withOriginalAmount: Boolean = false,
    private val withEquivalentAmountHeader: Boolean = false,
    override val withEquivalentAmount: Boolean = false,
    override val categoryPathSeparator: String = " > ",
    private val withCurrencyColumn: Boolean = false,
    private val separateMainAndSubcategory: Boolean = false
) :
    AbstractExporter(
        account,
        currencyContext,
        filter,
        notYetExportedP,
        dateFormat,
        decimalSeparator,
        encoding
    ) {
    private val csvEncoding = encoding
    private val amountFormat = DecimalFormat().apply {
        decimalFormatSymbols = DecimalFormatSymbols().apply {
            this.decimalSeparator = decimalSeparator
            groupingSeparator = if (decimalSeparator == ',') '.' else ','
        }
        isGroupingUsed = true
        groupingSize = 3
        minimumFractionDigits = 0
        maximumFractionDigits = 340
    }

    private var display: AmountDisplay? = null
    private var displayContext: Context? = null

    private fun formatAmount(amount: BigDecimal, unit: CurrencyUnit = currencyUnit): String {
        val configured = display?.formatter(unit, checkNotNull(displayContext)) ?: return amountFormat.format(amount)
        // CSV can be imported again, so do not round away stored fractional digits.
        configured.maximumFractionDigits = maxOf(
            configured.maximumFractionDigits, amount.stripTrailingZeros().scale().coerceAtLeast(0)
        )
        return configured.format(amount)
    }
    private val timeFormatter: DateTimeFormatter? =
        timeFormat?.let { DateTimeFormatter.ofPattern(it) }

    private var numberOfCategoryColumns = 2

    override fun export(
        context: Context,
        outputStream: Lazy<Result<DocumentFile>>,
        append: Boolean
    ): Result<DocumentFile> {
        display = context.amountDisplay()
        displayContext = context
        val actualEncoding = if (csvEncoding == ENCODING_UTF_8_BOM) ENCODING_UTF_8 else csvEncoding
        if (!runCatching { Charset.forName(actualEncoding).newEncoder().canEncode('\u200F') }.getOrDefault(false)) {
            return Result.failure(IllegalArgumentException(context.getString(R.string.csv_export_unicode_required)))
        }
        if (separateMainAndSubcategory && categoryPathSeparator.isEmpty()) {
            return Result.failure(IllegalArgumentException(context.getString(R.string.csv_category_separator_required)))
        }
        numberOfCategoryColumns = context.contentResolver.query(
            BaseTransactionProvider.CATEGORY_DEPTH_URI,
            null,
            null,
            null,
            null
        )?.use {
            it.moveToFirst()
            it.getInt(0)
        } ?: numberOfCategoryColumns
        return super.export(context, outputStream, append)
    }

    override val format = ExportFormat.CSV

    override fun sanitizeCategoryLabel(label: String) = label

    override fun header(context: Context) = if (withHeader) {
        val columns = buildList {
            add(context.getString(R.string.split_transaction))
            add(context.getString(R.string.date))
            if (timeFormatter != null) {
                add(context.getString(R.string.time))
            }
            add(context.getString(R.string.payer_or_payee))
            if (splitAmount) {
                add(context.getString(R.string.income))
                add(context.getString(R.string.expense))
            } else {
                add(context.getString(R.string.amount))
            }
            if (withCurrencyColumn) {
                add(context.getString(R.string.currency))
            }
            if (separateMainAndSubcategory) {
                add(context.getString(R.string.pdf_main_category))
                add(context.getString(R.string.subcategory))
            } else if (splitCategoryLevels) {
                repeat(numberOfCategoryColumns) {
                    add(context.getString(R.string.category) + " " + (it + 1))
                }
            } else {
                add(context.getString(R.string.category))
            }
            add(context.getString(R.string.notes))
            add(context.getString(R.string.notes_2))
            add(context.getString(R.string.notes_3))
            add(context.getString(R.string.method))
            add(context.getString(R.string.status))
            add(context.getString(R.string.reference_number))
            add(context.getString(R.string.attachments))
            add(context.getString(R.string.tags))
            if (withOriginalAmount) {
                add(context.getString(R.string.menu_original_amount))
                add(
                    context.getString(R.string.menu_original_amount) + " (" +
                        context.getString(R.string.currency) +
                        ")"
                )
            }
            if (withEquivalentAmountHeader) {
                add(context.getString(R.string.menu_equivalent_amount))
            }
        }
        StringBuilder().apply {
            if (withAccountColumn) {
                appendQ(context.getString(R.string.account)).append(delimiter)
            }
            val iterator = columns.iterator()
            while (iterator.hasNext()) {
                val column = iterator.next()
                appendQ(column)
                if (iterator.hasNext()) {
                    append(delimiter)
                }
            }
            append("\n")
        }.toString()
    } else {
        null
    }

    private fun TransactionDTO.handleLabel(stringBuilder: StringBuilder) {
        with(stringBuilder) {
            if (separateMainAndSubcategory) {
                val path = catId?.let { categoryPaths[it] }.orEmpty()
                appendQ(transferAccount?.let { "[$it]" } ?: path.firstOrNull())
                append(delimiter)
                appendQ(if (transferAccount == null) path.drop(1).joinToString(categoryPathSeparator) else "")
                append(delimiter)
            } else if (splitCategoryLevels) {
                val path = catId?.let { categoryPaths[catId] }
                repeat(numberOfCategoryColumns) {
                    if (transferAccount != null) {
                        appendQ(if (it == 0) "[$transferAccount]" else "")
                    } else {
                        appendQ(path?.getOrNull(it))
                    }
                    append(delimiter)
                }
            } else {
                appendQ(fullLabel(categoryPaths))
                append(delimiter)
            }
        }
    }

    private fun TransactionDTO.handleAmount(stringBuilder: StringBuilder) {
        with(stringBuilder) {
            if (splitAmount) {
                val amountAbsCSV = formatAmount(amount.abs())
                val zeroCSV = if (display == null) "0" else formatAmount(BigDecimal.ZERO)
                appendQ((if (amount.signum() == 1) amountAbsCSV else zeroCSV))
                append(delimiter)
                appendQ((if (amount.signum() == -1) amountAbsCSV else zeroCSV))
            } else {
                appendQ(formatAmount(amount))
            }
            append(delimiter)
        }
    }

    private fun TransactionDTO.handleDateTime(stringBuilder: StringBuilder) {
        with(stringBuilder) {
            appendQ(CSV_DATE_FORMATTER.format(date))
            append(delimiter)
            if (timeFormatter != null) {
                appendQ(timeFormatter.format(date))
                append(delimiter)
            }
        }
    }

    private fun StringBuilder.handleList(list: List<String>?) {
        appendQ(list?.joinToString(", ") { if (it.contains(',')) "'$it'" else it })
    }

    override val useCategoryOfFirstPartForParent = false

    private fun StringBuilder.appendQ(s: String?): StringBuilder {
        append('"')
        s?.let { append(s.replace("\"", "\"\"")) }
        append('"')
        return this
    }

    override fun TransactionDTO.marshall(categoryPaths: Map<Long, List<String>>) =
        StringBuilder().apply {
            if (withAccountColumn) {
                appendQ(account.label).append(delimiter)
            }
            val splitIndicator = if (splits != null) CSV_INDICATOR else ""
            appendQ(splitIndicator)
            append(delimiter)
            handleDateTime(this)
            appendQ(payee)
            append(delimiter)
            handleAmount(this)
            if (withCurrencyColumn) {
                appendQ(currency)
                append(delimiter)
            }
            handleLabel(this)
            appendQ(comment)
            append(delimiter)
            appendQ(comment2)
            append(delimiter)
            appendQ(comment3)
            append(delimiter)
            appendQ(methodLabel)
            append(delimiter)
            appendQ(status?.symbol?.toString())
            append(delimiter)
            appendQ(referenceNumber)
            append(delimiter)
            handleList(attachmentFileNames)
            append(delimiter)
            handleList(tagList)
            if (withOriginalAmount) {
                append(delimiter)
                if (originalCurrency != null) {
                    appendQ(
                        formatAmount(originalAmount!!, currencyContext[originalCurrency])
                    )
                }
                append(delimiter)
                if (originalCurrency != null) {
                    appendQ(originalCurrency)
                }
            }
            if (withEquivalentAmountHeader) {
                append(delimiter)
                equivalentAmount?.let {
                    appendQ(formatAmount(it, currencyContext.homeCurrencyUnit))
                }
            }

            splits?.forEach {
                append("\n")
                if (withAccountColumn) {
                    appendQ("").append(delimiter)
                }
                appendQ(CSV_PART_INDICATOR)
                append(delimiter)
                it.handleDateTime(this@apply)
                appendQ(payee)
                append(delimiter)
                it.handleAmount(this@apply)
                if (withCurrencyColumn) {
                    appendQ(currency)
                    append(delimiter)
                }
                it.handleLabel(this@apply)
                appendQ(it.comment)
                append(delimiter)
                appendQ(it.comment2)
                append(delimiter)
                appendQ(it.comment3)
                append(delimiter)
                appendQ("")
                append(delimiter)
                appendQ("")
                append(delimiter)
                appendQ("")
                append(delimiter)
                appendQ("")
                append(delimiter)
                handleList(it.tagList)
                if (withOriginalAmount) {
                    append(delimiter)
                    if (it.originalCurrency != null) {
                        appendQ(
                            formatAmount(it.originalAmount!!, currencyContext[it.originalCurrency])
                        )
                    }
                    append(delimiter)
                    if (it.originalCurrency != null) {
                        appendQ(it.originalCurrency)
                    }
                }
                if (withEquivalentAmountHeader) {
                    append(delimiter)
                    it.equivalentAmount?.let {
                        appendQ(formatAmount(it, currencyContext.homeCurrencyUnit))
                    }
                }
            }
        }.toString()
}
