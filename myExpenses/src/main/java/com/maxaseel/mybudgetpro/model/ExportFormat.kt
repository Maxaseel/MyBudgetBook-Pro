package com.maxaseel.mybudgetpro.model

import java.util.Locale

enum class ExportFormat(val mimeType: String) {
    QIF("application/qif"),
    CSV("text/csv"),
    JSON("application/json"),
    HTML("text/html"),
    XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    PDF("application/pdf"),
    PDF_SUMMARY("application/pdf");

    val extension: String
        get() = if (this == PDF_SUMMARY) "pdf" else name.lowercase(Locale.US)
}

fun canResetAfterExport(format: ExportFormat, hasPeriod: Boolean, hasExtraFilter: Boolean): Boolean =
    format != ExportFormat.PDF && format != ExportFormat.PDF_SUMMARY && !hasPeriod && !hasExtraFilter

fun shouldMarkExported(format: ExportFormat): Boolean =
    format != ExportFormat.PDF && format != ExportFormat.PDF_SUMMARY
