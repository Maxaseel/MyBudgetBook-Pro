package com.maxaseel.mybudgetpro.export

import com.google.common.truth.Truth.assertThat
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfTotalsTest {
    private fun entry(currency: String, amount: String, part: Boolean = false, void: Boolean = false) =
        JSONObject().put("currency", currency).put("amount", amount).put("part", part).put("void", void)

    @Test
    fun amountsRemainHiddenWhenTheirColumnIsNotSelected() {
        assertThat(pdfIncludesTotals(listOf(PdfColumn.NAME, PdfColumn.DATE))).isFalse()
        assertThat(pdfIncludesTotals(listOf(PdfColumn.NAME, PdfColumn.AMOUNT))).isTrue()
    }

    @Test
    fun totalsCountSplitParentsOnceExcludeVoidAndKeepCurrenciesSeparate() {
        val totals = linkedMapOf<String, PdfAmountTotals>()
        listOf(
            entry("USD", "-100.00"),
            entry("USD", "-30.00", part = true),
            entry("USD", "-70.00", part = true),
            entry("USD", "200.00"),
            entry("USD", "-50.00", void = true),
            entry("EUR", "-12.50"),
            entry("EUR", "40.00")
        ).forEach { totals.addPdfContribution(pdfAmountContribution(it)) }
        assertThat(totals.keys).containsExactly("USD", "EUR").inOrder()
        assertThat(totals.getValue("USD").income).isEqualTo(BigDecimal("200.00"))
        assertThat(totals.getValue("USD").expenses).isEqualTo(BigDecimal("-100.00"))
        assertThat(totals.getValue("USD").balance).isEqualTo(BigDecimal("100.00"))
        assertThat(totals.getValue("EUR").balance).isEqualTo(BigDecimal("27.50"))
    }

    @Test
    fun pendingRowMovesToNextPageWithoutBeingCountedOnThePreviousPage() {
        val pages = PdfPageTotals()
        val first = pdfAmountContribution(entry("USD", "-10.00"))
        val next = pdfAmountContribution(entry("USD", "25.00"))
        pages.stage(first)
        assertThat(pages.preview().getValue("USD").balance).isEqualTo(BigDecimal("-10.00"))
        pages.startRow()
        pages.stage(next)
        assertThat(pages.preview().getValue("USD").balance).isEqualTo(BigDecimal("15.00"))
        assertThat(pages.finishPage().getValue("USD").balance).isEqualTo(BigDecimal("-10.00"))
        assertThat(pages.preview().getValue("USD").balance).isEqualTo(BigDecimal("25.00"))
        pages.startRow()
        assertThat(pages.finishPage().getValue("USD").balance).isEqualTo(BigDecimal("25.00"))
        assertThat(pages.finishPage()).isEmpty()
    }
}
