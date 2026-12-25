package com.maxaseel.mybudgetpro.viewmodel.data

import android.database.Cursor
import android.os.Parcelable
import androidx.annotation.ColorInt
import kotlinx.parcelize.Parcelize
import com.maxaseel.mybudgetpro.provider.KEY_COLOR
import com.maxaseel.mybudgetpro.provider.KEY_COUNT
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.getIntIfExists
import com.maxaseel.mybudgetpro.provider.getIntOrNull
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.util.ui.Itag

@Parcelize
data class Tag(
    val id: Long,
    override val label: String,
    @ColorInt override val color: Int? = null,
    val count: Int = 0
) :
    Parcelable, Itag {
    init {
        check(id > 0)
    }

    override fun toString() = label

    companion object {
        fun fromCursor(cursor: Cursor) = Tag(
            id = cursor.getLong(KEY_ROWID),
            label = cursor.getString(KEY_LABEL),
            color = cursor.getIntOrNull(KEY_COLOR),
            count = cursor.getIntIfExists(KEY_COUNT) ?: 0
        )
    }
}
