package com.maxaseel.mybudgetpro.export

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import android.graphics.Color
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.export.pdf.NativePdfWriter
import com.maxaseel.mybudgetpro.export.pdf.PdfAlign
import com.maxaseel.mybudgetpro.export.pdf.PdfBorders
import com.maxaseel.mybudgetpro.export.pdf.PdfCell
import com.maxaseel.mybudgetpro.export.pdf.PdfPadding
import com.maxaseel.mybudgetpro.export.pdf.PdfTextStyle
import com.maxaseel.mybudgetpro.export.pdf.PdfTablePageFooter
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.model.TransactionDTO
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.amountDisplay
import com.maxaseel.mybudgetpro.util.formatter
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import java.text.DecimalFormat
import org.json.JSONObject

/** Reuses the transaction export query and streams its rows into a PDF document. */
class PdfExporter(
    account: Account,
    currencyContext: CurrencyContext,
    filter: Criterion?,
    notYetExportedP: Boolean,
    dateFormat: String,
    private val pdfDecimalSeparator: Char,
    private val withSummary: Boolean,
    private val columns: List<PdfColumn>,
    private val headerStyle: PdfHeaderStyle = PdfHeaderStyle()
) : AbstractExporter(account, currencyContext, filter, notYetExportedP, dateFormat, pdfDecimalSeparator, ENCODING_UTF_8) {
    override val format = if (withSummary) ExportFormat.PDF_SUMMARY else ExportFormat.PDF
    override val useCategoryOfFirstPartForParent = false
    override fun header(context: Context): String? = null
    override fun recordDelimiter(isLastLine: Boolean): String? = null

    override fun TransactionDTO.marshall(categoryPaths: Map<Long, List<String>>): String = buildString {
        fun row(dto: TransactionDTO, part: Boolean, void: Boolean) {
            val category = dto.catId?.let { categoryPaths[it] }.orEmpty()
            append(JSONObject().apply {
                put("date", dateFormatter.format(dto.date))
                put("name", dto.payee.orEmpty())
                put("reference", dto.referenceNumber.orEmpty())
                put("notes", dto.comment.orEmpty())
                put("notes2", dto.comment2.orEmpty())
                put("notes3", dto.comment3.orEmpty())
                put("mainCategory", category.firstOrNull().orEmpty())
                put("subCategory", category.drop(1).joinToString(" > "))
                put("account", account.label)
                put("amount", dto.amount.toPlainString())
                put("amountDisplay", (nfFormats.getValue(currencyContext[dto.currency]).clone() as DecimalFormat).apply {
                    isGroupingUsed = true
                    decimalFormatSymbols = decimalFormatSymbols.apply {
                        groupingSeparator = if (pdfDecimalSeparator == '.') ',' else '.'
                    }
                }.format(dto.amount))
                put("currency", dto.currency)
                put("method", dto.methodLabel.orEmpty())
                put("status", dto.status?.name.orEmpty())
                put("split", if (part) "-" else if (dto.splits != null) "*" else "")
                put("transferAccount", dto.transferAccount.orEmpty())
                put("originalAmount", dto.originalAmount?.toPlainString().orEmpty())
                put("originalCurrency", dto.originalCurrency.orEmpty())
                put("attachments", dto.attachmentFileNames?.joinToString(", ").orEmpty())
                put("tags", dto.tagList?.joinToString(", ").orEmpty())
                put("part", part)
                put("void", void)
                put("summary", !void && dto.splits == null && dto.transferAccount == null)
            }.toString()).append('\n')
            dto.splits?.forEach { row(it, true, void) }
        }
        row(this@marshall, false, status == CrStatus.VOID)
    }

    fun exportRows(context: Context, rows: File): Result<DocumentFile> =
        super.export(context, lazy { Result.success(DocumentFile.fromFile(rows)) }, false)

    override fun export(context: Context, outputStream: Lazy<Result<DocumentFile>>, append: Boolean): Result<DocumentFile> {
        require(!append) { "A PDF cannot be appended in place" }
        if (!pdfColumnsAreValid(columns, withSummary)) {
            return Result.failure(IllegalArgumentException(context.getString(R.string.export_pdf_columns_error)))
        }
        val rows = File.createTempFile("pdf-rows-", ".jsonl", context.cacheDir)
        return try {
            exportRows(context, rows).fold(
                onSuccess = { writePdf(context, outputStream, listOf(rows), withSummary, columns, pdfDecimalSeparator, headerStyle) },
                onFailure = { Result.failure(it) }
            )
        } finally {
            rows.delete()
        }
    }

    companion object {
        fun writePdf(
            context: Context,
            output: Lazy<Result<DocumentFile>>,
            files: List<File>,
            withSummary: Boolean,
            columns: List<PdfColumn>,
            decimalSeparator: Char = '.',
            headerStyle: PdfHeaderStyle = PdfHeaderStyle()
        ): Result<DocumentFile> = runCatching {
            require(pdfColumnsAreValid(columns, withSummary)) { context.getString(R.string.export_pdf_columns_error) }
            val summaries = linkedMapOf<Triple<String, String, String>, Pair<BigDecimal, BigDecimal>>()
            val periodTotals = linkedMapOf<String, PdfAmountTotals>()
            val includeTotals = pdfIncludesTotals(columns)
            if (includeTotals) {
                files.forEach { file -> file.useLines { lines -> lines.forEach { line ->
                    periodTotals.addPdfContribution(pdfAmountContribution(JSONObject(line)))
                } } }
            }
            var rowNumber = 0L
            val staged = File.createTempFile("export-pdf-", ".pdf", context.cacheDir)
            try {
                val borders = PdfBorders(top = true, bottom = true, left = true, right = true)
                val padding = PdfPadding.all(3f)
                NativePdfWriter.fromPreferences(context, context.injector.prefHandler()).use { writer ->
                    writer.addParagraph(context.getString(R.string.import_select_transactions), PdfTextStyle.TITLE)
                    fun heading(text: String) = PdfCell.text(
                        headerStyle.styledText(text, writer.baseFontSizePt), PdfTextStyle.BOLD,
                        PdfAlign.CENTER, padding = padding, borders = borders, backgroundColor = headerStyle.color
                    )
                    val display = context.amountDisplay()
                    val formats = mutableMapOf<String, DecimalFormat>()
                    fun formatAmount(currency: String, amount: BigDecimal): String = formats.getOrPut(currency) {
                        val unit = context.injector.currencyContext()[currency]
                        display?.formatter(unit, context) ?: Utils.getDecimalFormat(unit, decimalSeparator).apply {
                            isGroupingUsed = true
                            decimalFormatSymbols = decimalFormatSymbols.apply {
                                groupingSeparator = if (decimalSeparator == '.') ',' else '.'
                            }
                        }
                    }.format(amount)
                    val showCurrency = periodTotals.size > 1
                    fun amountsText(totals: Map<String, PdfAmountTotals>): String =
                        if (totals.isEmpty()) "0" else totals.entries.joinToString("\n") { (currency, total) ->
                            formatAmount(currency, total.balance) + if (showCurrency) " $currency" else ""
                        }
                    fun pageFooterCells(totals: Map<String, PdfAmountTotals>): List<PdfCell> {
                        val label = context.getString(R.string.export_pdf_page_total)
                        val value = amountsText(totals)
                        val background = Color.rgb(232, 245, 233)
                        fun cell(text: String) = PdfCell.text(text, PdfTextStyle.BOLD, PdfAlign.CENTER,
                            padding = padding, borders = borders, backgroundColor = background)
                        if (columns.size == 1) return listOf(cell("$label: $value"))
                        val amountIndex = columns.indexOf(PdfColumn.AMOUNT).takeIf { it >= 0 } ?: columns.lastIndex
                        val labelIndex = columns.indices.first { it != amountIndex }
                        return columns.indices.map { index ->
                            cell(when (index) { labelIndex -> label; amountIndex -> value; else -> "" })
                        }
                    }
                    val pageTotals = PdfPageTotals()
                    val pageFooter = PdfTablePageFooter(
                        preview = { pageFooterCells(pageTotals.preview()) },
                        onRowStart = pageTotals::startRow,
                        finishPage = { pageFooterCells(pageTotals.finishPage()) }
                    )
                    writer.table(
                        weights = columns.map { it.weight }.toFloatArray(),
                        header = columns.map { heading(context.getString(it.label)) },
                        pageFooter = pageFooter.takeIf { includeTotals }
                    ) {
                        files.forEach { file -> file.useLines { lines -> lines.forEach { line ->
                            val entry = JSONObject(line).put("rowNumber", ++rowNumber)
                            val amount = BigDecimal(entry.getString("amount"))
                            if (includeTotals) pageTotals.stage(pdfAmountContribution(entry))
                            val values = pdfRowValues(entry, columns)
                            row(columns.zip(values).map { (column, value) ->
                                val cellText = if (display != null && column == PdfColumn.AMOUNT) {
                                    formatAmount(entry.getString("currency"), amount)
                                } else if (display != null && column == PdfColumn.ORIGINAL_AMOUNT && value.isNotEmpty() && entry.optString("originalCurrency").isNotEmpty()) {
                                    formatAmount(entry.getString("originalCurrency"), BigDecimal(value))
                                } else if (column == PdfColumn.STATUS && value.isNotEmpty()) {
                                    runCatching { context.getString(CrStatus.valueOf(value).toStringRes()) }.getOrDefault(value)
                                } else value
                                val style = if (column == PdfColumn.AMOUNT) {
                                    if (amount.signum() < 0) PdfTextStyle.EXPENSE else PdfTextStyle.INCOME
                                } else if (entry.getBoolean("part")) PdfTextStyle.SMALL else PdfTextStyle.NORMAL
                                PdfCell.text(cellText, style, PdfAlign.CENTER, padding = padding, borders = borders)
                            })
                            if (withSummary) addPdfSummary(summaries, entry, columns, context.getString(R.string.unmapped))
                        } } }
                    }
                    if (withSummary) {
                        if (!pdfSummaryCurrenciesAreValid(summaries.keys.map { it.third }, columns)) {
                            throw IOException(context.getString(R.string.export_pdf_summary_currency_required))
                        }
                        writer.addParagraph(context.getString(R.string.dashboard_category_summary), PdfTextStyle.HEADER, spacingBefore = 12f)
                        val categoryColumns = listOf(PdfColumn.MAIN_CATEGORY, PdfColumn.SUBCATEGORY).filter { it in columns }
                        writer.table((List(categoryColumns.size) { 3f } + 2f).toFloatArray(),
                            header = categoryColumns.map { heading(context.getString(it.label)) } + heading(context.getString(R.string.amount))) {
                            summaries.forEach { (key, values) ->
                                val total = values.first.add(values.second)
                                val formatted = formatAmount(key.third, total)
                                val categoryCells = categoryColumns.map { column ->
                                    PdfCell.text(if (column == PdfColumn.MAIN_CATEGORY) key.first else key.second,
                                        align = PdfAlign.CENTER, padding = padding, borders = borders)
                                }
                                row(categoryCells + PdfCell.text(formatted + if (PdfColumn.CURRENCY in columns) " ${key.third}" else "", if (total.signum() < 0) PdfTextStyle.EXPENSE else PdfTextStyle.INCOME, PdfAlign.CENTER, padding = padding, borders = borders))
                            }
                        }
                    }
                    if (includeTotals) {
                        writer.addParagraph(context.getString(R.string.export_pdf_period_summary), PdfTextStyle.HEADER, spacingBefore = 12f)
                        writer.table(floatArrayOf(4f, 2f, 2f, 2f), header = listOf(
                            heading(context.getString(R.string.export_pdf_description)),
                            heading(context.getString(R.string.export_pdf_debit)),
                            heading(context.getString(R.string.export_pdf_credit)),
                            heading(context.getString(R.string.export_pdf_balance))
                        )) {
                            fun summaryRow(label: String, debit: String = "", credit: String = "", balance: String = "") {
                                row(
                                    PdfCell.text(label, PdfTextStyle.BOLD, PdfAlign.CENTER, padding = padding, borders = borders),
                                    PdfCell.text(debit, align = PdfAlign.CENTER, padding = padding, borders = borders),
                                    PdfCell.text(credit, align = PdfAlign.CENTER, padding = padding, borders = borders),
                                    PdfCell.text(balance, align = PdfAlign.CENTER, padding = padding, borders = borders)
                                )
                            }
                            if (periodTotals.isEmpty()) {
                                summaryRow(context.getString(R.string.export_pdf_period_total), debit = "0", credit = "0")
                                summaryRow(context.getString(R.string.export_pdf_period_balance), balance = "0")
                            }
                            periodTotals.forEach { (currency, total) ->
                                val suffix = if (showCurrency) " ($currency)" else ""
                                summaryRow(context.getString(R.string.export_pdf_period_total) + suffix,
                                    debit = formatAmount(currency, total.expenses.abs()),
                                    credit = formatAmount(currency, total.income))
                                summaryRow(context.getString(R.string.export_pdf_period_balance) + suffix,
                                    balance = formatAmount(currency, total.balance))
                            }
                        }
                    }
                    staged.outputStream().use(writer::writeTo)
                }
                val destination = output.value.getOrThrow()
                val stream = context.contentResolver.openOutputStream(destination.uri, "w")
                    ?: throw IOException("openOutputStream returned null")
                stream.use { outputStream -> staged.inputStream().use { it.copyTo(outputStream) } }
                destination
            } finally {
                staged.delete()
            }
        }
    }
}
