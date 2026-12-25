package com.maxaseel.mybudgetpro.provider

import android.content.ContentValues
import com.maxaseel.mybudgetpro.util.Utils

class PayeeInfo @JvmOverloads constructor(val name: String?, val parentId: Long? = null) {
    val contentValues = ContentValues(2).apply {
        put(KEY_PAYEE_NAME, name)
        put(
            KEY_PAYEE_NAME_NORMALIZED,
            Utils.normalize(name)
        )
        put(KEY_PARENTID, parentId)
    }
}
