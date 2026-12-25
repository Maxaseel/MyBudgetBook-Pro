package com.maxaseel.mybudgetpro.viewmodel.data

import android.database.Cursor
import java.io.Serializable
import java.math.BigDecimal
import com.maxaseel.mybudgetpro.adapter.IdHolder
import com.maxaseel.mybudgetpro.model.AccountFlag
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.provider.KEY_COLOR
import com.maxaseel.mybudgetpro.provider.KEY_CRITERION
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_CURRENT_BALANCE
import com.maxaseel.mybudgetpro.provider.KEY_DYNAMIC
import com.maxaseel.mybudgetpro.provider.KEY_EXCHANGE_RATE
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.getBoolean
import com.maxaseel.mybudgetpro.provider.getDouble
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getLongOrNull
import com.maxaseel.mybudgetpro.provider.getString

data class Account(
    override val id: Long,
    val label: String,
    val currency: CurrencyUnit,
    val color: Int = -1,
    val type: AccountType,
    val criterion: Long?,
    val isDynamic: Boolean,
    val flag: AccountFlag,
    val exchangeRate: BigDecimal,
    var currentBalance: Long
) : IdHolder, Serializable {
    override fun toString(): String = label

    companion object {
        fun fromCursor(cursor: Cursor, currencyContext: CurrencyContext): Account {
            val currency =
                currencyContext[cursor.getString(KEY_CURRENCY)]
            return Account(
                id = cursor.getLong(KEY_ROWID),
                label = cursor.getString(KEY_LABEL),
                currency,
                color = cursor.getInt(KEY_COLOR),
                type = AccountType.fromAccountCursor(cursor),
                criterion = cursor.getLongOrNull(KEY_CRITERION),
                isDynamic = cursor.getBoolean(KEY_DYNAMIC),
                flag = AccountFlag.fromAccountCursor(cursor),
                exchangeRate = BigDecimal(cursor.getDouble(KEY_EXCHANGE_RATE)),
                currentBalance = cursor.getLong(KEY_CURRENT_BALANCE)
            )
        }
    }
}
