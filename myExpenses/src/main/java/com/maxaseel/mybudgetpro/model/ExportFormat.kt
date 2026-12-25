package com.maxaseel.mybudgetpro.model

import java.util.Locale

enum class ExportFormat(val mimeType: String) {
    QIF("application/qif"),
    CSV("text/csv"),
    JSON("application/json"),
    HTML("text/html");

    val extension: String
        get() = name.lowercase(Locale.US)
}
