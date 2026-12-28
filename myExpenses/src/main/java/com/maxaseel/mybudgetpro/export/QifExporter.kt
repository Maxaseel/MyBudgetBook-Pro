package com.maxaseel.mybudgetpro.export

import android.content.Context
import java.util.Base64
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.model.TransactionDTO
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.filter.Criterion

class QifExporter(
    account: Account,
    currencyContext: CurrencyContext,
    filter: Criterion?,
    notYetExportedP: Boolean,
    dateFormat: String,
    decimalSeparator: Char,
    encoding: String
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
    override val format = ExportFormat.QIF
    override fun header(context: Context): String {
        val type = requireNotNull(account.type)
        return StringBuilder().append("!Account\nN")
            .append(account.label)
            .append("\nT")
            .append(type.qifName)
            .append("\n^\n!Type:")
            .append(type.qifName)
            .append("\n").toString()
    }

    override fun TransactionDTO.marshall(categoryPaths: Map<Long, List<String>>) =
        StringBuilder().apply {
            append("D")
                .append(dateFormatter.format(date))
                .append("\nT")
                .append(nfFormat.format(amount))
            comment?.takeIf { it.isNotEmpty() }?.let {
                append("\nM").append(it.escapeNewLine())
            }
            comment2?.let { append("\nXMBP2:").append(Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8))) }
            comment3?.let { append("\nXMBP3:").append(Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8))) }
            fullLabel(categoryPaths)?.takeIf { it.isNotEmpty() }?.let {
                append("\nL").append(it)
            }
            payee?.takeIf { it.isNotEmpty() }?.let {
                append("\nP").append(it)
            }
            status?.symbol?.let {
                append("\nC").append(it)
            }
            referenceNumber?.takeIf { it.isNotEmpty() }?.let {
                append("\nN").append(it)
            }

            splits?.forEach { split ->
                append("\n").append("S").append(split.fullLabel(categoryPaths))
                split.comment?.takeIf { it.isNotEmpty() }?.let {
                    append("\nE").append(it)
                }
                split.comment2?.let { append("\nXMBP2:").append(Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8))) }
                split.comment3?.let { append("\nXMBP3:").append(Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8))) }
                append("\n$").append(nfFormat.format(split.amount))
            }
        }.toString()

    override fun recordDelimiter(isLastLine: Boolean): String = "\n^\n"
}
