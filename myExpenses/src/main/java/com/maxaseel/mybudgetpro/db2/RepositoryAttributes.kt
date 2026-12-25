package com.maxaseel.mybudgetpro.db2

import android.annotation.SuppressLint
import android.content.ContentProviderOperation
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.EnumSet
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_ATTRIBUTE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_CONTEXT
import com.maxaseel.mybudgetpro.provider.KEY_TRANSACTIONID
import com.maxaseel.mybudgetpro.provider.KEY_VALUE
import com.maxaseel.mybudgetpro.provider.TABLE_ATTRIBUTES
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.TransactionProvider.ACCOUNTS_ATTRIBUTES_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.TRANSACTIONS_ATTRIBUTES_URI
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.insert
import com.maxaseel.mybudgetpro.provider.useAndMapToList

interface Attribute {
    val name: String
    val context: String
    val userVisible: Boolean

    companion object {
        fun from(cursor: Cursor): Pair<Attribute, String> {
            val attribute = cursor.getString(KEY_ATTRIBUTE_NAME)
            return when (val context = cursor.getString(KEY_CONTEXT)) {
                FinTsAttribute.CONTEXT -> FinTsAttribute.valueOf(attribute)
                BankingAttribute.CONTEXT -> BankingAttribute.valueOf(attribute)
                else -> throw IllegalStateException("Unknown context $context")
            } to cursor.getString(KEY_VALUE)
        }

        fun <E> initDatabase(
            db: SupportSQLiteDatabase,
            attributeClass: Class<E>
        ) where E : Enum<E>, E : Attribute {
            initDatabaseInternal(
                db,
                attributeClass,
                TABLE_ATTRIBUTES,
                KEY_ATTRIBUTE_NAME,
                KEY_CONTEXT
            )
        }

        fun <E> initDatabaseInternal(
            db: SupportSQLiteDatabase,
            attributeClass: Class<E>,
            table: String,
            keyName: String,
            keyContext: String
        ) where E : Enum<E>, E : Attribute {
            EnumSet.allOf(attributeClass).forEach {
                db.insert(
                    table,
                    ContentValues().apply {
                        put(keyName, it.name)
                        put(keyContext, it.context)
                    }
                )
            }
        }
    }
}

/**
 * see VerwendungszweckUtil.Tag
 */
enum class FinTsAttribute(override val userVisible: Boolean = true) : Attribute {
    EREF,
    KREF,
    MREF,
    CRED,
    DBET,
    SALDO,
    CHECKSUM(false)
    ;

    companion object {
        const val CONTEXT = "FinTS"
    }

    override val context: String
        get() = CONTEXT
}

enum class BankingAttribute : Attribute {
    NAME,
    BLZ,
    IBAN,
    BIC,
    NUMBER,
    SUBNUMBER,
    LAST_SYCNED_WITH_BANK,
    GESCHAEFTS_VORFALL;

    companion object {
        const val CONTEXT = "Banking"
    }

    override val userVisible = true
    override val context: String
        get() = CONTEXT
}

fun Repository.saveTransactionAttributes(
    transactionId: Long,
    attributes: Map<out Attribute, String>
) {
    saveAttributes(TRANSACTIONS_ATTRIBUTES_URI, KEY_TRANSACTIONID, transactionId, attributes)
}

fun Repository.saveAccountAttributes(accountId: Long, attributes: Map<out Attribute, String>) {
    saveAttributes(ACCOUNTS_ATTRIBUTES_URI, KEY_ACCOUNTID, accountId, attributes)
}

private fun Repository.saveAttributes(
    uri: Uri,
    linkColumn: String,
    rowId: Long,
    attributes: Map<out Attribute, String>
) {
    val ops = ArrayList<ContentProviderOperation>()
    attributes.forEach {
        ops.add(
            ContentProviderOperation.newInsert(uri)
                .withValue(linkColumn, rowId)
                .withValue(KEY_ATTRIBUTE_NAME, it.key.name)
                .withValue(KEY_CONTEXT, it.key.context)
                .withValue(KEY_VALUE, it.value)
                .build()
        )
    }
    contentResolver.applyBatch(TransactionProvider.AUTHORITY, ops)
}

@SuppressLint("Recycle")
fun Repository.loadAttributes(
    transactionId: Long
): List<Pair<Attribute, String>> = contentResolver.query(
    TRANSACTIONS_ATTRIBUTES_URI,
    null,
    "$KEY_TRANSACTIONID = ?",
    arrayOf(transactionId.toString()),
    null
)?.useAndMapToList { Attribute.from(it) } ?: emptyList()
