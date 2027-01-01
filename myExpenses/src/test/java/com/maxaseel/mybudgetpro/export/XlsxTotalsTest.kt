package com.maxaseel.mybudgetpro.export

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.TransactionDTO
import java.io.File
import java.math.BigDecimal
import java.time.ZonedDateTime
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class XlsxTotalsTest {
    private fun transaction(
        currency: String,
        amount: String,
        status: CrStatus? = null
    ) = TransactionDTO(
        uuid = "synthetic",
        date = ZonedDateTime.parse("2026-12-23T00:00:00Z"),
        payee = null,
        amount = BigDecimal(amount),
        currency = currency,
        catId = null,
        transferAccount = null,
        comment = null,
        methodLabel = null,
        status = status,
        referenceNumber = null,
        attachmentFileNames = null,
        tagList = null,
        splits = null
    )

    @Test
    fun mergedStagedTotalsKeepCurrenciesSeparateAndExcludeVoid() {
        val context = ApplicationProvider.getApplicationContext<MyApplication>()
        val first = File.createTempFile("xlsx-totals-", ".xml", context.cacheDir)
        val second = File.createTempFile("xlsx-totals-", ".xml", context.cacheDir)
        try {
            val one = XlsxTotals().apply {
                add(transaction("USD", "12.30"))
                add(transaction("USD", "-50", CrStatus.VOID))
                add(transaction("EUR", "2.00"))
            }
            val two = XlsxTotals().apply { add(transaction("USD", "-4.10")) }
            first.writeText("<row/>" + one.metadata())
            second.writeText("<row/>" + two.metadata())
            val totals = XlsxTotals.read(listOf(first, second))
            assertThat(totals.getValue("USD").compareTo(BigDecimal("8.20"))).isEqualTo(0)
            assertThat(totals.getValue("EUR").compareTo(BigDecimal("2.00"))).isEqualTo(0)
            val row = xlsxTotalRow(
                listOf(XlsxColumn.ROW_NUMBER, XlsxColumn.AMOUNT),
                "Total",
                totals,
                false
            ) { "<text>$it</text>" }
            assertThat(row).contains("<text>Total</text>")
            assertThat(row).contains("USD: 8.20")
            assertThat(row).contains("EUR: 2.00")
        } finally {
            first.delete()
            second.delete()
        }
    }

    @Test
    fun multipleCurrencyTotalsUseTheSelectedDisplayFormatter() {
        val row = xlsxTotalRow(
            listOf(XlsxColumn.ROW_NUMBER, XlsxColumn.AMOUNT), "Total",
            mapOf("USD" to BigDecimal("1234.50"), "EUR" to BigDecimal("-2.00")), true,
            { currency, amount -> "$currency formatted $amount" }
        ) { "<text>$it</text>" }
        assertThat(row).contains("USD: USD formatted 1234.50")
        assertThat(row).contains("EUR: EUR formatted -2.00")
    }

    @Test
    fun singleAmountColumnKeepsTotalNumeric() {
        val row = xlsxTotalRow(
            listOf(XlsxColumn.AMOUNT),
            "Total",
            mapOf("USD" to BigDecimal("-2.50")),
            true
        ) { "<text>$it</text>" }
        assertThat(row).isEqualTo("""<row><c t="n" s="1"><v>-2.50</v></c></row>""")
    }
}
