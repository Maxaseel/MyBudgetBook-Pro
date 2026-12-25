package com.maxaseel.mybudgetpro.testutils

import android.content.ContentValues
import com.maxaseel.mybudgetpro.provider.KEY_CODE
import com.maxaseel.mybudgetpro.provider.KEY_LABEL

class CurrencyInfo(val label: String, val code: String) {
    val contentValues = ContentValues().apply {
        put(KEY_LABEL, label)
        put(KEY_CODE, code)
    }
}
