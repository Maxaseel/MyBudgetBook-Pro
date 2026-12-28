package com.maxaseel.mybudgetpro.io

import java.io.ByteArrayOutputStream
import java.io.PushbackInputStream
import java.io.StringWriter
import java.math.BigDecimal
import java.nio.charset.Charset
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVPrinter
import org.apache.commons.csv.CSVRecord

/** The raw remittance statement is distinct from the already converted Arabic CSV format. */
internal object BankStatementCsv {
    data class Layout(val delimiter: Char, val columns: Map<String, Int>, val size: Int)

    private val required = listOf("المدين", "الدائن", "الرصيد", "حالته", "المستند", "الرقم", "التاريخ", "ملاحظات")
    private val namePattern = Regex("باسم\\s+(.+?)\\s+حوالة\\s+من(?:\\s|$)", setOf(RegexOption.DOT_MATCHES_ALL))
    private val expressPattern = Regex(
        "(?<!\\p{L})(?:رقم\\s*)?(?:ال)?[اأإآ]?كس(?:برس|بريس)\\s*[:：#-]?\\s*([0-9٠-٩۰-۹]+)"
    )
    private val headers = listOf("التاريخ", "الاسم", "رقم الحوالة", "الفئة الرئيسية", "فئة فرعية", "الحساب", "المبلغ", "ملاحظات", "ملاحظات 2", "نص الكشف الأصلي")

    fun detectAndRewind(input: PushbackInputStream, encoding: String): Layout? {
        val prefix = ByteArrayOutputStream()
        while (prefix.size() < ArabicStatementCsv.MAX_HEADER_BYTES) {
            val next = input.read()
            if (next == -1) break
            prefix.write(next)
            if (next == '\n'.code) break
        }
        val bytes = prefix.toByteArray()
        input.unread(bytes)
        val line = bytes.toString(Charset.forName(encoding)).trimEnd('\r', '\n').removePrefix("\uFEFF")
        return listOf('\t', ';', ',').firstNotNullOfOrNull { delimiter ->
            runCatching {
                val row = CSVFormat.DEFAULT.withDelimiter(delimiter).parse(line.reader()).records.single()
                val names = row.map(ArabicStatementCsv::header)
                val keys = required.map(ArabicStatementCsv::header)
                if (keys.any { key -> names.count { it == key } != 1 }) null
                else Layout(delimiter, required.associateWith { names.indexOf(ArabicStatementCsv.header(it)) }, row.size())
            }.getOrNull()
        }
    }

    private fun digits(value: String) = buildString {
        value.trim().forEach { ch ->
            when (ch) {
                in '٠'..'٩' -> append('0' + (ch - '٠'))
                in '۰'..'۹' -> append('0' + (ch - '۰'))
                '\u200e', '\u200f', '\u061c' -> Unit
                else -> append(ch)
            }
        }
    }

    private fun amount(value: String): BigDecimal? {
        val clean = digits(value).replace(" ", "")
        if (clean.isEmpty()) return BigDecimal.ZERO
        if (!clean.matches(Regex("(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?"))) return null
        if (',' !in clean && clean.matches(Regex("[0-9]+\\.[0-9]{3}"))) return null
        return clean.replace(",", "").toBigDecimalOrNull()
    }

    fun transform(records: List<CSVRecord>, layout: Layout, category: String, account: String, keepOriginal: Boolean): List<CSVRecord> {
        val output = StringWriter()
        CSVPrinter(output, CSVFormat.DEFAULT.withDelimiter(';')).use { printer ->
            printer.printRecord(headers)
            records.drop(1).forEachIndexed { index, row ->
                require(row.size() == layout.size) { "Invalid number of columns in row ${index + 2}" }
                fun field(key: String) = row[layout.columns.getValue(key)]
                val original = field("ملاحظات")
                val clean = original.replace(Regex("[\\u200e\\u200f\\u061c]"), "")
                val name = namePattern.findAll(clean).map { it.groupValues[1].trim() }
                    .filter { it.isNotEmpty() }.distinct().toList().singleOrNull().orEmpty()
                val express = expressPattern.findAll(clean).map { it.groupValues[1] }.distinct().toList().singleOrNull().orEmpty()
                val date = runCatching {
                    LocalDate.parse(digits(field("التاريخ"))).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
                }.getOrDefault(field("التاريخ"))
                val debit = amount(field("المدين"))
                val credit = amount(field("الدائن"))
                val signed = if (debit == null || credit == null ||
                    (debit.signum() > 0 && credit.signum() > 0) ||
                    (debit.signum() == 0 && credit.signum() == 0)
                ) "${field("المدين")} / ${field("الدائن")}" else credit.subtract(debit).stripTrailingZeros().toPlainString().replace('.', ',')
                printer.printRecord(date, name, express, category.trim(), "", account, signed, field("الرقم").trim(),
                    if (keepOriginal) original else "", original)
            }
        }
        return CSVFormat.DEFAULT.withDelimiter(';').parse(output.toString().reader()).records
    }

    fun fingerprint(records: List<CSVRecord>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        records.forEach { row ->
            digest.update(ByteBuffer.allocate(4).putInt(row.size()).array())
            row.forEach { value ->
                val bytes = value.toByteArray(Charsets.UTF_8)
                digest.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
                digest.update(bytes)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    /** Returns the first invalid column in a transformed row, or null when safe to import. */
    fun invalidColumns(row: CSVRecord): Set<Int> = buildSet {
        if (row.size() != headers.size) {
            add(0)
        } else {
            if (runCatching { ArabicStatementCsv.date(row[0]) }.isFailure) add(0)
            if (row[1].isBlank()) add(1)
            if (!row[2].matches(Regex("[0-9٠-٩۰-۹]+"))) add(2)
            if (row[3].isBlank()) add(3)
            if (row[5].isBlank()) add(5)
            if (runCatching { ArabicStatementCsv.amount(row[6]) }.isFailure) add(6)
            if (row[7].isBlank()) add(7)
        }
    }

    fun invalidColumn(row: CSVRecord): Int? = invalidColumns(row).firstOrNull()

    fun replaceCell(row: CSVRecord, column: Int, value: String): CSVRecord {
        val cells = row.toList().toMutableList().apply { this[column] = value }
        val output = StringWriter()
        CSVPrinter(output, CSVFormat.DEFAULT.withDelimiter(';')).use { it.printRecord(cells) }
        return CSVFormat.DEFAULT.withDelimiter(';').parse(output.toString().reader()).records.single()
    }
}
