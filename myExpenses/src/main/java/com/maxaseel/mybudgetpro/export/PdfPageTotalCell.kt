package com.maxaseel.mybudgetpro.export

import com.maxaseel.mybudgetpro.export.pdf.PdfAlign
import com.maxaseel.mybudgetpro.export.pdf.PdfBorders
import com.maxaseel.mybudgetpro.export.pdf.PdfCell
import com.maxaseel.mybudgetpro.export.pdf.PdfPadding
import com.maxaseel.mybudgetpro.export.pdf.PdfTextStyle

private const val PAGE_TOTAL_BACKGROUND = 0xffe8f5e9

internal fun pdfPageTotalCell(
    label: String,
    value: String,
    columnCount: Int,
    padding: PdfPadding,
    borders: PdfBorders
): PdfCell = PdfCell.text(
    "$label: $value",
    PdfTextStyle.BOLD,
    PdfAlign.CENTER,
    colSpan = columnCount,
    padding = padding,
    borders = borders,
    backgroundColor = PAGE_TOTAL_BACKGROUND.toInt()
)
