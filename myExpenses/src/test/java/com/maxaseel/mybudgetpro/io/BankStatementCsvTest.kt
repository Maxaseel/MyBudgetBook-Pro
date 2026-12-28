package com.maxaseel.mybudgetpro.io

import com.google.common.truth.Truth.assertThat
import java.io.PushbackInputStream
import org.apache.commons.csv.CSVFormat
import org.junit.Assert.assertThrows
import org.junit.Test

class BankStatementCsvTest {
    private val header = "المدين\tالدائن\tالرصيد\tحالته\tالمستند\tالرقم\tالتاريخ\tملاحظات"
    private val first = "الحوشبي الادارة باسم يوسف سلمان صالح فرحان داوود حوالة من اصيل رقم الحوالة 465025502848 وخدمة تحويل 500/رقم الاكسبرس 202664834175"
    private val second = "النجم الادارة باسم علي مصلح علي معصار حوالة من اصيل رقم الحوالة 749877662009 وخدمة تحويل 300/الإكسبرس 43143240"

    private fun convert(text: String, notes: Boolean = true): List<org.apache.commons.csv.CSVRecord> {
        val stream = PushbackInputStream(text.byteInputStream(), ArabicStatementCsv.MAX_HEADER_BYTES)
        val layout = BankStatementCsv.detectAndRewind(stream, "UTF-8")!!
        val source = CSVFormat.DEFAULT.withDelimiter(layout.delimiter).parse(stream.reader()).records
        return BankStatementCsv.transform(source, layout, "النقل", "نقل شهر 12/2026 الدفعة الأولى", notes)
    }

    @Test
    fun convertsExamplesWithoutConfusingExpressWithRemittanceNumber() {
        val rows = convert("$header\n165,000\t0\t0\t \tقبض حوالة\t2522575\t2026-12-23\t$first\n" +
            "5,300\t0\t0\t \tقبض حوالة\t2522579\t2026-12-23\t$second")
        assertThat(rows).hasSize(3)
        assertThat(rows[1].toList()).containsExactly("23/12/2026", "يوسف سلمان صالح فرحان داوود",
            "202664834175", "النقل", "", "نقل شهر 12/2026 الدفعة الأولى", "-165000", "2522575", first, first).inOrder()
        assertThat(rows[2].toList()).containsExactly("23/12/2026", "علي مصلح علي معصار",
            "43143240", "النقل", "", "نقل شهر 12/2026 الدفعة الأولى", "-5300", "2522579", second, second).inOrder()
        assertThat(BankStatementCsv.invalidColumns(rows[1])).isEmpty()
    }

    @Test
    fun handlesQuotedCommaCsvCreditUnicodeDigitsAndLeadingZeros() {
        val csv = "\uFEFFالمدين,الدائن,الرصيد,حالته,المستند,الرقم,التاريخ,ملاحظات\n" +
            "0,\"1,234.50\",0,,قبض,0007,٢٠٢٦-١٢-٢٣,\"باسم سارة محمد حوالة من أمل /الإكسبريس ٠٠١٢٣\""
        val row = convert(csv, false)[1]
        assertThat(row[1]).isEqualTo("سارة محمد")
        assertThat(row[2]).isEqualTo("٠٠١٢٣")
        assertThat(row[6]).isEqualTo("1234,5")
        assertThat(row[7]).isEqualTo("0007")
        assertThat(row[8]).isEmpty()
        assertThat(row[9]).contains("الإكسبريس")
        assertThat(BankStatementCsv.invalidColumns(row)).isEmpty()
    }

    @Test
    fun ambiguousRowsRequireReviewAndCanBeCorrected() {
        val row = convert("$header\n1,5\t30\t0\t \tقبض\t12\t2026-02-31\tباسم شخص حوالة من غيره /الإكسبرس 12 /الاكسبرس 34")[1]
        assertThat(BankStatementCsv.invalidColumns(row)).containsAtLeast(0, 2, 6)
        var edited = BankStatementCsv.replaceCell(row, 0, "23/12/2026")
        edited = BankStatementCsv.replaceCell(edited, 2, "0012")
        edited = BankStatementCsv.replaceCell(edited, 6, "-1500")
        assertThat(BankStatementCsv.invalidColumns(edited)).isEmpty()
        assertThat(edited[2]).isEqualTo("0012")
        val ambiguous = convert("$header\n5.300\t0\t0\t \tقبض\t1\t2026-12-23\t" +
            "باسم أحمد حوالة من شخص باسم علي حوالة من آخر /الاكسبرس 123")[1]
        assertThat(BankStatementCsv.invalidColumns(ambiguous)).containsAtLeast(1, 6)
    }

    @Test
    fun doesNotGuessMissingFieldsOrAcceptMalformedColumnCounts() {
        val row = convert("$header\n1\t2\t0\t \tقبض\t123\t2026-12-23\tلا يوجد اسم أو إكسبرس")[1]
        assertThat(BankStatementCsv.invalidColumns(row)).containsAtLeast(1, 2, 6)
        assertThrows(IllegalArgumentException::class.java) { convert("$header\n1\t0\t0") }
        val generic = PushbackInputStream("التاريخ;المبلغ\n2026;1".byteInputStream(), ArabicStatementCsv.MAX_HEADER_BYTES)
        assertThat(BankStatementCsv.detectAndRewind(generic, "UTF-8")).isNull()
        assertThat(generic.readBytes().toString(Charsets.UTF_8)).startsWith("التاريخ;")
    }
}
