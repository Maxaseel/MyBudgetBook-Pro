package com.maxaseel.mybudgetpro.io

import java.io.ByteArrayOutputStream
import java.io.PushbackInputStream
import java.math.BigDecimal
import java.text.Normalizer
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.apache.commons.csv.CSVFormat

/** Detect only the known Arabic statement layout, leaving other CSV formats unchanged. */
internal object ArabicStatementCsv {
    const val MAX_HEADER_BYTES = 65536

    fun detectAndRewind(input: PushbackInputStream): Boolean {
        val prefix = ByteArrayOutputStream()
        while (prefix.size() < MAX_HEADER_BYTES) {
            val next = input.read()
            if (next != -1) prefix.write(next)
            if (next == -1 || next == '\n'.code) break
        }
        val bytes = prefix.toByteArray()
        input.unread(bytes)
        return matches(bytes.toString(Charsets.UTF_8).trimEnd('\r', '\n'))
    }

    internal fun header(value: String) = Normalizer.normalize(
        value.replace(Regex("[\\p{Cf}ـ]"), "").trim().lowercase(java.util.Locale.ROOT),
        Normalizer.Form.NFD
    ).replace(Regex("\\p{M}"), "")

    private val notesHeaders = setOf(
        "comment", "comments", "memo", "note", "notes", "تعليق", "التعليق",
        "ملاحظة", "الملاحظة", "ملاحظات", "الملاحظات"
    ).map(::header).toSet()

    fun isNotesHeader(value: String): Boolean = header(value) in notesHeaders

    private val statementHeader = listOf(
        "التاريخ",
        "الاسم",
        "رقم الحوالة",
        "الفئة الرئيسية",
        "فئة فرعية",
        "الحساب",
        "المبلغ",
        "ملاحظات"
    )

    fun matches(firstLine: String): Boolean = try {
        val columns = CSVFormat.DEFAULT.withDelimiter(
            ';'
        ).parse(firstLine.removePrefix("\uFEFF").reader()).records.single()
        columns.size() == statementHeader.size &&
            isNotesHeader(columns.last()) &&
            columns.toList().dropLast(1).map(::header) == statementHeader.dropLast(1).map(::header)
    } catch (_: Exception) {
        false
    }

    private fun normalize(value: String): String = buildString {
        value.trim().forEach { ch ->
            when {
                ch == '\u200e' || ch == '\u200f' || ch == '\u061c' -> Unit
                ch in '٠'..'٩' -> append('0' + (ch - '٠'))
                ch in '۰'..'۹' -> append('0' + (ch - '۰'))
                ch == '−' -> append('-')
                ch == '٬' -> append('.')
                ch == '٫' -> append(',')
                else -> append(ch)
            }
        }
    }

    fun amount(value: String): BigDecimal {
        val normalized = normalize(value).replace(" ", "")
        require(normalized.matches(Regex("""[+-]?(?:\d{1,3}(?:\.\d{3})+|\d+)(?:,\d+)?"""))) {
            "Invalid statement amount"
        }
        return BigDecimal(normalized.replace(".", "").replace(',', '.'))
    }

    fun date(value: String): Date {
        val parts = normalize(value).split('/')
        val datePartCount = 3
        require(parts.size == datePartCount) { "Invalid statement date" }
        val (day, month, year) = parts.map(String::toInt)
        val date = LocalDate.of(year, month, day)
        return Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant())
    }
}
