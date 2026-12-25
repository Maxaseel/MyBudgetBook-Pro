package com.maxaseel.mybudgetpro.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import androidx.lifecycle.LiveData
import androidx.lifecycle.liveData
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.db2.loadAccountType
import com.maxaseel.mybudgetpro.db2.loadAttachments
import com.maxaseel.mybudgetpro.db2.loadAttributes
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNT_TYPE
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_SUM_EXPENSES
import com.maxaseel.mybudgetpro.provider.KEY_SUM_INCOME
import com.maxaseel.mybudgetpro.provider.KEY_SUM_TRANSFERS
import com.maxaseel.mybudgetpro.provider.KEY_TRANSACTIONID
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.TransactionProvider.QUERY_PARAMETER_SEARCH
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.useAndMapToList
import com.maxaseel.mybudgetpro.provider.useAndMapToOne
import com.maxaseel.mybudgetpro.util.ui.attachmentInfoMap
import com.maxaseel.mybudgetpro.viewmodel.data.Transaction
import com.maxaseel.mybudgetpro.viewmodel.data.Transaction.Companion.projection
import com.maxaseel.mybudgetpro.viewmodel.data.Transaction.Companion.readTransaction

data class LoadResult(val transaction: Transaction?)

class TransactionDetailViewModel(application: Application) :
    ContentResolvingAndroidViewModel(application) {

    private val attachmentInfo by lazy {
        attachmentInfoMap(getApplication<MyApplication>())
    }

    private val projection by lazy {
        projection(localizedContext, prefHandler)
    }

    @SuppressLint("Recycle")
    fun transaction(transactionId: Long): LiveData<LoadResult> =
        liveData(context = coroutineContext()) {
            contentResolver.query(
                TransactionProvider.EXTENDED_URI.buildUpon()
                    .appendQueryParameter(KEY_TRANSACTIONID, transactionId.toString()).build(),
                projection,
                null,
                null,
                null
            )?.useAndMapToOne {
                val accountType = repository.loadAccountType(it.getLong(KEY_ACCOUNT_TYPE))
                it.readTransaction(
                    repository,
                    currencyContext,
                    currencyContext.homeCurrencyUnit,
                    accountType
                )
            }.let { emit(LoadResult(it)) }
        }

    fun sums(archiveId: Long): LiveData<Triple<Long, Long, Long>> =
        liveData(context = coroutineContext()) {
            contentResolver.query(
                TransactionProvider.ARCHIVE_SUMS_URI(archiveId),
                null,
                null,
                null,
                null
            )?.useAndMapToOne {
                Triple(
                    it.getLong(KEY_SUM_INCOME),
                    it.getLong(KEY_SUM_EXPENSES),
                    it.getLong(KEY_SUM_TRANSFERS)
                )
            }?.let { emit(it) }
        }

    @SuppressLint("Recycle")
    fun parts(
        transactionId: Long,
        sortOrder: String?,
        filter: Criterion? = null
    ): LiveData<List<Transaction>> =
        liveData(context = coroutineContext()) {
            contentResolver.query(
                TransactionProvider.EXTENDED_URI.buildUpon()
                    .appendQueryParameter(KEY_PARENTID, transactionId.toString())
                    .appendQueryParameter(QUERY_PARAMETER_SEARCH, "1")
                    .build(),
                projection,
                filter?.getSelectionForParents(),
                filter?.getSelectionArgs(false)?.takeIf { it.isNotEmpty() },
                sortOrder
            )?.useAndMapToList {
                it.readTransaction(
                    repository,
                    currencyContext,
                    currencyContext.homeCurrencyUnit
                )
            }?.let { emit(it) }
        }

    fun attributes(id: Long) = liveData(context = coroutineContext()) {
        emit(repository.loadAttributes(id).groupBy { it.first.context })
    }

    fun attachments(id: Long) = liveData(context = coroutineContext()) {
        emit(repository.loadAttachments(id).map { it to attachmentInfo.getValue(it) })
    }
}
