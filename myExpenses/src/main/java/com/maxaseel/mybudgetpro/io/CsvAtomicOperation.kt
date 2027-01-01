package com.maxaseel.mybudgetpro.io

import android.content.ContentResolver
import androidx.sqlite.db.SupportSQLiteDatabase
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Provider calls and SQLite transaction must remain on the same thread, even across suspension. */
internal suspend fun <T> ContentResolver.csvAtomicOperation(
    block: suspend (SupportSQLiteDatabase) -> T
): T {
    val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    try {
        return withContext(dispatcher) {
            val client = requireNotNull(acquireContentProviderClient(TransactionProvider.AUTHORITY))
            try {
                val provider = client.localContentProvider as? TransactionProvider
                    ?: error("CSV import requires a local transaction provider")
                val db = provider.helper.writableDatabase
                db.beginTransaction()
                try {
                    val result = block(db)
                    currentCoroutineContext().ensureActive()
                    db.setTransactionSuccessful()
                    result
                } finally {
                    db.endTransaction()
                }
            } finally {
                client.close()
            }
        }
    } finally {
        dispatcher.close()
    }
}
