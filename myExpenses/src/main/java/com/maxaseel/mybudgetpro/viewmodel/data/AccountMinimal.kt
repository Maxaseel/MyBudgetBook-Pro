package com.maxaseel.mybudgetpro.viewmodel.data

import android.content.Context
import android.database.Cursor
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.adapter.IdHolder
import com.maxaseel.mybudgetpro.model.AccountFlag
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.HOME_AGGREGATE_ID
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getString

data class AccountMinimal(
    override val id: Long,
    val label: String,
    val currency: String,
    val type: AccountType?,
    val flag: AccountFlag?
) : IdHolder {
    override fun toString(): String = label

    companion object {
        fun fromCursor(context: Context, cursor: Cursor): AccountMinimal {
            val id = cursor.getLong(KEY_ROWID)
            return AccountMinimal(
                id = id,
                label = if (id == HOME_AGGREGATE_ID) {
                    context.getString(R.string.grand_total)
                } else {
                    cursor.getString(KEY_LABEL)
                },
                currency = cursor.getString(KEY_CURRENCY),
                type = if (id < 0) null else AccountType.fromAccountCursor(cursor),
                flag = if (id < 0) null else AccountFlag.fromAccountCursor(cursor)
            )
        }
    }
}
