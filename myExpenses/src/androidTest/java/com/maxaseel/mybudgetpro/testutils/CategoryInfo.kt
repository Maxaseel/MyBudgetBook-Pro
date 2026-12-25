package com.maxaseel.mybudgetpro.testutils

import android.content.ContentValues
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_TYPE

internal data class CategoryInfo(
    val label: String,
    val id: Long? = null,
    val parentId: Long? = null,
    val type: Int = 0
) {

    val contentValues: ContentValues
        get() = ContentValues().apply {
            put(KEY_LABEL, label)
            if (parentId != null) {
                put(KEY_PARENTID, parentId)
            }
            put(KEY_TYPE, type)
        }
}
