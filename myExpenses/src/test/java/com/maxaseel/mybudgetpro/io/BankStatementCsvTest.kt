// CSV fixtures use escaped tabs and newlines to make the separators explicit.
@file:Suppress("StringShouldBeRawString")

package com.maxaseel.mybudgetpro.io

import com.google.common.truth.Truth.assertThat
import java.io.PushbackInputStream
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVRecord
import org.junit.Assert.assertThrows
import org.junit.Test

class BankStatementCsvTest {
    private val header = "المدين\tالدائن\tالرصيد\tحالته\tالمستند\tالرقم\tالتاريخ\tملاحظات"
    private val first =
        "الحوشبي الادارة باسم يوسف سلمان صالح فرحان داوود " +
            "حوالة من اصيل رقم الحوالة 465025502848 وخدمة تحويل 500/رقم الاكسبرس 202664834175"
    private val second =
        "النجم الادارة باسم علي مصلح علي معصار " +
            "حوالة من اصيل رقم الحوالة 749877662009 وخدمة تحويل 300/الإكسبرس 43143240"

    private fun convert(text: String, notes: Boolean = true): List<CSVRecord> {
        val stream =
            PushbackInputStream(text.byteInputStream(), ArabicStatementCsv.MAX_HEADER_BYTES)
        val layout = BankStatementCsv.detectAndRewind(stream, "UTF-8")!!
        val source = CSVFormat.DEFAULT.withDelimiter(
            layout.delimiter
        ).parse(stream.reader()).records
        return BankStatementCsv.transform(
            source,
            layout,
            "النقل",
            "نقل شهر 12/2026 الدفعة الأولى",
            notes
        )
    }

    @Test
    fun convertsExamplesWithoutConfusingExpressWithRemittanceNumber() {
        val rows = convert(
            "$header\n165,000\t0\t0\t \tقبض حوالة\t2522575\t2026-12-23\t$first\n" +
                "5,300\t0\t0\t \tقبض حوالة\t2522579\t2026-12-23\t$second"
        )
        assertThat(rows).hasSize(3)
        assertThat(rows[1].toList()).containsExactly(
            "23/12/2026", "يوسف سلمان صالح فرحان داوود",
            "202664834175", "النقل", "", "نقل شهر 12/2026 الدفعة الأولى", "-165000",
            "2522575", first, first
        ).inOrder()
        assertThat(rows[2].toList()).containsExactly(
            "23/12/2026", "علي مصلح علي معصار",
            "43143240", "النقل", "", "نقل شهر 12/2026 الدفعة الأولى", "-5300",
            "2522579", second, second
        ).inOrder()
        assertThat(BankStatementCsv.invalidColumns(rows[1])).isEmpty()
    }

    @Test
    fun prefersExplicitReferenceAndAcceptsBothNameBoundaries() {
        val notes = listOf(
            "باسم أحمد سالم حوالة من المرسل رقم الحوالة 111 /الرقم العام 00222",
            "باسم أحمد سالم حوالة من المرسل رقم الحوالة 111 /داديه اون لاين 00333",
            "باسم أحمد سالم حوالة من المرسل اكسبرس 111 / اكسبرس مرجعي /رقم الاكسبرس 00444",
            "باسم أحمد سالم من المرسل اكسبرس 111; وخدمة تحويل 300/الرقم العام 00555",
            "باسم أحمد سالم حوالة من المرسل /الهتار اكسبرس 00666"
        )
        val rows = convert(
            notes.joinToString("\n", prefix = "$header\n") {
                "1\t0\t0\t \tقبض\t12\t2026-12-23\t$it"
            }
        ).drop(1)
        assertThat(rows.map { it[1] }).containsExactlyElementsIn(List(5) { "أحمد سالم" })
        assertThat(
            rows.map {
                it[2]
            }
        ).containsExactly("00222", "00333", "00444", "00555", "00666").inOrder()
        assertThat(rows.all { BankStatementCsv.invalidColumns(it).isEmpty() }).isTrue()
        val conflicted = convert(
            "$header\n1\t0\t0\t \tقبض\t12\t2026-12-23\t" +
                "باسم أحمد سالم من المرسل اكسبرس 111 /الرقم العام 222 /رقم الاكسبرس 333"
        )[1]
        assertThat(BankStatementCsv.invalidColumns(conflicted)).containsExactly(2)
    }

    @Test
    fun usesRemittanceNumberWhenNoExpressOrOtherReferenceIsPresent() {
        val notes = "المركز الرئيسي باسم أحمد سالم حوالة من سارة محمد رقم الحوالة 031010603189"
        val row = convert("$header\n1\t0\t0\t \tقبض\t12\t2026-12-23\t$notes")[1]
        assertThat(row[1]).isEqualTo("أحمد سالم")
        assertThat(row[2]).isEqualTo("031010603189")
        assertThat(row[7]).isEqualTo("12")
        assertThat(BankStatementCsv.invalidColumns(row)).isEmpty()
    }

    @Test
    fun extractsAccountRecipientAndOnlyAllowsMissingReferencesForRecognizedAccountTransfers() {
        val notes = "عليكم إلى حساب محمد صالح أحمد سالم / حسب الرسالة"
        val rowPrefix = "1\t0\t0\t \tقبض\t12\t2026-12-23\t"
        val rows = convert(
            "$header\n$rowPrefix$notes\n" +
                "$rowPrefix$notes /الرقم العام 123 /رقم الاكسبرس 456\n" +
                "${rowPrefix}باسم أحمد سالم حوالة من المرسل"
        )
        assertThat(rows[1][1]).isEqualTo("محمد صالح أحمد سالم")
        assertThat(rows[1][2]).isEmpty()
        assertThat(BankStatementCsv.invalidColumns(rows[1])).isEmpty()
        assertThat(BankStatementCsv.invalidColumns(rows[2])).containsExactly(2)
        assertThat(BankStatementCsv.invalidColumns(rows[3])).containsExactly(2)
    }

    @Test
    fun preservesAccountNameNumberWithoutTreatingItAsRemittanceReference() {
        val rowPrefix = "1\t0\t0\t \tقبض\t12\t2026-12-23\t"
        val name = "محمد صالح علي صالح العرشي"
        val suffixes = listOf("2", "٢", "۰۲")
        val rows = convert(
            suffixes.joinToString("\n", prefix = "$header\n") { suffix ->
                "${rowPrefix}عليكم الى حساب $name $suffix/حسب الرسالة"
            } + "\n${rowPrefix}عليكم الى حساب 123/حسب الرسالة"
        ).drop(1)
        rows.take(3).forEachIndexed { index, row ->
            assertThat(row[1]).isEqualTo("$name ${suffixes[index]}")
            assertThat(row[2]).isEmpty()
            assertThat(BankStatementCsv.invalidColumns(row)).isEmpty()
        }
        assertThat(BankStatementCsv.invalidColumns(rows.last())).containsAtLeast(1, 2)
    }

    @Test
    fun extractsMobileRechargeServiceAndUsesDestinationNumberAsReference() {
        val service = "شحن الرصيد مقابل تسديد خدمة : 1- يمن موبايل باقات"
        val notes = "عليكم الى حساب الامين تيليكوم لخدمات $service للرقم:"
        val rowPrefix = "1\t0\t0\t \tقبض\t12\t2026-12-23\t"
        val rows = convert(
            "$header\n$rowPrefix$notes 071548370\n$rowPrefix$notes\n" +
                "${rowPrefix}باسم أحمد سالم حوالة من المرسل للرقم: 071548370"
        )
        assertThat(rows[1][1]).isEqualTo(service)
        assertThat(rows[1][2]).isEqualTo("071548370")
        assertThat(BankStatementCsv.invalidColumns(rows[1])).isEmpty()
        assertThat(rows[2][1]).isEqualTo(service)
        assertThat(BankStatementCsv.invalidColumns(rows[2])).containsExactly(2)
        assertThat(BankStatementCsv.invalidColumns(rows[3])).containsExactly(2)
    }

    @Test
    fun recognizesAlternateStatementAndAppendsRecipientReferenceToPrecedingRow() {
        val alternate = "مدين\tدائن\tالرصيد \tحالته\tالعملة\tالتاريخ\tالمستند\tرقمه\tالبيان"
        val rows = convert(
            "$alternate\n100\t0\t0\t \tريال\t2\u200f//10\u200f//2026\tقبض\t12\t" +
                "باسم أحمد سالم حوالة من المرسل اكسبرس 111\nالمستلم/الإكسبرس 00222\n" +
                "200\t0\t0\t \tريال\t3/10/2026\tقبض\t13\tباسم علي سالم من المرسل /الرقم العام 00333"
        )
        assertThat(rows).hasSize(3)
        assertThat(rows[1][0]).isEqualTo("02/10/2026")
        assertThat(rows[1][2]).isEqualTo("00222")
        assertThat(rows[1][8]).contains("\nالمستلم/الإكسبرس 00222")
        assertThat(rows[2][2]).isEqualTo("00333")
        assertThat(BankStatementCsv.invalidColumns(rows[2])).isEmpty()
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
        val row = convert(
            "$header\n1,5\t30\t0\t \tقبض\t12\t2026-02-31\tباسم شخص حوالة من غيره /الإكسبرس 12 /الاكسبرس 34"
        )[1]
        assertThat(BankStatementCsv.invalidColumns(row)).containsAtLeast(0, 2, 6)
        var edited = BankStatementCsv.replaceCell(row, 0, "23/12/2026")
        edited = BankStatementCsv.replaceCell(edited, 2, "0012")
        edited = BankStatementCsv.replaceCell(edited, 6, "-1500")
        assertThat(BankStatementCsv.invalidColumns(edited)).isEmpty()
        assertThat(edited[2]).isEqualTo("0012")
        val ambiguous = convert(
            "$header\n5.300\t0\t0\t \tقبض\t1\t2026-12-23\t" +
                "باسم أحمد حوالة من شخص باسم علي حوالة من آخر /الاكسبرس 123"
        )[1]
        assertThat(BankStatementCsv.invalidColumns(ambiguous)).containsAtLeast(1, 6)
    }

    @Test
    fun doesNotGuessMissingFieldsOrAcceptMalformedColumnCounts() {
        val row = convert("$header\n1\t2\t0\t \tقبض\t123\t2026-12-23\tلا يوجد اسم أو إكسبرس")[1]
        assertThat(BankStatementCsv.invalidColumns(row)).containsAtLeast(1, 2, 6)
        assertThrows(IllegalArgumentException::class.java) { convert("$header\n1\t0\t0") }
        val generic =
            PushbackInputStream(
                "التاريخ;المبلغ\n2026;1".byteInputStream(),
                ArabicStatementCsv.MAX_HEADER_BYTES
            )
        assertThat(BankStatementCsv.detectAndRewind(generic, "UTF-8")).isNull()
        assertThat(generic.readBytes().toString(Charsets.UTF_8)).startsWith("التاريخ;")
    }
}
