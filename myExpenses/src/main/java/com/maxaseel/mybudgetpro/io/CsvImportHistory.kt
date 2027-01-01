package com.maxaseel.mybudgetpro.io

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject

/** Stored in the app database so history follows backups and restores. */
internal object CsvImportHistory {
    const val CREATE_BATCH = """CREATE TABLE csv_import_batches (
        _id INTEGER PRIMARY KEY AUTOINCREMENT,
        file_name TEXT NOT NULL,
        imported_at INTEGER NOT NULL,
        imported_count INTEGER NOT NULL,
        skipped_count INTEGER NOT NULL,
        undone_at INTEGER
    )"""
    const val CREATE_ITEM = """CREATE TABLE csv_import_items (
        batch_id INTEGER NOT NULL REFERENCES csv_import_batches(_id) ON DELETE CASCADE,
        transaction_id INTEGER NOT NULL,
        snapshot TEXT NOT NULL,
        PRIMARY KEY (batch_id, transaction_id)
    )"""

    data class Batch(
        val id: Long,
        val file: String,
        val time: Long,
        val added: Int,
        val skipped: Int,
        val undone: Boolean
    )

    fun record(db: SupportSQLiteDatabase, file: String, ids: List<Long>, skipped: Int) {
        val batchId = db.insert(
            "csv_import_batches",
            SQLiteDatabase.CONFLICT_ABORT,
            ContentValues().apply {
                put("file_name", file)
                put("imported_at", System.currentTimeMillis())
                put("imported_count", ids.size)
                put("skipped_count", skipped)
            }
        )
        check(batchId > 0)
        ids.distinct().forEach { id ->
            db.insert(
                "csv_import_items",
                SQLiteDatabase.CONFLICT_ABORT,
                ContentValues().apply {
                    put("batch_id", batchId)
                    put("transaction_id", id)
                    put("snapshot", snapshot(db, id) ?: error("Imported transaction is missing"))
                }
            )
        }
    }

    fun batches(db: SupportSQLiteDatabase): List<Batch> = buildList {
        db.query(
            "SELECT _id,file_name,imported_at,imported_count,skipped_count,undone_at " +
                "FROM csv_import_batches ORDER BY _id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                add(
                    Batch(
                        cursor.getLong(cursor.getColumnIndexOrThrow("_id")),
                        cursor.getString(cursor.getColumnIndexOrThrow("file_name")),
                        cursor.getLong(cursor.getColumnIndexOrThrow("imported_at")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("imported_count")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("skipped_count")),
                        !cursor.isNull(cursor.getColumnIndexOrThrow("undone_at"))
                    )
                )
            }
        }
    }

    /** The caller holds a database transaction throughout verification, deletion and marking. */
    fun undo(db: SupportSQLiteDatabase, batchId: Long, delete: (Long) -> Boolean): Boolean {
        val items = mutableListOf<Pair<Long, String>>()
        db.query(
            SimpleSQLiteQuery(
                "SELECT transaction_id,snapshot FROM csv_import_items " +
                    "WHERE batch_id=? ORDER BY transaction_id",
                arrayOf(batchId)
            )
        ).use { cursor ->
            while (cursor.moveToNext()) items.add(cursor.getLong(0) to cursor.getString(1))
        }
        val batch = batches(db).find { it.id == batchId }
        val canUndo = batch != null && !batch.undone && batch.added == items.size &&
            items.isNotEmpty() && items.all { (id, previous) -> snapshot(db, id) == previous }
        if (!canUndo) return false
        for ((id) in items) {
            if (exists(db, id) && !delete(id)) error("Could not undo import")
        }
        db.execSQL(
            "UPDATE csv_import_batches SET undone_at=? WHERE _id=?",
            arrayOf(System.currentTimeMillis(), batchId)
        )
        return true
    }

    private fun exists(db: SupportSQLiteDatabase, id: Long): Boolean = db.query(
        SimpleSQLiteQuery("SELECT 1 FROM transactions WHERE _id=?", arrayOf(id))
    ).use { it.moveToFirst() }

    private fun snapshot(db: SupportSQLiteDatabase, root: Long): String? {
        if (!exists(db, root)) return null
        val out = JSONObject()
        val tables = listOf(
            "transactions",
            "transactions_tags",
            "transaction_attachments",
            "transaction_attributes",
            "equivalent_amounts",
            "planinstance_transaction"
        )
        val ids = transactionGraph(db, root)
        for (table in tables) {
            val records = JSONArray()
            val column = if (table == "transactions") "_id" else "transaction_id"
            ids.forEach { appendRows(db, table, column, it, records) }
            out.put(table, records)
        }
        return out.toString()
    }

    private fun transactionGraph(db: SupportSQLiteDatabase, root: Long): Set<Long> {
        val seen = sortedSetOf<Long>()
        val queue = ArrayDeque<Long>().apply { add(root) }
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (!seen.add(id)) continue
            db.query(
                SimpleSQLiteQuery(
                    "SELECT parent_id,transfer_peer FROM transactions WHERE _id=?",
                    arrayOf(id)
                )
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    for (i in 0 until cursor.columnCount) {
                        if (!cursor.isNull(i)) queue.add(cursor.getLong(i))
                    }
                }
            }
            db.query(
                SimpleSQLiteQuery("SELECT _id FROM transactions WHERE parent_id=?", arrayOf(id))
            ).use { cursor ->
                while (cursor.moveToNext()) queue.add(cursor.getLong(0))
            }
        }
        return seen
    }

    private fun appendRows(
        db: SupportSQLiteDatabase,
        table: String,
        column: String,
        id: Long,
        records: JSONArray
    ) {
        db.query(
            SimpleSQLiteQuery("SELECT * FROM $table WHERE $column=? ORDER BY 1,2", arrayOf(id))
        ).use { cursor ->
            while (cursor.moveToNext()) records.put(snapshotRow(cursor))
        }
    }

    private fun snapshotRow(cursor: Cursor) = JSONArray().apply {
        for (index in 0 until cursor.columnCount) {
            put(
                when (cursor.getType(index)) {
                    Cursor.FIELD_TYPE_NULL -> JSONObject.NULL

                    Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)

                    Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)

                    Cursor.FIELD_TYPE_BLOB -> Base64.encodeToString(
                        cursor.getBlob(index),
                        Base64.NO_WRAP
                    )

                    else -> cursor.getString(index)
                }
            )
        }
    }
}
