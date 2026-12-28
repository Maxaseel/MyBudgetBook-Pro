package com.maxaseel.mybudgetpro.sync

import android.content.ContentProviderOperation
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.provider.SyncHandler
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.sync.json.TagInfo
import com.maxaseel.mybudgetpro.sync.json.TransactionChange

@RunWith(RobolectricTestRunner::class)
class SyncAdapterWriteToDbTest: BaseTestWithRepository() {
    private lateinit var syncDelegate: SyncHandler
    private lateinit var ops: ArrayList<ContentProviderOperation>

    @Before
    fun setup() {
        ops = ArrayList()
    }

    private fun setupSync() {
        syncDelegate = SyncHandler(0, currencyContext["EUR"], 1, repository, currencyContext)
    }

    private fun setupSyncWithFakeResolver() {
        syncDelegate = SyncHandler(0, currencyContext["EUR"], 1, repository, currencyContext) { _, _ -> 1 }
    }

    @Test
    fun createdChangeShouldBeCollectedAsInsertOperation() {
        setupSync()
        val change = TransactionChange(
            type = TransactionChange.Type.created,
            uuid = "any",
            timeStamp = TransactionChange.currentTimStamp,
            amount = 123L
        )
        val ops = syncDelegate.collectOperations(change)
        assertThat(ops).hasSize(1)
        assertThat(ops[0].isInsert).isTrue()
    }

    @Test
    fun createChangeWithTag() {
        setupSync()
        val change = TransactionChange(
            type = TransactionChange.Type.created,
            uuid = "any",
            timeStamp = TransactionChange.currentTimStamp,
            amount = 123L,
            tagsV2 = setOf(TagInfo("tag"))
        )
        val ops = syncDelegate.collectOperations(change)
        assertThat(ops).hasSize(2)
        assertThat(ops[0].isInsert).isTrue()
        assertThat(ops[1].uri.path).isEqualTo("/transactions/tags")
        assertThat(ops[1].isInsert).isTrue()
    }

    @Test
    fun deletedChangeShouldBeCollectedAsDeleteOperation() {
        setupSyncWithFakeResolver()
        val change = TransactionChange(
            type = TransactionChange.Type.deleted,
            uuid = "any",
            timeStamp = TransactionChange.currentTimStamp
        )
        val ops = syncDelegate.collectOperations(change)
        assertThat(ops).hasSize(1)
        assertThat(ops[0].isDelete).isTrue()
    }

    @Test
    fun syncCreatesUpdatesAndClearsAdditionalNotes() {
        val account = insertAccount("Sync extra notes")
        val handler = SyncHandler(account, currencyContext["EUR"], 1, repository, currencyContext)
        val change = TransactionChange(type = TransactionChange.Type.created, uuid = "notes-sync-test",
            timeStamp = TransactionChange.currentTimStamp, amount = -123L,
            comment2 = "second", comment3 = "third")
        contentResolver.applyBatch(TransactionProvider.AUTHORITY, handler.collectOperations(change))
        fun notes(): Pair<String?, String?> = contentResolver.query(
            TransactionProvider.TRANSACTIONS_URI, arrayOf(KEY_COMMENT_2, KEY_COMMENT_3),
            "$KEY_UUID = ?", arrayOf(change.uuid), null
        )!!.use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            cursor.getString(0) to cursor.getString(1)
        }
        assertThat(notes()).isEqualTo("second" to "third")
        contentResolver.applyBatch(TransactionProvider.AUTHORITY, handler.collectOperations(
            change.copy(type = TransactionChange.Type.updated, amount = null, comment2 = "", comment3 = "new third")
        ))
        assertThat(notes()).isEqualTo(null to "new third")
    }
}
