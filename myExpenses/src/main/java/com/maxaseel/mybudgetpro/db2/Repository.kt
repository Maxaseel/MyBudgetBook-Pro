package com.maxaseel.mybudgetpro.db2

import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import androidx.core.database.getLongOrNull
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import javax.inject.Inject
import javax.inject.Singleton
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNT_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_CATID
import com.maxaseel.mybudgetpro.provider.KEY_COLOR
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DESCRIPTION
import com.maxaseel.mybudgetpro.provider.KEY_END
import com.maxaseel.mybudgetpro.provider.KEY_GROUPING
import com.maxaseel.mybudgetpro.provider.KEY_IS_DEFAULT
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_START
import com.maxaseel.mybudgetpro.provider.KEY_SYNC_ACCOUNT_NAME
import com.maxaseel.mybudgetpro.provider.KEY_TITLE
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.PlannerUtils
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.TransactionProvider.AUTOFILL_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.DEBTS_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.QUERY_PARAMETER_CALLER_IS_IN_BULK
import com.maxaseel.mybudgetpro.provider.TransactionProvider.QUERY_PARAMETER_MARK_VOID
import com.maxaseel.mybudgetpro.provider.TransactionProvider.TRANSACTIONS_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.TRANSACTION_ATTACHMENT_SINGLE_URI
import com.maxaseel.mybudgetpro.provider.appendBooleanQueryParameter
import com.maxaseel.mybudgetpro.provider.getBoolean
import com.maxaseel.mybudgetpro.provider.getEnum
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringOrNull
import com.maxaseel.mybudgetpro.viewmodel.data.Budget
import com.maxaseel.mybudgetpro.viewmodel.data.Debt

@Singleton
open class Repository @Inject constructor(
    val context: Context,
    val currencyContext: CurrencyContext,
    val prefHandler: PrefHandler,
    val dataStore: DataStore<Preferences>,
    val plannerUtils: PlannerUtils
) {
    companion object {
        const val UUID_SEPARATOR = ":"
        const val RECORD_SEPARATOR = ''
    }

    val contentResolver: ContentResolver = context.contentResolver

    fun bulkStart() {
        contentResolver.call(TRANSACTIONS_URI, TransactionProvider.METHOD_BULK_START, null, null)
    }

    fun bulkEnd() {
        contentResolver.call(TRANSACTIONS_URI, TransactionProvider.METHOD_BULK_END, null, null)
    }

    // Payee

    fun autoFill(payeeId: Long): AutoFillInfo? = contentResolver.query(
        ContentUris.withAppendedId(AUTOFILL_URI, payeeId),
        arrayOf(KEY_CATID),
        null,
        null,
        null
    )?.use { cursor ->
        cursor.takeIf { it.moveToFirst() }?.let {
            it.getLongOrNull(0)?.let { categoryId -> AutoFillInfo(categoryId) }
        }
    }

    // Transaction
    fun getUuidForTransaction(transactionId: Long) =
        contentResolver.query(
            ContentUris.withAppendedId(TRANSACTIONS_URI, transactionId),
            arrayOf(KEY_UUID),
            null,
            null,
            null
        )?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    fun saveDebt(debt: Debt): Long = if (debt.id == 0L) {
        contentResolver.insert(DEBTS_URI, debt.toContentValues())!!.let {
            ContentUris.parseId(it)
        }
    } else {
        contentResolver.update(
            ContentUris.withAppendedId(DEBTS_URI, debt.id),
            debt.toContentValues(),
            null,
            null
        )
        debt.id
    }

    fun deleteTransaction(id: Long, markAsVoid: Boolean = false, inBulk: Boolean = false): Boolean {
        val ops = ArrayList<ContentProviderOperation>()
        if (!markAsVoid) {
            loadAttachmentIds(id).forEach {
                ops.add(
                    ContentProviderOperation.newDelete(TRANSACTION_ATTACHMENT_SINGLE_URI(id, it))
                        .build()
                )
            }
        }
        ops.add(
            ContentProviderOperation.newDelete(
                ContentUris.withAppendedId(TRANSACTIONS_URI, id).buildUpon().apply {
                    if (markAsVoid) appendBooleanQueryParameter(QUERY_PARAMETER_MARK_VOID)
                    if (inBulk) appendBooleanQueryParameter(QUERY_PARAMETER_CALLER_IS_IN_BULK)
                }.build()
            ).build()
        )
        val result = contentResolver.applyBatch(TransactionProvider.AUTHORITY, ops)
        return result.size == ops.size && result.last().count!! > 0
    }

    fun count(uri: Uri, selection: String? = null, selectionArgs: Array<String>? = null) =
        contentResolver.query(uri, arrayOf("count(*)"), selection, selectionArgs, null, null)
            ?.use {
                it.moveToFirst()
                it.getInt(0)
            } ?: 0

    /**
     * @return the number of transactions that have been created since creation of the db based on sqllite sequence
     */
    open fun getSequenceCount() = contentResolver.query(
        TransactionProvider.SQLITE_SEQUENCE_TRANSACTIONS_URI,
        null,
        null,
        null,
        null
    )?.use {
        if (it.moveToFirst()) it.getLong(0) else null
    } ?: 0L

    val budgetCreatorFunction: (Cursor) -> Budget = { cursor ->
        with(cursor) {
            val grouping = getEnum(KEY_GROUPING, Grouping.NONE)
            Budget(
                id = getLong(KEY_ROWID),
                accountId = getLong(KEY_ACCOUNTID),
                title = getString(KEY_TITLE),
                description = getString(KEY_DESCRIPTION),
                currency = getString(KEY_CURRENCY),
                grouping = grouping,
                color = getInt(KEY_COLOR),
                start = if (grouping == Grouping.NONE) getString(KEY_START) else null,
                end = if (grouping == Grouping.NONE) getString(KEY_END) else null,
                accountName = getStringOrNull(KEY_ACCOUNT_LABEL),
                default = getBoolean(KEY_IS_DEFAULT),
                uuid = getString(KEY_UUID),
                syncAccountName = getStringOrNull(KEY_SYNC_ACCOUNT_NAME)
            )
        }
    }
}

@JvmInline
value class AutoFillInfo(val categoryId: Long)
