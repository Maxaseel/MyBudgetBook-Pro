package com.maxaseel.mybudgetpro.viewmodel.data

import android.database.Cursor
import com.maxaseel.mybudgetpro.provider.KEY_BIC
import com.maxaseel.mybudgetpro.provider.KEY_IBAN
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_DEBTS
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_TEMPLATES
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_TRANSACTIONS
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SHORT_NAME
import com.maxaseel.mybudgetpro.provider.filter.NULL_ITEM_ID
import com.maxaseel.mybudgetpro.provider.getBoolean
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getLongOrNull
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringOrNull

data class Party(
    val id: Long,
    val name: String,
    val shortName: String? = null,
    val bic: String? = null,
    val iban: String? = null,
    val mappedTransactions: Boolean = false,
    val mappedTemplates: Boolean = false,
    val mappedDebts: Boolean = false,
    val isDuplicate: Boolean = false,
    val duplicates: List<Party> = emptyList()
) {
    override fun toString() = name

    val isUnused: Boolean
        get() = id != NULL_ITEM_ID && !mappedTransactions && !mappedTemplates && !mappedDebts &&
            duplicates.all { it.isUnused }

    companion object {
        fun fromCursor(cursor: Cursor) = Party(
            cursor.getLong(KEY_ROWID),
            cursor.getString(KEY_PAYEE_NAME),
            cursor.getStringOrNull(KEY_SHORT_NAME),
            cursor.getStringOrNull(KEY_BIC),
            cursor.getStringOrNull(KEY_IBAN),
            cursor.getBoolean(KEY_MAPPED_TRANSACTIONS),
            cursor.getBoolean(KEY_MAPPED_TEMPLATES),
            cursor.getBoolean(KEY_MAPPED_DEBTS),
            cursor.getLongOrNull(KEY_PARENTID) != null
        )
    }
}
