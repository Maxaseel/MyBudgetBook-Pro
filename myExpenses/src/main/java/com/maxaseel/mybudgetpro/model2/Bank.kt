package com.maxaseel.mybudgetpro.model2

import android.database.Cursor
import android.os.Parcelable
import java.io.Serializable
import kotlinx.parcelize.Parcelize
import com.maxaseel.mybudgetpro.provider.KEY_BANK_NAME
import com.maxaseel.mybudgetpro.provider.KEY_BIC
import com.maxaseel.mybudgetpro.provider.KEY_BLZ
import com.maxaseel.mybudgetpro.provider.KEY_COUNT
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_USER_ID
import com.maxaseel.mybudgetpro.provider.KEY_VERSION
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getString

const val CURRENT_VERSION = 2

@Parcelize
data class Bank(
    val id: Long = 0L,
    val blz: String,
    val bic: String,
    val bankName: String,
    val userId: String,
    val version: Int = CURRENT_VERSION,
    /**
     * holds the number of accounts linked to this bank
     */
    val count: Int = 0
) : Parcelable, Serializable {
    override fun toString(): String = "$bankName ($userId)"

    companion object {
        fun fromCursor(cursor: Cursor) = Bank(
            id = cursor.getLong(KEY_ROWID),
            blz = cursor.getString(KEY_BLZ),
            bic = cursor.getString(KEY_BIC),
            bankName = cursor.getString(KEY_BANK_NAME),
            userId = cursor.getString(KEY_USER_ID),
            version = cursor.getInt(KEY_VERSION),
            count = cursor.getInt(KEY_COUNT)
        )
    }
}
