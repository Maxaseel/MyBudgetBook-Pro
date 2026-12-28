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
import java.time.format.ResolverStyle
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVPrinter
import org.apache.commons.csv.CSVRecord

/** The raw remittance statement is distinct from the already converted Arabic CSV format. */
internal object BankStatementCsv {
    data class Layout(val delimiter: Char, val columns: Map<String, Int>, val size: Int, val alternate: Boolean)

    private val required = listOf("المدين", "الدائن", "الرصيد", "حالته", "المستند", "الرقم", "التاريخ", "ملاحظات")
    private val alternateHeaders = required.zip(
        listOf("مدين", "دائن", "الرصيد", "حالته", "المستند", "رقمه", "التاريخ", "البيان")
    ).toMap()
    private const val NAME_WORD = """(?!باسم(?:\s|$))[\p{L}\p{M}]+"""
    private val namePattern = Regex(
        """(?<!\p{L})باسم\s+($NAME_WORD(?:\s+$NAME_WORD)*?)\s+(?:حوالة\s+)?من(?:\s|$)"""
    )
    private const val EXPRESS = """(?:ال)?[اأإآ]?كس(?:برس|بريس)"""
    private const val REFERENCE = """\s*[:：#-]?\s*([0-9٠-٩۰-۹]+)(?![\p{L}\p{N}])"""
    private val explicitReference = Regex(
        """(?<!\p{L})(?:الرقم\s+العام|رقم\s*$EXPRESS|داديه\s+[اأإآ]ون\s+لاين)$REFERENCE"""
    )
    private val supplementaryExpress = Regex(
        """(?:/\s*(?:(?:البرق|الهتار)\s+)?|المستلم\s*/\s*)$EXPRESS$REFERENCE"""
    )
    private val bareExpress = Regex("""(?<!\p{L})$EXPRESS$REFERENCE""")
    private val continuation = Regex("""المستلم\s*/\s*$EXPRESS$REFERENCE""")
    private val alternateDate = DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val outputDate = DateTimeFormatter.ofPattern("dd/MM/uuuu")
    private val bidiMarks = Regex("[\\u200e\\u200f\\u061c]")
    private val whitespace = Regex("[\\s\\p{Z}]+")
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
                val alternate = "المدين" !in names && "العملة" in names
                val keys = if (alternate) alternateHeaders else required.associateWith { it }
                val columns = keys.mapValues { (_, label) ->
                    val normalized = ArabicStatementCsv.header(label)
                    names.indices.singleOrNull { names[it] == normalized } ?: return@runCatching null
                }
                Layout(delimiter, columns, row.size(), alternate)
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
            val source = records.drop(1)
            var index = 0
            while (index < source.size) {
                val row = source[index++]
                require(row.size() == layout.size) { "Invalid number of columns in row ${row.recordNumber}" }
                fun field(key: String) = row[layout.columns.getValue(key)]
                val notes = field("ملاحظات")
                val next = source.getOrNull(index)
                val original = if (layout.alternate && next?.size() == 1 &&
                    continuation.matches(cleanNotes(next[0]))
                ) {
                    index++
                    "$notes\n${next[0]}"
                } else notes
                val clean = cleanNotes(original)
                val name = namePattern.findAll(clean).map { it.groupValues[1] }
                    .distinct().toList().singleOrNull().orEmpty()
                val express = preferredReference(clean)
                val date = runCatching {
                    val value = digits(field("التاريخ"))
                    val parsed = if (layout.alternate) {
                        LocalDate.parse(value.replace("//", "/"), alternateDate)
                    } else LocalDate.parse(value)
                    parsed.format(outputDate)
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

    private fun cleanNotes(value: String) = value.replace(bidiMarks, "").replace(whitespace, " ").trim()

    private fun preferredReference(notes: String): String {
        fun Regex.references() = findAll(notes).map { it.groupValues[1] }.distinctBy(::digits).toList()
        val explicit = explicitReference.references()
        if (explicit.isNotEmpty()) return explicit.singleOrNull().orEmpty()
        val supplementary = supplementaryExpress.references()
        if (supplementary.isNotEmpty()) return supplementary.singleOrNull().orEmpty()
        // Preserve the digits as written for the existing bare Express format.
        return bareExpress.findAll(notes).map { it.groupValues[1] }.distinct().toList().singleOrNull().orEmpty()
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
