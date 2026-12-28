package com.maxaseel.mybudgetpro.db2.entities

import android.database.Cursor
import com.maxaseel.mybudgetpro.db2.FLAG_NEUTRAL
import com.maxaseel.mybudgetpro.dialog.ConfirmationDialogFragment.Companion.KEY_ICON
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_CATID
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DEBT_ID
import com.maxaseel.mybudgetpro.provider.KEY_DEFAULT_ACTION
import com.maxaseel.mybudgetpro.provider.KEY_DYNAMIC
import com.maxaseel.mybudgetpro.provider.KEY_HAS_SEALED_ACCOUNT
import com.maxaseel.mybudgetpro.provider.KEY_HAS_SEALED_DEBT
import com.maxaseel.mybudgetpro.provider.KEY_METHODID
import com.maxaseel.mybudgetpro.provider.KEY_METHOD_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ORIGINAL_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_ORIGINAL_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PATH
import com.maxaseel.mybudgetpro.provider.KEY_PAYEEID
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_PLANID
import com.maxaseel.mybudgetpro.provider.KEY_PLAN_EXECUTION
import com.maxaseel.mybudgetpro.provider.KEY_PLAN_EXECUTION_ADVANCE
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.KEY_TITLE
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_ACCOUNT
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_ACCOUNT_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.provider.getBoolean
import com.maxaseel.mybudgetpro.provider.getEnum
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getIntIfExists
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getLongOrNull
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringOrNull
import com.maxaseel.mybudgetpro.util.TextUtils.joinEnum

/**
 * A standalone data class representing a record in the `templates` table.
 * It is a blueprint for creating future transactions, transfers, or splits.
 */
data class Template(
    val title: String,
    val accountId: Long,
    val id: Long = 0,
    val amount: Long = 0L,
    val comment: String? = null,
    val categoryId: Long? = null,
    val payeeId: Long? = null,
    val methodId: Long? = null,
    val transferAccountId: Long? = null, // For TRANSFER type
    val uuid: String,
    val parentId: Long? = null, // For SPLIT children
    val planId: Long? = null,
    val planExecutionAutomatic: Boolean = false,
    val planExecutionAdvance: Int = 0,
    val defaultAction: Action = Action.SAVE,
    val originalAmount: Long? = null,
    val originalCurrency: String? = null,
    val debtId: Long? = null,
    val dynamic: Boolean = false,
    /** Read-only property holding the full category path, populated from a provider query. */
    val categoryPath: String? = null,
    val categoryIcon: String? = null,
    val sealed: Boolean = false,
    val currency: String? = null,
    val payeeName: String? = null,
    val methodLabel: String? = null,
    val transferAccountCurrency: String? = null,
    /** the list of linked tag ids. not loaded from DB, but populated from TransactionEditData for storage*/
    val tagList: List<Long> = emptyList(),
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

    fun instantiate(uuid: String) = Transaction(
        accountId = accountId,
        amount = amount,
        transferAccountId = transferAccountId,
        originalAmount = originalAmount,
        originalCurrency = originalCurrency,
        methodId = methodId,
        categoryId = categoryId,
        categoryIcon = categoryIcon,
        debtId = debtId,
        comment = comment,
        comment2 = comment2,
        comment3 = comment3,
        payeeId = payeeId,
        categoryPath = categoryPath,
        currency = currency,
        payeeName = payeeName,
        methodLabel = methodLabel,
        uuid = uuid,
        tagList = tagList,
        type = type
    )

    companion object {
        fun deriveFrom(transaction: Transaction, title: String, uuid: String) = with(transaction) {
            Template(
                title = title,
                amount = amount,
                accountId = accountId,
                comment = comment,
                comment2 = comment2,
                comment3 = comment3,
                categoryId = categoryId,
                categoryIcon = categoryIcon,
                categoryPath = categoryPath,
                payeeId = payeeId,
                payeeName = payeeName,
                methodId = methodId,
                methodLabel = methodLabel,
                transferAccountId = transferAccountId,
                currency = currency,
                tagList = transaction.tagList,
                debtId = debtId,
                uuid = uuid
            )
        }

        fun fromCursor(cursor: Cursor) = with(cursor) {
            Template(
                id = getLong(KEY_ROWID),
                title = getString(KEY_TITLE),
                amount = getLong(KEY_AMOUNT),
                accountId = getLong(KEY_ACCOUNTID),
                comment = getString(KEY_COMMENT),
                comment2 = getStringOrNull(KEY_COMMENT_2),
                comment3 = getStringOrNull(KEY_COMMENT_3),
                categoryId = getLongOrNull(KEY_CATID),
                payeeId = getLongOrNull(KEY_PAYEEID),
                methodId = getLongOrNull(KEY_METHODID),
                methodLabel = getStringOrNull(KEY_METHOD_LABEL),
                transferAccountId = getLongOrNull(KEY_TRANSFER_ACCOUNT),
                uuid = getString(KEY_UUID),
                parentId = getLongOrNull(KEY_PARENTID),
                planId = getLongOrNull(KEY_PLANID),
                planExecutionAutomatic = getInt(KEY_PLAN_EXECUTION) > 0,
                planExecutionAdvance = getInt(KEY_PLAN_EXECUTION_ADVANCE),
                defaultAction = getEnum(KEY_DEFAULT_ACTION, Action.EDIT),
                originalAmount = getLongOrNull(KEY_ORIGINAL_AMOUNT),
                originalCurrency = getStringOrNull(KEY_ORIGINAL_CURRENCY),
                debtId = getLongOrNull(KEY_DEBT_ID),
                dynamic = getBoolean(KEY_DYNAMIC),
                categoryPath = getStringOrNull(KEY_PATH),
                categoryIcon = getStringOrNull(KEY_ICON),
                sealed = getBoolean(KEY_HAS_SEALED_ACCOUNT) || getBoolean(KEY_HAS_SEALED_DEBT),
                currency = getStringOrNull(KEY_CURRENCY),
                payeeName = getStringOrNull(KEY_PAYEE_NAME),
                transferAccountCurrency = getStringOrNull(KEY_TRANSFER_ACCOUNT_CURRENCY),
                type = getIntIfExists(KEY_TYPE)?.toByte() ?: FLAG_NEUTRAL
            )
        }
    }

    /**
     * Defines the default action to perform when a template is selected.
     * Based on the table's CHECK constraint.
     */
    enum class Action {
        SAVE,
        EDIT;

        companion object {
            @JvmField
            val JOIN: String = joinEnum<Action>()
        }
    }
}
