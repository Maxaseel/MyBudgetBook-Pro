package com.maxaseel.mybudgetpro.adapter

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.paging.PagingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.db2.loadTrades
import com.maxaseel.mybudgetpro.provider.DataBaseAccount
import com.maxaseel.mybudgetpro.provider.DatabaseConstants.WHERE_NOT_SPLIT_PART
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.TransactionProvider.QUERY_PARAMETER_SEARCH
import com.maxaseel.mybudgetpro.provider.TransactionProvider.TRANSACTIONS_URI
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.provider.withLimit
import com.maxaseel.mybudgetpro.viewmodel.data.Trade

class TradePagingSource(
    context: Context,
    private val repository: Repository,
    private val account: DataBaseAccount,
    val whereFilter: StateFlow<Criterion?>,
    private val pageSize: Int,
    coroutineScope: CoroutineScope
) : ClearingPagingSource<Int, Trade, TradePagingSource>() {

    private val contentResolver = context.contentResolver
    private val uri: Uri =
        TRANSACTIONS_URI.buildUpon()
            .appendQueryParameter(KEY_ACCOUNTID, account.id.toString())
            .appendQueryParameter(QUERY_PARAMETER_SEARCH, "1")
            .build()

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            invalidate()
        }
    }

    private var criterion: Criterion? = null
    private var hasNewCriterion: Boolean = false
    private val filterJob: Job

    init {
        contentResolver.registerContentObserver(uri, true, observer)
        registerInvalidatedCallback {
            clear()
        }
        criterion = whereFilter.value
        filterJob = coroutineScope.launch {
            whereFilter.drop(1).collect {
                invalidate()
            }
        }
    }

    override fun clear() {
        contentResolver.unregisterContentObserver(observer)
        filterJob.cancel()
    }

    override fun compareWithLast(lastPagingSource: TradePagingSource?) {
        hasNewCriterion = criterion != lastPagingSource?.criterion
    }

    override fun getRefreshKey(state: PagingState<Int, Trade>) =
        if (hasNewCriterion) {
            null
        } else {
            state.anchorPosition?.let { anchorPosition ->
                state.closestPageToPosition(anchorPosition)?.prevKey?.plus(pageSize)
                    ?: state.closestPageToPosition(anchorPosition)?.nextKey?.minus(pageSize)
            }
        }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Trade> = try {
        val position = params.key ?: 0
        val offset = position.coerceAtLeast(0)
        val loadSize = params.loadSize

        val isAmountSort = account.sortBy == KEY_AMOUNT
        val actualLoadSize = if (isAmountSort) Int.MAX_VALUE else loadSize
        val actualOffset = if (isAmountSort) 0 else offset

        val (totalCount, trades) = withContext(Dispatchers.IO) {
            var selection = WHERE_NOT_SPLIT_PART
            var selectionArgs: Array<String>? = null
            criterion?.let { filter ->
                val selectionForParents = filter.getSelectionForParents()
                if (selectionForParents.isNotEmpty()) {
                    selection += " AND $selectionForParents"
                    selectionArgs = filter.getSelectionArgs(false).takeIf { it.isNotEmpty() }
                }
            }

            val count = contentResolver.query(
                uri,
                arrayOf("count(*)"),
                selection,
                selectionArgs,
                null
            )!!.use {
                it.moveToFirst()
                it.getInt(0)
            }

            // 2. Get IDs for parent transactions for this page
            val ids = contentResolver.query(
                uri.withLimit(actualLoadSize, actualOffset),
                arrayOf(KEY_ROWID),
                selection,
                selectionArgs,
                if (account.sortBy == KEY_DATE) account.sortOrder else null,
                null
            )!!.use { cursor ->
                val list = mutableListOf<Long>()
                while (cursor.moveToNext()) {
                    list.add(cursor.getLong(0))
                }
                list
            }

            // 3. Bulk load trades
            count to repository.loadTrades(ids, account.sortBy to account.sortDirection)
        }

        val prevKey =
            if (isAmountSort || position == 0) null else (position - pageSize).coerceAtLeast(0)
        val nextKey = if (isAmountSort || trades.size < loadSize) null else position + trades.size

        LoadResult.Page(
            data = trades,
            prevKey = prevKey,
            nextKey = nextKey,
            itemsBefore = if (isAmountSort) 0 else actualOffset,
            itemsAfter = if (isAmountSort) {
                0
            } else {
                (totalCount - (actualOffset + trades.size)).coerceAtLeast(
                    0
                )
            }
        )
    } catch (e: Exception) {
        LoadResult.Error(e)
    }
}
