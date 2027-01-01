package com.maxaseel.mybudgetpro.provider

import android.content.ContentUris
import android.content.ContentValues
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.requireParty
import com.maxaseel.mybudgetpro.provider.filter.FtsCriterion
import com.maxaseel.mybudgetpro.provider.filter.CommentCriterion
import org.totschnig.shared_test.CursorSubject.Companion.useAndAssert

@RunWith(RobolectricTestRunner::class)
class FtsDatabaseTest : BaseTestWithRepository() {

    private var testAccountId: Long = 0

    private val db: SupportSQLiteDatabase
        get() = (
            contentResolver.acquireContentProviderClient(
                TransactionProvider.AUTHORITY
            )!!.localContentProvider as TransactionProvider
            ).openHelperForTest.writableDatabase

    fun setup() {
        testAccountId = insertAccount("Wallet")
    }

    @Test
    fun testUpgradeTo192PopulatesFtsFromExistingData() {
        setup()
        val parentCatId = writeCategory("Shopping")
        val childCatId = writeCategory("Clothes", parentId = parentCatId)
        val payeeId = contentResolver.requireParty("Target")

        val tx = repository.insertTransaction(
            testAccountId,
            -8900,
            categoryId = childCatId,
            payeeId = payeeId,
            comment = "Winter jacket",
            referenceNumber = "REF-99"
        )

        val database = db

        // Clear transactions_fts table to simulate pre-migration state
        database.execSQL("DELETE FROM $TABLE_TRANSACTIONS_FTS")

        // Execute upgradeTo192() migration
        with(TransactionDatabase(application, prefHandler)) {
            database.upgradeTo192()
        }

        // Verify transactions_fts was populated correctly
        database.query(
            "SELECT rowid, comment, payee, category, ref FROM $TABLE_TRANSACTIONS_FTS WHERE rowid = ?",
            arrayOf(tx.id.toString())
        ).use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getLong(cursor.getColumnIndexOrThrow("rowid"))).isEqualTo(tx.id)
            assertThat(
                cursor.getString(cursor.getColumnIndexOrThrow("comment"))
            ).isEqualTo("Winter jacket")
            assertThat(cursor.getString(cursor.getColumnIndexOrThrow("payee"))).isEqualTo("Target")
            assertThat(
                cursor.getString(cursor.getColumnIndexOrThrow("category"))
            ).isEqualTo("Clothes Shopping")
            assertThat(cursor.getString(cursor.getColumnIndexOrThrow("ref"))).isEqualTo("REF-99")
        }
    }

    @Test
    fun testFtsQueryMatchesComment() {
        setup()
        val txId =
            repository.insertTransaction(testAccountId, -500, comment = "Grocery shopping").id
        repository.insertTransaction(testAccountId, -200, comment = "Movie tickets")

        val criterion = FtsCriterion("Grocery")
        contentResolver.query(
            TransactionProvider.TRANSACTIONS_URI,
            arrayOf(KEY_ROWID),
            criterion.getSelectionForParents("transactions_extended"),
            criterion.getSelectionArgs(false),
            null
        ).useAndAssert {
            hasCount(1)
            movesToFirst()
            hasLong(KEY_ROWID, txId)
        }
    }

    @Test
    fun additionalNotesAreStoredAndSearchIndexTracksUpdates() {
        setup()
        val txId = repository.insertTransaction(testAccountId, -500, comment = "Original").id
        val uri = ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, txId)
        contentResolver.update(uri, ContentValues().apply {
            put(KEY_COMMENT_2, "ملاحظة ثانية")
            put(KEY_COMMENT_3, "hiddenword")
        }, null, null)
        contentResolver.query(uri, arrayOf(KEY_COMMENT, KEY_COMMENT_2, KEY_COMMENT_3), null, null, null)
            .useAndAssert {
                movesToFirst()
                hasString(KEY_COMMENT, "Original")
                hasString(KEY_COMMENT_2, "ملاحظة ثانية")
                hasString(KEY_COMMENT_3, "hiddenword")
            }
        fun countMatches(term: String): Int {
            val criterion = FtsCriterion(term)
            return contentResolver.query(
                TransactionProvider.TRANSACTIONS_URI, arrayOf(KEY_ROWID),
                criterion.getSelectionForParents("transactions_extended"),
                criterion.getSelectionArgs(false), null
            )!!.use { it.count }
        }
        assertThat(countMatches("hiddenword")).isEqualTo(1)
        val commentCriterion = CommentCriterion("hiddenword")
        contentResolver.query(
            TransactionProvider.TRANSACTIONS_URI, arrayOf(KEY_ROWID),
            commentCriterion.getSelectionForParents("transactions_extended"),
            commentCriterion.getSelectionArgs(false), null
        ).useAndAssert { hasCount(1); movesToFirst(); hasLong(KEY_ROWID, txId) }
        contentResolver.update(uri, ContentValues().apply { putNull(KEY_COMMENT_3) }, null, null)
        assertThat(countMatches("hiddenword")).isEqualTo(0)
    }

    @Test
    fun upgradeFrom194AddsImportHistoryWithoutChangingTransactions() {
        setup()
        val txId = repository.insertTransaction(testAccountId, -1200, comment = "keep this").id
        val database = db
        database.execSQL("DROP TABLE csv_import_items")
        database.execSQL("DROP TABLE csv_import_batches")
        TransactionDatabase(application, prefHandler).onUpgrade(database, 194, 195)
        database.query("SELECT comment FROM transactions WHERE _id = $txId").useAndAssert {
            movesToFirst()
            hasString(KEY_COMMENT, "keep this")
        }
        database.execSQL("INSERT INTO csv_import_batches (file_name, imported_at, imported_count, skipped_count) VALUES ('test.csv', 1, 0, 0)")
        database.query("SELECT count(*) FROM csv_import_batches").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getInt(0)).isEqualTo(1)
        }
    }

    @Test
    fun upgradeFrom193PreservesTransactionsAndEnablesNewFields() {
        setup()
        val txId = repository.insertTransaction(testAccountId, -1200, comment = "legacy note").id
        val database = db
        val triggers = database.query(
            "SELECT name FROM sqlite_master WHERE type = 'trigger' AND sql LIKE '%comment_2%'"
        ).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }
        triggers.forEach { database.execSQL("DROP TRIGGER IF EXISTS \"$it\"") }
        listOf(TABLE_TRANSACTIONS, TABLE_TEMPLATES, TABLE_CHANGES).forEach { table ->
            database.execSQL("ALTER TABLE $table DROP COLUMN $KEY_COMMENT_2")
            database.execSQL("ALTER TABLE $table DROP COLUMN $KEY_COMMENT_3")
        }
        with(TransactionDatabase(application, prefHandler)) {
            database.createOrRefreshFts()
            onUpgrade(database, 193, 194)
        }
        database.query("SELECT $KEY_COMMENT, $KEY_COMMENT_2, $KEY_COMMENT_3 FROM $TABLE_TRANSACTIONS WHERE $KEY_ROWID = $txId")
            .useAndAssert {
                movesToFirst()
                hasString(KEY_COMMENT, "legacy note")
            }
        val uri = ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, txId)
        contentResolver.update(uri, ContentValues().apply { put(KEY_COMMENT_2, "afterupgrade") }, null, null)
        val criterion = FtsCriterion("afterupgrade")
        contentResolver.query(TransactionProvider.TRANSACTIONS_URI, arrayOf(KEY_ROWID),
            criterion.getSelectionForParents("transactions_extended"), criterion.getSelectionArgs(false), null)
            .useAndAssert { hasCount(1); movesToFirst(); hasLong(KEY_ROWID, txId) }
        listOf(TABLE_TRANSACTIONS, TABLE_TEMPLATES, TABLE_CHANGES).forEach { table ->
            val names = database.query("PRAGMA table_info($table)").use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                buildList { while (cursor.moveToNext()) add(cursor.getString(nameIndex)) }
            }
            assertThat(names).containsAtLeast(KEY_COMMENT_2, KEY_COMMENT_3)
        }
    }

    @Test
    fun initialAndIncrementalSyncChangesIncludeAdditionalNotes() {
        val account = insertAccount("Sync notes", syncAccountName = "DEBUG")
        val transaction = repository.insertTransaction(account, -100, comment = "first")
        val uri = ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, transaction.id)
        contentResolver.update(uri, ContentValues().apply {
            put(KEY_COMMENT_2, "second")
            put(KEY_COMMENT_3, "third")
        }, null, null)
        contentResolver.update(
            TransactionProvider.CHANGES_URI.buildUpon()
                .appendQueryParameter(KEY_ACCOUNTID, account.toString())
                .appendBooleanQueryParameter(TransactionProvider.QUERY_PARAMETER_INIT).build(),
            ContentValues(), null, null
        )
        fun lastChange(): Pair<String?, String?> = db.query(
            "SELECT $KEY_COMMENT_2, $KEY_COMMENT_3 FROM $TABLE_CHANGES WHERE $KEY_UUID = ? ORDER BY rowid DESC LIMIT 1",
            arrayOf(transaction.data.uuid)
        ).use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            cursor.getString(0) to cursor.getString(1)
        }
        assertThat(lastChange()).isEqualTo("second" to "third")
        contentResolver.update(uri, ContentValues().apply {
            putNull(KEY_COMMENT_2)
            put(KEY_COMMENT_3, "changed")
        }, null, null)
        assertThat(lastChange()).isEqualTo("" to "changed")
    }

    @Test
    fun testFtsQueryMatchesPayee() {
        setup()
        val payeeId = contentResolver.requireParty("Starbucks")
        val txId = repository.insertTransaction(testAccountId, -450, payeeId = payeeId).id

        val criterion = FtsCriterion("Starbucks")
        contentResolver.query(
            TransactionProvider.TRANSACTIONS_URI,
            arrayOf(KEY_ROWID),
            criterion.getSelectionForParents("transactions_extended"),
            criterion.getSelectionArgs(false),
            null
        ).useAndAssert {
            hasCount(1)
            movesToFirst()
            hasLong(KEY_ROWID, txId)
        }
    }

    @Test
    fun testFtsQueryMatchesCategoryPath() {
        setup()
        val parentCatId = writeCategory("Food & Dining")
        val childCatId = writeCategory("Groceries", parentId = parentCatId)
        val txId = repository.insertTransaction(testAccountId, -1200, categoryId = childCatId).id

        // Searching for parent category label "Food" matches subcategory transaction
        val criterion = FtsCriterion("Food")
        contentResolver.query(
            TransactionProvider.TRANSACTIONS_URI,
            arrayOf(KEY_ROWID),
            criterion.getSelectionForParents("transactions_extended"),
            criterion.getSelectionArgs(false),
            null
        ).useAndAssert {
            hasCount(1)
            movesToFirst()
            hasLong(KEY_ROWID, txId)
        }
    }

    @Test
    fun testFtsQueryUpdatesWhenCategoryRenamed() {
        setup()
        val parentCatId = writeCategory("Food & Dining")
        val childCatId = writeCategory("Groceries", parentId = parentCatId)
        val txId = repository.insertTransaction(testAccountId, -1200, categoryId = childCatId).id

        // Update parent category label
        contentResolver.update(
            ContentUris.withAppendedId(TransactionProvider.CATEGORIES_URI, parentCatId),
            ContentValues().apply { put(KEY_LABEL, "Supermarket & Eats") },
            null,
            null
        )

        // Searching for renamed parent category label "Supermarket" matches subcategory transaction
        val criterion = FtsCriterion("Supermarket")
        contentResolver.query(
            TransactionProvider.TRANSACTIONS_URI,
            arrayOf(KEY_ROWID),
            criterion.getSelectionForParents("transactions_extended"),
            criterion.getSelectionArgs(false),
            null
        ).useAndAssert {
            hasCount(1)
            movesToFirst()
            hasLong(KEY_ROWID, txId)
        }
    }

    @Test
    fun testFtsQueryNonAsciiUmlauts() {
        setup()
        val txId = repository.insertTransaction(
            testAccountId,
            -3500,
            comment = "Ausflug in Österreich"
        )
            .id

        val criterion = FtsCriterion("Österreich")
        contentResolver.query(
            TransactionProvider.TRANSACTIONS_URI,
            arrayOf(KEY_ROWID),
            criterion.getSelectionForParents("transactions_extended"),
            criterion.getSelectionArgs(false),
            null
        ).useAndAssert {
            hasCount(1)
            movesToFirst()
            hasLong(KEY_ROWID, txId)
        }
    }

    @Test
    fun testFtsQueryStandaloneNegation() {
        setup()
        repository.insertTransaction(testAccountId, -300, comment = "coffee")
        val txId2 = repository.insertTransaction(testAccountId, -400, comment = "tea").id

        val criterion = FtsCriterion("-coffee")
        contentResolver.query(
            TransactionProvider.TRANSACTIONS_URI,
            arrayOf(KEY_ROWID),
            criterion.getSelectionForParents("transactions_extended"),
            criterion.getSelectionArgs(false),
            null
        ).useAndAssert {
            hasCount(1)
            movesToFirst()
            hasLong(KEY_ROWID, txId2)
        }
    }

    @Test
    fun testFtsQueryColumnDirectives() {
        setup()
        val payeeId = contentResolver.requireParty("Walmart")
        val txId = repository.insertTransaction(
            testAccountId,
            -1500,
            payeeId = payeeId,
            comment = "tea"
        ).id

        val criterion = FtsCriterion("payee:walmart comment:tea")
        contentResolver.query(
            TransactionProvider.TRANSACTIONS_URI,
            arrayOf(KEY_ROWID),
            criterion.getSelectionForParents("transactions_extended"),
            criterion.getSelectionArgs(false),
            null
        ).useAndAssert {
            hasCount(1)
            movesToFirst()
            hasLong(KEY_ROWID, txId)
        }
    }
}
