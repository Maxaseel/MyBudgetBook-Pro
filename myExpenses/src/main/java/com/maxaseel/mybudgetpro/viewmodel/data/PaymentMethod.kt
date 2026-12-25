package com.maxaseel.mybudgetpro.viewmodel.data

import android.database.Cursor
import com.maxaseel.mybudgetpro.provider.KEY_IS_NUMBERED
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.getBoolean
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getString

data class PaymentMethod(
    val id: Long,
    val label: String,
    val isNumbered: Boolean
) {
    override fun toString(): String = label

    companion object {
        fun from(cursor: Cursor): PaymentMethod = PaymentMethod(
            id = cursor.getLong(KEY_ROWID),
            label = cursor.getString(KEY_LABEL),
            isNumbered = cursor.getBoolean(KEY_IS_NUMBERED)
        )
    }
}
