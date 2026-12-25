package com.maxaseel.mybudgetpro.viewmodel.data

import android.content.Context
import android.database.Cursor
import androidx.compose.runtime.Immutable
import kotlin.math.sign
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_DESCRIPTION
import com.maxaseel.mybudgetpro.provider.KEY_EQUIVALENT_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_EQUIVALENT_SUM
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PAYEEID
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.KEY_SUM
import com.maxaseel.mybudgetpro.provider.getLongOrNull

@Immutable
data class DisplayDebt(
    val id: Long,
    val label: String,
    val description: String,
    val payeeId: Long,
    val amount: Long,
    val currency: CurrencyUnit,
    val date: Long,
    val payeeName: String,
    val isSealed: Boolean = false,
    val sum: Long = 0,
    val equivalentAmount: Long? = null,
    val equivalentSum: Long? = null
) {
    val currentBalance: Long
        get() = amount - sum

    val currentEquivalentBalance: Long
        get() = (equivalentAmount ?: amount) - (equivalentSum ?: sum)

    fun title(context: Context) = when (val signum = currentBalance.sign) {
        0 -> payeeName

        else -> context.getString(
            if (signum == 1) R.string.debt_owes_me else R.string.debt_I_owe,
            payeeName
        )
    }

    companion object {
        fun fromCursor(cursor: Cursor, currencyContext: CurrencyContext) = DisplayDebt(
            cursor.getLong(cursor.getColumnIndexOrThrow(KEY_ROWID)),
            cursor.getString(cursor.getColumnIndexOrThrow(KEY_LABEL)),
            cursor.getString(cursor.getColumnIndexOrThrow(KEY_DESCRIPTION)),
            cursor.getLong(cursor.getColumnIndexOrThrow(KEY_PAYEEID)),
            cursor.getLong(cursor.getColumnIndexOrThrow(KEY_AMOUNT)),
            currencyContext[cursor.getString(cursor.getColumnIndexOrThrow(KEY_CURRENCY))],
            cursor.getLong(cursor.getColumnIndexOrThrow(KEY_DATE)),
            cursor.getString(cursor.getColumnIndexOrThrow(KEY_PAYEE_NAME)),
            cursor.getInt(cursor.getColumnIndexOrThrow(KEY_SEALED)) == 1,
            cursor.getColumnIndex(KEY_SUM).takeIf { it != -1 }?.let { cursor.getLong(it) } ?: 0,
            cursor.getLongOrNull(KEY_EQUIVALENT_AMOUNT),
            cursor.getColumnIndex(KEY_EQUIVALENT_SUM).takeIf { it != -1 }
                ?.let { cursor.getLong(it) } ?: 0

        )
    }
}
