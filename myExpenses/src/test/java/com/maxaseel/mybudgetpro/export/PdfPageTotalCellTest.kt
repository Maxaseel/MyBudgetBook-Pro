package com.maxaseel.mybudgetpro.export

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.export.pdf.PdfAlign
import com.maxaseel.mybudgetpro.export.pdf.PdfBorders
import com.maxaseel.mybudgetpro.export.pdf.PdfPadding
import com.maxaseel.mybudgetpro.export.pdf.PdfTextStyle
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfPageTotalCellTest {
    @Test
    fun pageTotalSpansEverySelectedColumnAndKeepsAmountsTogether() {
        val borders = PdfBorders(top = true, bottom = true, left = true, right = true)
        for (columnCount in listOf(1, 2, 11)) {
            val cell = pdfPageTotalCell(
                "إجمالي الصفحة",
                "2,524,800 USD\n10 EUR",
                columnCount,
                PdfPadding.all(3f),
                borders
            )
            assertThat(cell.colSpan).isEqualTo(columnCount)
            assertThat(cell.items).containsExactly(
                "إجمالي الصفحة: 2,524,800 USD\n10 EUR" to PdfTextStyle.BOLD
            )
            assertThat(cell.align).isEqualTo(PdfAlign.CENTER)
            assertThat(cell.borders).isEqualTo(borders)
        }
    }
}
