package com.maxaseel.mybudgetpro.db2.entities

import android.database.Cursor
import com.maxaseel.mybudgetpro.db2.FLAG_NEUTRAL
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNT_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_CATID
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.KEY_CR_STATUS
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_DEBT_ID
import com.maxaseel.mybudgetpro.provider.KEY_EQUIVALENT_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_ICON
import com.maxaseel.mybudgetpro.provider.KEY_IS_PORTFOLIO
import com.maxaseel.mybudgetpro.provider.KEY_METHODID
import com.maxaseel.mybudgetpro.provider.KEY_METHOD_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ORIGINAL_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_ORIGINAL_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PATH
import com.maxaseel.mybudgetpro.provider.KEY_PAYEEID
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_REFERENCE_NUMBER
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.KEY_STATUS
import com.maxaseel.mybudgetpro.provider.KEY_TAGLIST
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_ACCOUNT
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_PEER
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.KEY_VALUE_DATE
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_NONE
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.provider.STATUS_NONE
import com.maxaseel.mybudgetpro.provider.getBoolean
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getIntIfExists
import com.maxaseel.mybudgetpro.provider.getIntIfExistsOr0
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getLongOrNull
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringIfExists
import com.maxaseel.mybudgetpro.provider.getStringOrNull
import com.maxaseel.mybudgetpro.provider.splitStringList

data class Transaction(
    /** Corresponds to KEY_ROWID (integer primary key autoincrement) */
    val id: Long = 0,

    /** Corresponds to KEY_STATUS (integer not null) read-only */
    val status: Int = STATUS_NONE,

    /** Corresponds to KEY_COMMENT (text) */
    val comment: String? = null,

    /** Corresponds to KEY_DATE (datetime not null) */
    val date: Long = System.currentTimeMillis() / 1000,

    /** Corresponds to KEY_VALUE_DATE (datetime not null) */
    val valueDate: Long = date,

    /** Corresponds to KEY_AMOUNT (integer not null) - Amount in minor units (e.g., cents) */
    val amount: Long,

    /** Corresponds to KEY_CATID (integer) - Foreign key to categories table */
    val categoryId: Long? = null,

    /** Corresponds to KEY_ACCOUNTID (integer not null) - Foreign key to accounts table */
    val accountId: Long,

    /** Corresponds to KEY_PAYEEID (integer) - Foreign key to payees table */
    val payeeId: Long? = null,

    /** Corresponds to KEY_TRANSFER_PEER (integer) - Self-referencing key for the other part of a transfer */
    val transferPeerId: Long? = null,

    /** Corresponds to KEY_TRANSFER_ACCOUNT (integer) - The ID of the account on the other side of a transfer */
    val transferAccountId: Long? = null,

    /** Corresponds to KEY_METHODID (integer) - Foreign key to methods table */
    val methodId: Long? = null,

    /** Corresponds to KEY_PARENTID (integer) - Self-referencing key for split transaction parents */
    val parentId: Long? = null,

    /** Corresponds to KEY_CR_STATUS (text not null) - Cleared/reconciled status */
    val crStatus: CrStatus = CrStatus.UNRECONCILED,

    /** Corresponds to KEY_REFERENCE_NUMBER (text) */
    val referenceNumber: String? = null,

    /** Corresponds to KEY_ORIGINAL_AMOUNT (integer) - Amount before currency conversion */
    val originalAmount: Long? = null,

    /** Corresponds to KEY_ORIGINAL_CURRENCY (text) - Currency code before conversion */
    val originalCurrency: String? = null,

    /** equivalent amount is stored in separate table by content provider */
    val equivalentAmount: Long? = null,

    /** Corresponds to KEY_DEBT_ID (integer) - Foreign key to debts table */
    val debtId: Long? = null,

    /**
     * Read-only property holding the full category path, populated from a provider query.
     */
    val categoryPath: String? = null,

    /**
     * the list of linked tag ids.
     */
    val tagList: List<Long> = emptyList(),

    /**
     * Read-only property holding the UUID of the transaction.
     */
    val uuid: String,

    /**
     * Read-only property holding the currency of the transaction.
     */
    val currency: String? = null,

    /**
     * Read-only property holding sealed state of account
     */
    val sealed: Boolean = false,

    /**
     * Read-only property holding the payee name.
     */
    val payeeName: String? = null,

    /**
     * Read-only property holding the category icon.
     */
    val categoryIcon: String? = null,

    /**
     * Read-only property holding the payment method label
     */
    val methodLabel: String? = null,

    /**
     * Read-only property holding the account label
     */
    val accountLabel: String? = null,

    /**
     * Read-only property holding information if account is part of portfolio feature
     */
    val portfolioRole: Int = PORTFOLIO_NONE,

    /**
     * Read-only property holding type of category
     */
    val type: Byte = FLAG_NEUTRAL,
    val comment2: String? = null,
    val comment3: String? = null
) {

    val isTransfer: Boolean = transferAccountId != null

    val isSplit: Boolean = categoryId == SPLIT_CATID

    val isSplitPart: Boolean = parentId != null

    companion object {

        val projection = arrayOf(
            KEY_ROWID,
            KEY_COMMENT,
            KEY_COMMENT_2,
            KEY_COMMENT_3,
            KEY_DATE,
            KEY_VALUE_DATE,
            KEY_AMOUNT,
            KEY_CATID,
            KEY_ACCOUNTID,
            KEY_PAYEEID,
            KEY_TRANSFER_PEER,
            KEY_TRANSFER_ACCOUNT,
            KEY_METHODID,
            KEY_PARENTID,
            KEY_CR_STATUS,
            KEY_REFERENCE_NUMBER,
            KEY_ORIGINAL_AMOUNT,
            KEY_ORIGINAL_CURRENCY,
            KEY_DEBT_ID,
            KEY_PATH,
            KEY_TAGLIST,
            KEY_UUID,
            KEY_EQUIVALENT_AMOUNT,
            KEY_CURRENCY,
            KEY_SEALED,
            KEY_PAYEE_NAME,
            KEY_STATUS,
            KEY_ICON,
            KEY_METHOD_LABEL,
            KEY_TYPE
        )

        val projectionExtended = projection + arrayOf(KEY_ACCOUNT_LABEL, KEY_IS_PORTFOLIO)

        /**
         * Creates a Transaction object from the current row of a Cursor.
         * Assumes the cursor is already positioned at the correct row.
         */
        fun fromCursor(cursor: Cursor) = with(cursor) {
            Transaction(
                id = getLong(KEY_ROWID),
                comment = getStringOrNull(KEY_COMMENT),
                comment2 = getStringOrNull(KEY_COMMENT_2),
                comment3 = getStringOrNull(KEY_COMMENT_3),
                date = getLong(KEY_DATE),
                valueDate = getLong(KEY_VALUE_DATE),
                amount = getLong(KEY_AMOUNT),
                categoryId = getLongOrNull(KEY_CATID),
                accountId = getLong(KEY_ACCOUNTID),
                payeeId = getLongOrNull(KEY_PAYEEID),
                transferPeerId = getLongOrNull(KEY_TRANSFER_PEER),
                transferAccountId = getLongOrNull(KEY_TRANSFER_ACCOUNT),
                methodId = getLongOrNull(KEY_METHODID),
                parentId = getLongOrNull(KEY_PARENTID),
                crStatus = CrStatus.valueOf(getString(KEY_CR_STATUS)),
                referenceNumber = getStringOrNull(KEY_REFERENCE_NUMBER),
                originalAmount = getLongOrNull(KEY_ORIGINAL_AMOUNT),
                originalCurrency = getStringOrNull(KEY_ORIGINAL_CURRENCY),
                debtId = getLongOrNull(KEY_DEBT_ID),
                categoryPath = getStringOrNull(KEY_PATH),
                tagList = splitStringList(KEY_TAGLIST).map { it.toLong() },
                uuid = getString(KEY_UUID),
                equivalentAmount = getLongOrNull(KEY_EQUIVALENT_AMOUNT),
                currency = getStringOrNull(KEY_CURRENCY),
                sealed = getBoolean(KEY_SEALED),
                payeeName = getStringOrNull(KEY_PAYEE_NAME),
                status = getInt(KEY_STATUS),
                categoryIcon = getStringOrNull(KEY_ICON),
                methodLabel = getStringOrNull(KEY_METHOD_LABEL),
                accountLabel = getStringIfExists(KEY_ACCOUNT_LABEL),
                portfolioRole = getIntIfExistsOr0(KEY_IS_PORTFOLIO),
                type = getIntIfExists(KEY_TYPE)?.toByte() ?: FLAG_NEUTRAL
            )
        }
    }
}
