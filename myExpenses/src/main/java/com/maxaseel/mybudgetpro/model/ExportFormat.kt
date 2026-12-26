package com.maxaseel.mybudgetpro.model

import java.util.Locale

enum class ExportFormat(val mimeType: String) {
    QIF("application/qif"),
    CSV("text/csv"),
    JSON("application/json"),
    HTML("text/html"),
    XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    val extension: String
        get() = name.lowercase(Locale.US)
}
