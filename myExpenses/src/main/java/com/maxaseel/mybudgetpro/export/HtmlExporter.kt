package com.maxaseel.mybudgetpro.export

import android.content.Context
import android.view.View
import java.math.RoundingMode
import java.util.Locale
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.util.amountDisplay
import com.maxaseel.mybudgetpro.util.formatter
import java.text.DecimalFormat
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.model.TransactionDTO
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.filter.Criterion

/**
 * Exports transactions as a standalone HTML page that can be viewed in any
 * browser and printed on a PC (HTML export).
 */
class HtmlExporter(
    account: Account,
    currencyContext: CurrencyContext,
    filter: Criterion?,
    notYetExportedP: Boolean,
    dateFormat: String,
    decimalSeparator: Char,
    encoding: String
) : AbstractExporter(
    account,
    currencyContext,
    filter,
    notYetExportedP,
    dateFormat,
    decimalSeparator,
    encoding
) {
    override val format = ExportFormat.HTML

    override val categoryPathSeparator = " > "

    private var displayFormat: DecimalFormat? = null

    override fun header(context: Context): String {
        displayFormat = context.amountDisplay()?.formatter(currencyUnit, context)
        val title = escapeHtml(context.getString(R.string.menu_export) + " - " + account.label)
        return buildString {
            append("<!DOCTYPE html>\n<html lang=\"")
            append(escapeHtml(Locale.getDefault().language))
            append("\" dir=\"")
            append(if (isRtl(context)) "rtl" else "ltr")
            append("\">\n<head>\n<meta charset=\"utf-8\">\n")
            append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            append("<title>").append(title).append("</title>\n")
            append("<style>")
            append("body{font-family:sans-serif;margin:1.5em;}")
            append("h1{font-size:1.4em;}")
            append("table{border-collapse:collapse;width:100%;font-size:0.9em;}")
            append("th,td{border:1px solid #bbb;padding:.35em .5em;text-align:start;}")
            append("th{background:#eee;}")
            append("tr.split td{color:#666;font-size:.92em;}")
            append("td.num{text-align:end;white-space:nowrap;}")
            append(".in{color:#1b7f3b;}.ex{color:#b3261e;}")
            append("@media print{body{margin:0;}}")
            append("</style>\n</head>\n<body>\n")
            append("<h1>").append(title).append("</h1>\n")
            append("<table>\n<thead><tr>")
            for (c in columns(context)) append("<th>").append(escapeHtml(c)).append("</th>")
            append("</tr></thead>\n<tbody>\n")
        }
    }

    override fun footer(): String = "</tbody>\n</table>\n</body>\n</html>\n"

    private fun columns(context: Context): List<String> = listOf(
        context.getString(R.string.date),
        context.getString(R.string.payer_or_payee),
        context.getString(R.string.pdf_main_category),
        context.getString(R.string.subcategory),
        context.getString(R.string.account),
        context.getString(R.string.amount),
        context.getString(R.string.comment),
        context.getString(R.string.notes_2),
        context.getString(R.string.notes_3)
    )

    override fun TransactionDTO.marshall(categoryPaths: Map<Long, List<String>>): String =
        buildRow(categoryPaths, this, isSplitPart = false)

    private fun buildRow(
        categoryPaths: Map<Long, List<String>>,
        dto: TransactionDTO,
        isSplitPart: Boolean
    ): String {
        val sb = StringBuilder()
        sb.append("<tr").append(if (isSplitPart) " class=\"split\"" else "").append(">")
        sb.append("<td>").append(escapeHtml(dateFormatter.format(dto.date))).append("</td>")
        sb.append("<td>").append(escapeHtml(dto.payee ?: "")).append("</td>")
        val category = dto.catId?.let { categoryPaths[it] }.orEmpty()
        sb.append("<td>").append(escapeHtml(dto.transferAccount?.let { "[$it]" } ?: category.firstOrNull().orEmpty())).append("</td>")
        sb.append("<td>").append(escapeHtml(if (dto.transferAccount == null) category.drop(1).joinToString(" > ") else "")).append("</td>")
        sb.append("<td>").append(escapeHtml(account.label)).append("</td>")
        val amount = dto.amount.setScale(currencyUnit.fractionDigits, RoundingMode.HALF_UP)
        val cls = if (amount.signum() >= 0) "num in" else "num ex"
        sb.append("<td class=\"").append(cls).append("\">")
            .append(escapeHtml(displayFormat?.format(dto.amount) ?: nfFormat.format(amount)))
            .append("</td>")
        sb.append("<td>").append(escapeHtml(dto.comment ?: "")).append("</td>")
        sb.append("<td>").append(escapeHtml(dto.comment2 ?: "")).append("</td>")
        sb.append("<td>").append(escapeHtml(dto.comment3 ?: "")).append("</td>")
        sb.append("</tr>\n")
        dto.splits?.forEach { part ->
            sb.append(buildRow(categoryPaths, part, isSplitPart = true))
        }
        return sb.toString()
    }

    private fun escapeHtml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun isRtl(context: Context): Boolean =
        context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
}
