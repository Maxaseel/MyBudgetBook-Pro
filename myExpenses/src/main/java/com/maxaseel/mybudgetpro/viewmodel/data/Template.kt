package com.maxaseel.mybudgetpro.viewmodel.data

import android.database.Cursor
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_TITLE

data class Template(val id: Long, val title: String) {
    companion object {
        fun fromCursor(cursor: Cursor) = Template(
            cursor.getLong(cursor.getColumnIndexOrThrow(KEY_ROWID)),
            cursor.getString(cursor.getColumnIndexOrThrow(KEY_TITLE))
        )
    }
}
