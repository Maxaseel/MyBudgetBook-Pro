package com.maxaseel.mybudgetpro.dialog.select

import android.database.Cursor
import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getString

@Parcelize
data class DataHolder(val id: Long, val label: String) : Parcelable {
    companion object {
        @JvmStatic
        fun fromCursor(cursor: Cursor, labelColumn: String) = DataHolder(
            cursor.getLong(KEY_ROWID),
            cursor.getString(labelColumn)
        )
    }
}
