package com.maxaseel.mybudgetpro.viewmodel

import android.database.Cursor
import com.maxaseel.mybudgetpro.provider.KEY_COUNT
import com.maxaseel.mybudgetpro.provider.KEY_HAS_TRANSFERS
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_CATEGORIES
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_METHODS
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_PAYEES
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_TAGS
import com.maxaseel.mybudgetpro.provider.getBoolean

data class SumInfo(
    val hasItems: Boolean,
    val mappedCategories: Boolean,
    val mappedPayees: Boolean,
    val mappedMethods: Boolean,
    val hasTransfers: Boolean,
    val hasTags: Boolean
) {
    companion object {
        fun fromCursor(cursor: Cursor) =
            SumInfo(
                cursor.getBoolean(KEY_COUNT),
                cursor.getBoolean(KEY_MAPPED_CATEGORIES),
                cursor.getBoolean(KEY_MAPPED_PAYEES),
                cursor.getBoolean(KEY_MAPPED_METHODS),
                cursor.getBoolean(KEY_HAS_TRANSFERS),
                cursor.getBoolean(KEY_MAPPED_TAGS)
            )

        val EMPTY = SumInfo(
            hasItems = false,
            mappedCategories = false,
            mappedPayees = false,
            mappedMethods = false,
            hasTransfers = false,
            hasTags = false
        )
    }
}
