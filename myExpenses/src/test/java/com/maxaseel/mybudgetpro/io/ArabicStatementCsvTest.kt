// CSV fixtures use escaped tabs and newlines to make the separators explicit.
@file:Suppress("StringShouldBeRawString")

package com.maxaseel.mybudgetpro.io

import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import java.io.File
import java.io.PushbackInputStream
import java.time.LocalDate
import java.time.ZoneId
import org.apache.commons.csv.CSVFormat
import org.junit.Test
import org.mockito.kotlin.mock

class ArabicStatementCsvTest {
    private val header = "\"التاريخ\";\"الأســـــم\";\"رقم الحوالة\";\"الفئة الرئيسية\";" +
        "\"فئة فرعية\";\"الحساب\";\"المبلغ\";\"ملاحظات\""
    private val mapping = intArrayOf(
        R.string.date,
        R.string.payer_or_payee,
        R.string.reference_number,
        R.string.category,
        R.string.subcategory,
        R.string.account,
        R.string.amount,
        R.string.notes
    )

    @Test fun recognizesOnlyTheExpectedHeader() {
        assertThat(ArabicStatementCsv.matches(header)).isTrue()
        assertThat(ArabicStatementCsv.matches("\uFEFF" + header)).isTrue()
        assertThat(
            ArabicStatementCsv.matches(header.replace("ملاحظات", "\u200fالملاحظات"))
        ).isTrue()
        assertThat(ArabicStatementCsv.matches(header.replace("ملاحظات", "عمود آخر"))).isFalse()
        assertThat(ArabicStatementCsv.matches(header.replace("المبلغ", "مبلغ آخر"))).isFalse()
    }

    @Test fun formatDetectionLeavesTheOriginalStreamIntact() {
        val bytes = ("\uFEFF" + header + "\nnext row").toByteArray(Charsets.UTF_8)
        val stream = PushbackInputStream(bytes.inputStream(), ArabicStatementCsv.MAX_HEADER_BYTES)
        assertThat(ArabicStatementCsv.detectAndRewind(stream)).isTrue()
        assertThat(stream.readBytes()).isEqualTo(bytes)
    }

    @Test fun parsesArabicDigitsGroupingDateAndNotes() {
        val input =
            header +
                "\n\"٨\u200f/١٢\u200f/٢٠٢٦\";\"اسم تجريبي\";\"123\";\"النقل\";\"فرعي\";\"حساب تجريبي\";\"-١٣.٠٠٠\";\"  سطر أول\nسطر ثانٍ  \""
        val records = CSVFormat.DEFAULT.withDelimiter(';').parse(input.reader()).records
        val parser = CSVParser(
            mock(),
            records.drop(1),
            mapping,
            QifDateFormat.US,
            CurrencyUnit.DebugInstance,
            AccountType.BANK,
            " > ",
            true
        )
        parser.parse()
        val account = parser.accounts.single()
        val transaction = account.transactions.single()
        assertThat(account.memo).isEqualTo("حساب تجريبي")
        assertThat(transaction.payee).isEqualTo("اسم تجريبي")
        assertThat(transaction.number).isEqualTo("123")
        assertThat(transaction.category).isEqualTo("النقل > فرعي")
        assertThat(transaction.memo).isEqualTo("  سطر أول\nسطر ثانٍ  ")
        assertThat(transaction.amount).isEqualToIgnoringScale(-13000)
        assertThat(transaction.date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate())
            .isEqualTo(LocalDate.of(2026, 12, 8))
    }

    @Test fun verifiesAttachedStatementWhenAvailable() {
        val path = System.getenv("BUDGET_STATEMENT_VERIFY_PATH") ?: return
        val file = File(path)
        assertThat(ArabicStatementCsv.matches(file.useLines { it.first() })).isTrue()
        val records = file.reader().use { CSVFormat.DEFAULT.withDelimiter(';').parse(it).records }
        val parser = CSVParser(
            mock(),
            records.drop(1),
            mapping,
            QifDateFormat.EU,
            CurrencyUnit.DebugInstance,
            AccountType.BANK,
            " > ",
            true
        )
        parser.parse()
        assertThat(parser.accounts.sumOf { it.transactions.size }).isEqualTo(records.size - 1)
    }

    @Test fun rejectsMalformedNumbersAndDates() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            ArabicStatementCsv.amount("١٢.٣٤")
        }
        org.junit.Assert.assertThrows(java.time.DateTimeException::class.java) {
            ArabicStatementCsv.date("٣١/٢/٢٠٢٦")
        }
    }
}
