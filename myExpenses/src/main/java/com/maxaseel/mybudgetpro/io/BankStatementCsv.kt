package com.maxaseel.mybudgetpro.io

import java.io.ByteArrayOutputStream
import java.io.PushbackInputStream
import java.io.StringWriter
import java.math.BigDecimal
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVPrinter
import org.apache.commons.csv.CSVRecord

/** The raw remittance statement is distinct from the already converted Arabic CSV format. */
// Keep the statement format, preview validation and saved-state fingerprint together.
@Suppress("TooManyFunctions")
internal object BankStatementCsv {
    data class Layout(
        val delimiter: Char,
        val columns: Map<String, Int>,
        val size: Int,
        val alternate: Boolean
    )

    private val required =
        listOf("المدين", "الدائن", "الرصيد", "حالته", "المستند", "الرقم", "التاريخ", "ملاحظات")
    private val alternateHeaders = required.zip(
        listOf("مدين", "دائن", "الرصيد", "حالته", "المستند", "رقمه", "التاريخ", "البيان")
    ).toMap()
    private const val NAME_WORD = """(?!باسم(?:\s|$))[\p{L}\p{M}]+"""
    private val namePattern = Regex(
        """(?<!\p{L})باسم\s+($NAME_WORD(?:\s+$NAME_WORD)*?)\s+(?:حوالة\s+)?من(?:\s|$)"""
    )
    private const val ACCOUNT_PREFIX = """(?<!\p{L})[اإ]لى\s+حساب\s+"""
    private const val ACCOUNT_NAME = """$NAME_WORD(?:\s+$NAME_WORD)*"""
    private const val ACCOUNT_SUFFIX = """(?:\s+[0-9٠-٩۰-۹]+)?"""
    private val accountNamePattern = Regex(
        """$ACCOUNT_PREFIX($ACCOUNT_NAME$ACCOUNT_SUFFIX)\s*/\s*حسب\s+الرسال[ةه](?:\s|$)"""
    )
    private val accountNameWithMessageSuffix = Regex(
        """$ACCOUNT_PREFIX($ACCOUNT_NAME)$ACCOUNT_SUFFIX\s*/\s*بحسب\s+الرسال[ةه](?:\s|$)"""
    )
    private val jeebDepositNamePattern = Regex(
        """(?<!\p{L})[اإ]لى\s+حساب\s+محفظة\s+جيب\s+مقابل\s+[اإ]يداع\s+نقدي""" +
            """(?=\s|\().*?(?<!\p{L})باسم\s*[:：]\s*""" +
            """($NAME_WORD(?:(?:\s+|\s*[-–—]\s*)$NAME_WORD)*)\s+المبلغ\s*[:：]"""
    )
    private val namesWithoutReference =
        listOf(accountNamePattern, accountNameWithMessageSuffix, jeebDepositNamePattern)
    private const val RECHARGE_DESCRIPTION =
        """شحن\s+الرصيد\s+مقابل\s+تسديد\s+خدمة\s*[:：]\s*[^:：]+?"""
    private val rechargeName = Regex(
        """(?<!\p{L})($RECHARGE_DESCRIPTION)\s+للرقم(?![\p{L}\p{M}])"""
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
    private val remittanceNumber = Regex("""(?<!\p{L})رقم\s+الحوالة$REFERENCE""")
    private val rechargeReference = Regex(
        """(?<!\p{L})$RECHARGE_DESCRIPTION\s+للرقم$REFERENCE"""
    )
    // cleanNotes normalizes spaces; leave "شحن الرصيد مقابل" to the recharge patterns.
    private const val SERVICE_PAYMENT_PREFIX = """$ACCOUNT_PREFIX[^:/：]+?(?<!شحن الرصيد)\s+مقابل\s+"""
    private const val SERVICE_PAYMENT = """تسديد\s+خدمة\s*[:：]\s*[^:/：]+?\s+للرقم"""
    private val servicePaymentName = Regex("""$SERVICE_PAYMENT_PREFIX($SERVICE_PAYMENT$REFERENCE)""")
    private val servicePaymentReference = Regex("""$SERVICE_PAYMENT_PREFIX$SERVICE_PAYMENT$REFERENCE""")
    private val namePatterns = listOf(namePattern, rechargeName, servicePaymentName) + namesWithoutReference
    private val referencePatterns = listOf(
        explicitReference,
        supplementaryExpress,
        bareExpress,
        remittanceNumber,
        rechargeReference,
        servicePaymentReference
    )
    private val referenceDigits = Regex("[0-9٠-٩۰-۹]+")
    private const val REFERENCE_COLUMN = 2
    private val continuation = Regex("""المستلم\s*/\s*$EXPRESS$REFERENCE""")
    private val alternateDate = DateTimeFormatter.ofPattern(
        "d/M/uuuu"
    ).withResolverStyle(ResolverStyle.STRICT)
    private val outputDate = DateTimeFormatter.ofPattern("dd/MM/uuuu")
    private val bidiMarks = Regex("""[‎‏؜]""")
    private val whitespace = Regex("""[\s\p{Z}]+""")
    private val headers = listOf(
        "التاريخ", "الاسم", "رقم الحوالة", "الفئة الرئيسية", "فئة فرعية", "الحساب",
        "المبلغ", "ملاحظات", "ملاحظات 2", "نص الكشف الأصلي"
    )
    const val ACCOUNT_COLUMN = 5
    const val ORIGINAL_NOTES_COLUMN = 9

    fun isEditableColumn(column: Int) =
        column in 0 until ORIGINAL_NOTES_COLUMN && column != ACCOUNT_COLUMN

    fun detectAndRewind(input: PushbackInputStream, encoding: String): Layout? {
        val prefix = ByteArrayOutputStream()
        while (prefix.size() < ArabicStatementCsv.MAX_HEADER_BYTES) {
            val next = input.read()
            if (next != -1) prefix.write(next)
            if (next == -1 || next == '\n'.code) break
        }
        val bytes = prefix.toByteArray()
        input.unread(bytes)
        val line = bytes.toString(
            Charset.forName(encoding)
        ).trimEnd('\r', '\n').removePrefix("\uFEFF")
        return listOf('\t', ';', ',').firstNotNullOfOrNull { delimiter ->
            runCatching {
                val row = CSVFormat.DEFAULT.withDelimiter(
                    delimiter
                ).parse(line.reader()).records.single()
                val names = row.map(ArabicStatementCsv::header)
                val alternate = "المدين" !in names && "العملة" in names
                val keys = if (alternate) alternateHeaders else required.associateWith { it }
                val columns = keys.mapValues { (_, label) ->
                    val normalized = ArabicStatementCsv.header(label)
                    names.indices.singleOrNull { names[it] == normalized }
                        ?: return@runCatching null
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

    private val rawAmount = Regex("""(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\.[0-9]+)?""")
    private val signedRawAmount = Regex("[+-]?${rawAmount.pattern}")
    private val ambiguousAmount = Regex("""[0-9]+\.[0-9]{3}""")

    private fun amount(value: String, allowSign: Boolean = false): BigDecimal? {
        val clean = digits(value).replace(" ", "")
        val format = if (allowSign) signedRawAmount else rawAmount
        val magnitude = clean.trimStart('+', '-')
        val ambiguous = ',' !in magnitude && magnitude.matches(ambiguousAmount)
        return when {
            clean.isEmpty() -> BigDecimal.ZERO
            !clean.matches(format) || ambiguous -> null
            else -> clean.replace(",", "").toBigDecimalOrNull()
        }
    }

    fun transform(
        records: List<CSVRecord>,
        layout: Layout,
        category: String,
        account: String,
        keepOriginal: Boolean
    ): List<CSVRecord> {
        val output = StringWriter()
        CSVPrinter(output, CSVFormat.DEFAULT.withDelimiter(';')).use { printer ->
            printer.printRecord(headers)
            val source = records.drop(1)
            var index = 0
            while (index < source.size) {
                val row = source[index++]
                require(row.size() == layout.size) {
                    "Invalid number of columns in row ${row.recordNumber}"
                }
                fun field(key: String) = row[layout.columns.getValue(key)]
                val notes = field("ملاحظات")
                val next = source.getOrNull(index)
                val original = if (layout.alternate && next?.size() == 1 &&
                    continuation.matches(cleanNotes(next[0]))
                ) {
                    index++
                    "$notes\n${next[0]}"
                } else {
                    notes
                }
                printer.printRecord(
                    convertRow(row, layout, original, category, account, keepOriginal)
                )
            }
        }
        return CSVFormat.DEFAULT.withDelimiter(';').parse(output.toString().reader()).records
    }

    private fun convertRow(
        row: CSVRecord,
        layout: Layout,
        original: String,
        category: String,
        account: String,
        keepOriginal: Boolean
    ): List<String> {
        fun field(key: String) = row[layout.columns.getValue(key)]
        val clean = cleanNotes(original)
        val name = namePatterns.asSequence().flatMap { it.findAll(clean) }
            .map { it.groupValues[1] }
            .distinct().toList().singleOrNull().orEmpty()
        val date = runCatching {
            val value = digits(field("التاريخ"))
            val parsed = if (layout.alternate) {
                LocalDate.parse(value.replace("//", "/"), alternateDate)
            } else {
                LocalDate.parse(value)
            }
            parsed.format(outputDate)
        }.getOrDefault(field("التاريخ"))
        return listOf(
            date, name, preferredReference(clean), category.trim(), "", account,
            signedAmount(field("المدين"), field("الدائن")), field("الرقم").trim(),
            if (keepOriginal) original else "", original
        )
    }

    private fun signedAmount(debitText: String, creditText: String): String {
        val debit = amount(debitText)
        val credit = amount(creditText, allowSign = true)
        return if (debit != null && credit != null &&
            (debit.signum() == 0) != (credit.signum() == 0)
        ) {
            credit.abs().subtract(debit).stripTrailingZeros().toPlainString().replace('.', ',')
        } else {
            "$debitText / $creditText"
        }
    }

    private fun cleanNotes(value: String) = value.replace(
        bidiMarks,
        ""
    ).replace(whitespace, " ").trim()

    private fun preferredReference(notes: String): String {
        fun Regex.references() = findAll(notes).map {
            it.groupValues[1]
        }.distinctBy(::digits).toList()
        return referencePatterns.asSequence()
            .map { it.references() }
            .firstOrNull { it.isNotEmpty() }?.singleOrNull().orEmpty()
    }

    fun fingerprint(records: List<CSVRecord>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        records.forEach { row ->
            digest.update(ByteBuffer.allocate(Int.SIZE_BYTES).putInt(row.size()).array())
            row.forEach { value ->
                val bytes = value.toByteArray(Charsets.UTF_8)
                digest.update(ByteBuffer.allocate(Int.SIZE_BYTES).putInt(bytes.size).array())
                digest.update(bytes)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toUByte().toInt()) }
    }

    /** Returns the columns that need review before import. */
    fun invalidColumns(row: CSVRecord): Set<Int> {
        if (row.size() != headers.size) return setOf(0)
        val invalid = requiredPreviewFields.filterNot { (index, validator) ->
            validator(row[index])
        }.keys
        return if (hasValidReference(row)) invalid else invalid + REFERENCE_COLUMN
    }

    private fun hasValidReference(row: CSVRecord): Boolean {
        val reference = row[REFERENCE_COLUMN]
        if (reference.isNotBlank()) return referenceDigits.matches(reference)
        val original = cleanNotes(row[ORIGINAL_NOTES_COLUMN])
        val hasReference = referencePatterns.any { it.containsMatchIn(original) }
        return !hasReference && namesWithoutReference.any { it.containsMatchIn(original) }
    }

    private val requiredPreviewFields: Map<Int, (String) -> Boolean> = mapOf(
        0 to { value: String -> runCatching { ArabicStatementCsv.date(value) }.isSuccess },
        1 to String::isNotBlank,
        3 to String::isNotBlank,
        ACCOUNT_COLUMN to String::isNotBlank,
        6 to { value: String -> runCatching { ArabicStatementCsv.amount(value) }.isSuccess },
        7 to String::isNotBlank
    )

    fun invalidColumn(row: CSVRecord): Int? = invalidColumns(row).firstOrNull()

    fun replaceCell(row: CSVRecord, column: Int, value: String): CSVRecord {
        val cells = row.toList().toMutableList().apply { this[column] = value }
        val output = StringWriter()
        CSVPrinter(output, CSVFormat.DEFAULT.withDelimiter(';')).use { it.printRecord(cells) }
        return CSVFormat.DEFAULT.withDelimiter(
            ';'
        ).parse(output.toString().reader()).records.single()
    }
}
