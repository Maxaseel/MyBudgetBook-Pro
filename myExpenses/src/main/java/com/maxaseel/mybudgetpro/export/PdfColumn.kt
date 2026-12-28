package com.maxaseel.mybudgetpro.export

import androidx.annotation.StringRes
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.ExportFormat
import java.math.BigDecimal
import org.json.JSONObject

enum class PdfColumn(@param:StringRes val label: Int, val key: String, val weight: Float = 1.4f) {
    ROW_NUMBER(R.string.export_pdf_row_number, "rowNumber", 0.7f),
    NAME(R.string.transaction_person_name, "name", 2.5f),
    DATE(R.string.date, "date"),
    REFERENCE(R.string.reference_number, "reference"),
    MAIN_CATEGORY(R.string.pdf_main_category, "mainCategory", 2f),
    SUBCATEGORY(R.string.subcategory, "subCategory", 2f),
    ACCOUNT(R.string.account, "account", 2f),
    AMOUNT(R.string.amount, "amountDisplay"),
    NOTES(R.string.notes, "notes", 2.5f),
    NOTES_2(R.string.notes_2, "notes2", 2.5f),
    NOTES_3(R.string.notes_3, "notes3", 2.5f),
    CURRENCY(R.string.currency, "currency"),
    METHOD(R.string.method, "method"),
    STATUS(R.string.status, "status"),
    SPLIT(R.string.split_transaction, "split"),
    TRANSFER_ACCOUNT(R.string.pdf_transfer_account, "transferAccount", 2f),
    ORIGINAL_AMOUNT(R.string.menu_original_amount, "originalAmount"),
    ORIGINAL_CURRENCY(R.string.pdf_original_currency, "originalCurrency"),
    ATTACHMENTS(R.string.attachments, "attachments", 2f),
    TAGS(R.string.tags, "tags", 2f)
}

internal val defaultPdfColumns = listOf(
    PdfColumn.ROW_NUMBER, PdfColumn.NAME, PdfColumn.DATE, PdfColumn.REFERENCE, PdfColumn.MAIN_CATEGORY,
    PdfColumn.SUBCATEGORY, PdfColumn.ACCOUNT, PdfColumn.AMOUNT, PdfColumn.NOTES,
    PdfColumn.NOTES_2, PdfColumn.NOTES_3
)

internal fun pdfRowValues(entry: JSONObject, columns: List<PdfColumn>): List<String> =
    columns.map { entry.optString(it.key, "") }

internal fun pdfIncludesTotals(columns: Collection<PdfColumn>): Boolean = PdfColumn.AMOUNT in columns

internal fun pdfColumnsAreValid(columns: Collection<PdfColumn>, summary: Boolean): Boolean =
    columns.isNotEmpty() && (!summary || (PdfColumn.AMOUNT in columns &&
        (PdfColumn.MAIN_CATEGORY in columns || PdfColumn.SUBCATEGORY in columns)))

internal fun pdfExportIsReady(format: ExportFormat, columns: Collection<PdfColumn>, confirmed: Boolean): Boolean =
    (format != ExportFormat.PDF && format != ExportFormat.PDF_SUMMARY) ||
        (confirmed && pdfColumnsAreValid(columns, format == ExportFormat.PDF_SUMMARY))

internal fun pdfSummaryCurrenciesAreValid(currencies: Collection<String>, columns: Collection<PdfColumn>): Boolean =
    PdfColumn.CURRENCY in columns || currencies.distinct().size <= 1

internal fun addPdfSummary(
    totals: MutableMap<Triple<String, String, String>, Pair<BigDecimal, BigDecimal>>,
    entry: JSONObject,
    columns: Collection<PdfColumn>,
    unmapped: String
) {
    if (!entry.getBoolean("summary")) return
    var main = entry.optString("mainCategory").takeIf { PdfColumn.MAIN_CATEGORY in columns }.orEmpty()
    var sub = entry.optString("subCategory").takeIf { PdfColumn.SUBCATEGORY in columns }.orEmpty()
    if (main.isBlank() && sub.isBlank()) {
        if (PdfColumn.MAIN_CATEGORY in columns) main = unmapped else sub = unmapped
    }
    val key = Triple(main, sub, entry.getString("currency"))
    val amount = BigDecimal(entry.getString("amount"))
    val (income, expenses) = totals[key] ?: (BigDecimal.ZERO to BigDecimal.ZERO)
    totals[key] = if (amount.signum() < 0) income to expenses.add(amount) else income.add(amount) to expenses
}
