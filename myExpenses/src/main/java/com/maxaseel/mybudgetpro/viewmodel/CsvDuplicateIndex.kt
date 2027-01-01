package com.maxaseel.mybudgetpro.viewmodel

import android.content.ContentResolver
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.db2.RepositoryTransaction
import com.maxaseel.mybudgetpro.db2.entities.Transaction
import com.maxaseel.mybudgetpro.db2.loadTransaction
import com.maxaseel.mybudgetpro.io.ImportTransaction
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.uriBuilderForTransactionList
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_STATUS
import com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE
import com.maxaseel.mybudgetpro.provider.TABLE_TRANSACTIONS
import com.maxaseel.mybudgetpro.util.epoch2LocalDate
import java.time.LocalDate

/** Include archived transactions, but exclude archive summaries and split parts. */
internal class CsvDuplicateIndex(
    resolver: ContentResolver,
    private val repository: Repository,
    accountId: Long,
    private val mappedFields: Set<Int>
) {
    private val candidates = mutableMapOf<Pair<LocalDate, Long>, MutableList<Transaction>>()

    init {
        val cursor = requireNotNull(resolver.query(
            uriBuilderForTransactionList(accountId).build(),
            Transaction.projection,
            "(($KEY_PARENTID IS NULL AND $KEY_STATUS != $STATUS_ARCHIVE) OR " +
                "$KEY_PARENTID IN (SELECT $KEY_ROWID FROM $TABLE_TRANSACTIONS WHERE $KEY_STATUS = $STATUS_ARCHIVE))",
            null,
            null
        ))
        cursor.use {
            while (it.moveToNext()) add(Transaction.fromCursor(it))
        }
    }

    fun add(transaction: Transaction) {
        candidates.getOrPut(epoch2LocalDate(transaction.date) to transaction.amount) { mutableListOf() }
            .add(transaction)
    }

    fun contains(
        transaction: RepositoryTransaction,
        tagIds: List<Long>,
        source: ImportTransaction
    ): Boolean =
        candidates[epoch2LocalDate(transaction.data.date) to transaction.data.amount].orEmpty().any { existing ->
            matches(existing, transaction.data, source.category, allowReferenceCategoryChange = true) &&
                (R.string.tags !in mappedFields || existing.tagList.toSet() == tagIds.toSet()) &&
                matchingDetails(existing, transaction, source)
        }

    private fun matches(
        existing: Transaction,
        incoming: Transaction,
        sourceCategory: String?,
        allowReferenceCategoryChange: Boolean = false
    ): Boolean =
        existing.accountId == incoming.accountId &&
            existing.amount == incoming.amount &&
            epoch2LocalDate(existing.date) == epoch2LocalDate(incoming.date) &&
            (R.string.time !in mappedFields || existing.date == incoming.date) &&
            existing.transferAccountId == incoming.transferAccountId &&
            existing.isSplit == incoming.isSplit &&
            (R.string.payer_or_payee !in mappedFields || existing.payeeId == incoming.payeeId) &&
            (R.string.notes !in mappedFields || existing.comment.orEmpty() == incoming.comment.orEmpty()) &&
            (R.string.notes_2 !in mappedFields || existing.comment2.orEmpty() == incoming.comment2.orEmpty()) &&
            (R.string.notes_3 !in mappedFields || existing.comment3.orEmpty() == incoming.comment3.orEmpty()) &&
            (R.string.reference_number !in mappedFields ||
                existing.referenceNumber.orEmpty() == incoming.referenceNumber.orEmpty()) &&
            (R.string.method !in mappedFields || existing.methodId == incoming.methodId) &&
            (categoriesMatch(existing, incoming, sourceCategory) ||
                // The mapped reference was already checked above. A classification can change after import.
                (allowReferenceCategoryChange && R.string.reference_number in mappedFields &&
                    !incoming.referenceNumber.isNullOrBlank()))

    private fun categoriesMatch(existing: Transaction, incoming: Transaction, sourceCategory: String?) =
        R.string.category !in mappedFields || sourceCategory.isNullOrBlank() ||
            existing.categoryId == incoming.categoryId

    private fun matchingDetails(
        existing: Transaction,
        incoming: RepositoryTransaction,
        source: ImportTransaction
    ): Boolean {
        if (incoming.splitParts == null && incoming.transferPeer == null) return true
        val full = repository.loadTransaction(existing.id)
        if (incoming.transferPeer != null && full.transferPeer?.amount != incoming.transferPeer.amount) return false
        if (incoming.splitParts != null) {
            val remaining = full.splitParts?.toMutableList() ?: return false
            for ((position, part) in incoming.splitParts.withIndex()) {
                val sourceCategory = source.splits?.get(position)?.category
                val index = remaining.indexOfFirst { matches(it.data, part.data, sourceCategory) }
                if (index < 0) return false
                remaining.removeAt(index)
            }
            if (remaining.isNotEmpty()) return false
        }
        return true
    }
}
