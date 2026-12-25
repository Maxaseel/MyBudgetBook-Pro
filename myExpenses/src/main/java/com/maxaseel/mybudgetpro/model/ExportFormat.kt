package com.maxaseel.mybudgetpro.model

import java.util.*
import com.maxaseel.mybudgetpro.R

enum class ExportFormat(val mimeType: String, val resId: Int) {
    QIF("application/qif", R.id.qif),
    CSV("text/csv", R.id.csv),
    JSON("application/json", R.id.json),
    HTML("text/html", R.id.html);

    val extension: String
        get() = name.lowercase(Locale.US)
}
