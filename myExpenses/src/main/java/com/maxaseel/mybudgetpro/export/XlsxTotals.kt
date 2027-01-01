package com.maxaseel.mybudgetpro.export

import android.util.Base64
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.TransactionDTO
import java.io.File
import java.io.RandomAccessFile
import java.math.BigDecimal
import org.json.JSONObject

private const val TOTAL_PREFIX = "<!--XLSX_TOTALS:"
private const val TOTAL_SUFFIX = "-->"
private const val LENGTH_DIGITS = 10
private const val TAIL_LENGTH = LENGTH_DIGITS + 3

/** Totals are attached to staged rows so merged accounts retain separate currencies. */
internal class XlsxTotals {
    private val amounts = linkedMapOf<String, BigDecimal>()

    fun clear() = amounts.clear()

    fun add(transaction: TransactionDTO) {
        val existing = amounts[transaction.currency] ?: BigDecimal.ZERO
        amounts[transaction.currency] = if (transaction.status == CrStatus.VOID) {
            existing
        } else {
            existing.add(transaction.amount)
        }
    }

    fun metadata(): String {
        val json = JSONObject()
        amounts.forEach { (currency, amount) -> json.put(currency, amount.toPlainString()) }
        val bytes = json.toString().toByteArray(Charsets.UTF_8)
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val size = encoded.length.toString().padStart(LENGTH_DIGITS, '0')
        return TOTAL_PREFIX + encoded + size + TOTAL_SUFFIX
    }

    companion object {
        fun read(rows: List<File>): Map<String, BigDecimal> {
            val totals = linkedMapOf<String, BigDecimal>()
            rows.forEach { file ->
                val parsed = readMetadata(file).second
                parsed.keys().forEach { currency ->
                    val amount = BigDecimal(parsed.getString(currency))
                    totals[currency] = (totals[currency] ?: BigDecimal.ZERO).add(amount)
                }
            }
            return totals
        }

        fun contentLength(file: File): Long = readMetadata(file).first

        private fun readMetadata(file: File): Pair<Long, JSONObject> =
            RandomAccessFile(file, "r").use { input ->
                require(input.length() >= TAIL_LENGTH + TOTAL_PREFIX.length) {
                    "Missing Excel total metadata"
                }
                input.seek(input.length() - TAIL_LENGTH)
                val tail = ByteArray(TAIL_LENGTH)
                input.readFully(tail)
                val trailer = String(tail, Charsets.US_ASCII)
                require(trailer.endsWith(TOTAL_SUFFIX)) { "Invalid Excel total metadata" }
                val length = trailer.take(LENGTH_DIGITS).toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid Excel total metadata length")
                val position = input.length() - TAIL_LENGTH - length - TOTAL_PREFIX.length
                require(position >= 0) { "Invalid Excel total metadata length" }
                input.seek(position)
                val prefix = ByteArray(TOTAL_PREFIX.length)
                input.readFully(prefix)
                require(String(prefix, Charsets.US_ASCII) == TOTAL_PREFIX) {
                    "Missing Excel total metadata"
                }
                val data = ByteArray(length)
                input.readFully(data)
                position to JSONObject(String(Base64.decode(data, Base64.NO_WRAP), Charsets.UTF_8))
            }
    }
}

internal fun xlsxTotalRow(
    columns: List<XlsxColumn>,
    label: String,
    totals: Map<String, BigDecimal>,
    styledAmount: Boolean,
    formatTotal: (String, BigDecimal) -> String = { _, total -> total.toPlainString() },
    textCell: (String) -> String
): String {
    val labelIndex = columns.indexOfFirst { it != XlsxColumn.AMOUNT }
    val value = if (totals.size > 1) {
        val values = totals.entries.joinToString(" | ") { (currency, total) ->
            "$currency: ${formatTotal(currency, total)}"
        }
        textCell(values)
    } else {
        val total = totals.values.singleOrNull() ?: BigDecimal.ZERO
        val style = if (styledAmount) " s=\"1\"" else ""
        "<c t=\"n\"$style><v>${total.toPlainString()}</v></c>"
    }
    return columns.mapIndexed { index, column ->
        when {
            column == XlsxColumn.AMOUNT -> value
            index == labelIndex -> textCell(label)
            else -> textCell("")
        }
    }.joinToString(prefix = "<row>", postfix = "</row>", separator = "")
}
