package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import android.content.ContentUris
import android.content.ContentValues
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.os.Bundle
import android.os.Parcelable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.asFlow
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import androidx.paging.Pager
import androidx.paging.PagingSource
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import app.cash.copper.flow.mapToList
import app.cash.copper.flow.mapToOne
import app.cash.copper.flow.observeQuery
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import com.maxaseel.mybudgetpro.adapter.ClearingLastPagingSourceFactory
import com.maxaseel.mybudgetpro.adapter.TransactionPagingSource
import com.maxaseel.mybudgetpro.compose.DataStoreExpansionHandler
import com.maxaseel.mybudgetpro.compose.addToSelection
import com.maxaseel.mybudgetpro.compose.filter.TYPE_COMPLEX
import com.maxaseel.mybudgetpro.compose.toggle
import com.maxaseel.mybudgetpro.compose.transactions.FutureCriterion
import com.maxaseel.mybudgetpro.compose.transactions.SelectionHandler
import com.maxaseel.mybudgetpro.compose.unselect
import com.maxaseel.mybudgetpro.db2.RepositoryTransaction
import com.maxaseel.mybudgetpro.db2.addAttachments
import com.maxaseel.mybudgetpro.db2.calculateSplitSummary
import com.maxaseel.mybudgetpro.db2.checkSealedStatus
import com.maxaseel.mybudgetpro.db2.checkTransferAccountOfSplitParts
import com.maxaseel.mybudgetpro.db2.createTransaction
import com.maxaseel.mybudgetpro.db2.entities.Transaction
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.db2.groupToSplitTransaction
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.db2.loadAttachments
import com.maxaseel.mybudgetpro.db2.loadBanks
import com.maxaseel.mybudgetpro.db2.loadTagsForTransaction
import com.maxaseel.mybudgetpro.db2.loadTrade
import com.maxaseel.mybudgetpro.db2.loadTransaction
import com.maxaseel.mybudgetpro.db2.saveTagsForTransaction
import com.maxaseel.mybudgetpro.db2.setAccountProperty
import com.maxaseel.mybudgetpro.db2.setGrouping
import com.maxaseel.mybudgetpro.db2.setSort
import com.maxaseel.mybudgetpro.db2.tagMapFlow
import com.maxaseel.mybudgetpro.db2.unarchive
import com.maxaseel.mybudgetpro.db2.undeleteTransaction
import com.maxaseel.mybudgetpro.export.pdf.BalanceSheetPdfGenerator
import com.maxaseel.mybudgetpro.export.pdf.PdfPrinter
import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_CASH
import com.maxaseel.mybudgetpro.model.generateUuid
import com.maxaseel.mybudgetpro.model.sort.Sort
import com.maxaseel.mybudgetpro.model.sort.TransactionSort
import com.maxaseel.mybudgetpro.model2.Bank
import com.maxaseel.mybudgetpro.preference.ColorSource
import com.maxaseel.mybudgetpro.preference.Mapper
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.preference.PreferenceAccessor
import com.maxaseel.mybudgetpro.preference.enumValueOrDefault
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider.Companion.balanceUri
import com.maxaseel.mybudgetpro.provider.DataBaseAccount
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.GROUPING_AGGREGATE
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.SORT_BY_AGGREGATE
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.SORT_DIRECTION_AGGREGATE
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.QUERY_PARAMETER_INCLUDE_SUBACCOUNTS
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT
import com.maxaseel.mybudgetpro.provider.KEY_BUDGET
import com.maxaseel.mybudgetpro.provider.KEY_BUDGETID
import com.maxaseel.mybudgetpro.provider.KEY_BUDGET_ROLLOVER_PREVIOUS
import com.maxaseel.mybudgetpro.provider.KEY_CATID
import com.maxaseel.mybudgetpro.provider.KEY_COMMODITY
import com.maxaseel.mybudgetpro.provider.KEY_CR_STATUS
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_DYNAMIC
import com.maxaseel.mybudgetpro.provider.KEY_EXCLUDE_FROM_TOTALS
import com.maxaseel.mybudgetpro.provider.KEY_FLAG
import com.maxaseel.mybudgetpro.provider.KEY_ONE_TIME
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.KEY_SECOND_GROUP
import com.maxaseel.mybudgetpro.provider.KEY_TAGLIST
import com.maxaseel.mybudgetpro.provider.KEY_TRANSACTIONID
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_PEER
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.KEY_VALUE
import com.maxaseel.mybudgetpro.provider.KEY_VALUE_DATE
import com.maxaseel.mybudgetpro.provider.KEY_YEAR
import com.maxaseel.mybudgetpro.provider.TABLE_ACCOUNTS
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.TransactionProvider.DUAL_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.KEY_PRESERVE_AMOUNT_SIGNS
import com.maxaseel.mybudgetpro.provider.TransactionProvider.KEY_REPLACE
import com.maxaseel.mybudgetpro.provider.TransactionProvider.KEY_RESULT
import com.maxaseel.mybudgetpro.provider.TransactionProvider.KEY_TRANSACTION_IDS
import com.maxaseel.mybudgetpro.provider.TransactionProvider.LATEST_PRICES_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.METHOD_REMAP_AMOUNT
import com.maxaseel.mybudgetpro.provider.TransactionProvider.METHOD_SAVE_TRANSACTION_TAGS
import com.maxaseel.mybudgetpro.provider.TransactionProvider.QUERY_PARAMETER_MAPPED_OBJECTS
import com.maxaseel.mybudgetpro.provider.TransactionProvider.TRANSACTIONS_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.UNSPLIT_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.URI_SEGMENT_LINK_TRANSFER
import com.maxaseel.mybudgetpro.provider.TransactionProvider.URI_SEGMENT_TOGGLE_CRSTATUS
import com.maxaseel.mybudgetpro.provider.TransactionProvider.URI_SEGMENT_TRANSFORM_TO_TRANSFER
import com.maxaseel.mybudgetpro.provider.TransactionProvider.URI_SEGMENT_UNLINK_TRANSFER
import com.maxaseel.mybudgetpro.provider.appendBooleanQueryParameter
import com.maxaseel.mybudgetpro.provider.asSequence
import com.maxaseel.mybudgetpro.provider.filter.CrStatusCriterion
import com.maxaseel.mybudgetpro.provider.filter.AccountCriterion
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.provider.filter.AndCriterion
import com.maxaseel.mybudgetpro.provider.filter.DateCriterion
import com.maxaseel.mybudgetpro.provider.filter.TagCriterion
import com.maxaseel.mybudgetpro.util.INPUT_WATCH_TAG
import com.maxaseel.mybudgetpro.provider.filter.FilterPersistence
import com.maxaseel.mybudgetpro.provider.filter.NULL_ITEM_ID
import com.maxaseel.mybudgetpro.provider.getDouble
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getLocalDate
import com.maxaseel.mybudgetpro.provider.getLongOrNull
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.mapToListWithExtra
import com.maxaseel.mybudgetpro.provider.triggerAccountListRefresh
import com.maxaseel.mybudgetpro.util.AppDirHelper
import com.maxaseel.mybudgetpro.util.ResultUnit
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.enumValueOrDefault
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.EXPORT_HANDLE_DELETED_UPDATE_BALANCE
import com.maxaseel.mybudgetpro.viewmodel.data.BudgetData
import com.maxaseel.mybudgetpro.viewmodel.data.BudgetRow
import com.maxaseel.mybudgetpro.viewmodel.data.CurrencyPair
import com.maxaseel.mybudgetpro.viewmodel.data.DatedPrice
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount.Companion.fromCursor
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount.Companion.nest
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount.Companion.partitionByAccountType
import com.maxaseel.mybudgetpro.viewmodel.data.HeaderData
import com.maxaseel.mybudgetpro.viewmodel.data.HeaderDataEmpty
import com.maxaseel.mybudgetpro.viewmodel.data.HeaderDataError
import com.maxaseel.mybudgetpro.viewmodel.data.PageAccount
import com.maxaseel.mybudgetpro.viewmodel.data.Tag
import com.maxaseel.mybudgetpro.viewmodel.data.Transaction2
import timber.log.Timber

enum class ScrollToCurrentDate { Never, AppLaunch, AccountOpen }

private const val BALANCE_DATE_KEY = "balanceDate"
private const val SELECTED_ACCOUNT_KEY = "selectedAccountId"

const val PAGE_SIZE = 150

sealed class ResolvedExtraInfo {
    data class Split(val items: List<Pair<String, String?>>) : ResolvedExtraInfo()
    data class Trade(val trade: com.maxaseel.mybudgetpro.viewmodel.data.Trade) : ResolvedExtraInfo()
}

open class MyExpensesViewModel(
    application: Application,
    val savedStateHandle: SavedStateHandle
) : PrintViewModel(application) {

    @Inject
    lateinit var pdfPrinter: PdfPrinter

    @Inject
    lateinit var balanceSheetPdfGenerator: BalanceSheetPdfGenerator

    @OptIn(SavedStateHandleSaveableApi::class)
    var showFilterDialog: Boolean by savedStateHandle.saveable {
        mutableStateOf(false)
    }

    val showStatusHandle by lazy {
        PreferenceAccessor(
            dataStore,
            booleanPreferencesKey("showStatusHandle"),
            defaultValue = true
        )
    }

    val preferredSearchType by lazy {
        PreferenceAccessor(
            dataStore,
            intPreferencesKey("preferredSearchType"),
            defaultValue = TYPE_COMPLEX
        )
    }

    val balanceSheetShowChart by lazy {
        PreferenceAccessor(
            dataStore,
            booleanPreferencesKey("balanceSheetShowChart"),
            defaultValue = false
        )
    }

    val balanceSheetShowHidden by lazy {
        PreferenceAccessor(
            dataStore,
            booleanPreferencesKey("balanceSheetShowHidden"),
            defaultValue = true
        )
    }

    val balanceSheetShowZero by lazy {
        PreferenceAccessor(
            dataStore,
            booleanPreferencesKey("balanceSheetShowZero"),
            defaultValue = true
        )
    }

    val listState = LazyListState(0, 0)

    suspend fun scrollToAccountIfNeeded(position: Int, key: Long, animate: Boolean) {
        if (!listState.layoutInfo.visibleItemsInfo.any { it.key == key }) {
            if (animate) {
                listState.animateScrollToItem(position)
            } else {
                listState.requestScrollToItem(position)
            }
        }
    }

    fun expansionHandlerForTransactionGroups(account: PageAccount) =
        if (account.grouping == Grouping.NONE) {
            null
        } else {
            expansionHandler(
                "collapsedHeaders_${account.id}_${account.grouping}"
            )
        }

    fun expansionHandler(key: String) = DataStoreExpansionHandler(key, dataStore, viewModelScope)

    val selectedTransactionSum: Long
        get() = selectionState.value.sumOf { it.sumAmount }

    @Parcelize
    data class SelectionInfo(
        val id: Long,
        val accountId: Long,
        val amount: Money,
        val transferAccount: Long?,
        val isSplit: Boolean,
        val crStatus: CrStatus,
        val accountType: Long?,
        val isPortfolio: Boolean,
        val sumAmount: Long = amount.amountMinor,
        val currency: String = amount.currencyUnit.code,
        val isSameCurrency: Boolean = true,
        val isTransferPeerRemappable: Boolean = true,
        val title: String? = null,
        val transferPeerParent: Long? = null,
        val transferPeerIsArchived: Boolean = false,
        val transferPeerIsPortfolio: Boolean = false,
        val color: Int? = null
    ) : Parcelable {
        constructor(transaction: Transaction2) : this(
            transaction.id,
            transaction.accountId,
            transaction.displayAmount,
            transaction.transferAccount,
            transaction.isSplit,
            transaction.crStatus,
            transaction.accountType,
            transaction.isPortfolio,
            transaction.sumAmount,
            transaction.currency ?: transaction.displayAmount.currencyUnit.code,
            transaction.isSameCurrency,
            transaction.transferPeerParent == null &&
                transaction.transferPeerIsArchived != true &&
                transaction.transferPeerIsPortfolio != true,
            transaction.party?.displayName,
            transaction.transferPeerParent,
            transaction.transferPeerIsArchived == true,
            transaction.transferPeerIsPortfolio == true,
            transaction.color
        )

        val isTransfer: Boolean
            get() = transferAccount != null
    }

    val selectedAccountId: StateFlow<Long> =
        savedStateHandle.getStateFlow(SELECTED_ACCOUNT_KEY, 1L)

    val highlightedTransactionId = MutableStateFlow<Long?>(null)

    fun setHighlightedTransaction(id: Long) {
        highlightedTransactionId.value = id
    }

    fun clearHighlightedTransaction() {
        highlightedTransactionId.value = null
    }

    fun selectAccount(accountId: Long) {
        if (selectedAccountId.value != accountId) {
            clearSelection() // Reset selection when moving to a different account
        }
        Timber.d("selectAccount($accountId)")
        savedStateHandle[SELECTED_ACCOUNT_KEY] = accountId // This updates the StateFlow
        if (scrollToCurrentDatePreference == ScrollToCurrentDate.AccountOpen) {
            scrollToCurrentDate.getValue(accountId).value = true
        }
        prefHandler.putLong(PrefKey.CURRENT_ACCOUNT, accountId)
    }

    val selectAllState: MutableState<Boolean> = mutableStateOf(false)

    @OptIn(SavedStateHandleSaveableApi::class)
    val selectionState: MutableState<List<SelectionInfo>> =
        savedStateHandle.saveable("selectionState") { mutableStateOf(emptyList()) }

    fun clearSelection() {
        selectionState.value = emptyList()
    }

    internal suspend fun loadDashboardSelection(
        entries: List<DashboardEntry>,
        accounts: Map<Long, PageAccount>
    ): List<SelectionInfo> = withContext(coroutineDispatcher) {
        entries.groupBy { it.accountId }.flatMap { (accountId, rows) ->
            val account = checkNotNull(accounts[accountId])
            val uri = account.uriBuilderForTransactionList(extended = true).build()
            val projection = Transaction2.projection(
                isAggregate = true,
                grouping = account.grouping,
                prefHandler = prefHandler
            )
            rows.map { it.detailTransactionId }.distinct().chunked(PAGE_SIZE).flatMap { ids ->
                val predicate = "$KEY_ROWID IN (${ids.joinToString()})"
                checkNotNull(
                    contentResolver.query(uri, projection, predicate, null, null)
                ).use { cursor ->
                    cursor.asSequence.map {
                        Transaction2.fromCursor(
                            currencyContext = currencyContext,
                            cursor = it,
                            grouping = account.grouping,
                            tags = emptyMap(),
                            accountCurrency = account.currencyUnit,
                            accountLabel = account.label
                        )
                    }.filter(selectionHandler::isSelectable).map(::SelectionInfo).toList()
                }
            }
        }
    }

    val selectionHandler = object : SelectionHandler {
        override fun toggle(transaction: Transaction2) {
            if (selectionState.value.any { it.id == transaction.id }) {
                selectionState.value = selectionState.value.filterNot { it.id == transaction.id }
            } else {
                selectionState.value = selectionState.value + SelectionInfo(transaction)
            }
        }

        override fun isSelected(transaction: Transaction2) =
            selectionState.value.any { it.id == transaction.id }

        override fun select(transaction: Transaction2) {
            if (selectionState.value.none { it.id == transaction.id }) {
                selectionState.value = selectionState.value + SelectionInfo(transaction)
            }
        }

        override val selectionCount: Int
            get() = selectionState.value.size

        override fun isSelectable(transaction: Transaction2) = !transaction.isArchive
    }

    /** Select exactly the transactions in the current filtered list, including unloaded pages. */
    suspend fun selectAllTransactions(account: PageAccount): Boolean {
        val previousSelection = selectionState.value
        val originalFilter = dashboardEffectiveFilter(account.id).value
        val originalAccounts = dashboardAccounts.value.takeIf { account.id == 0L }
        val source = buildTransactionPagingSource(account)
        val selected = mutableListOf<SelectionInfo>()
        try {
            var key: Int? = null
            do {
                val params = if (key == null) {
                    PagingSource.LoadParams.Refresh<Int>(null, PAGE_SIZE, false)
                } else {
                    PagingSource.LoadParams.Append(key, PAGE_SIZE, false)
                }
                val result = source.load(params)
                if (source.invalid || result !is PagingSource.LoadResult.Page) return false
                selected.addAll(result.data.filter { selectionHandler.isSelectable(it) }.map(::SelectionInfo))
                val nextKey = result.nextKey
                if (nextKey != null && nextKey == key) return false
                key = nextKey
            } while (key != null)
            if (source.invalid || originalFilter != dashboardEffectiveFilter(account.id).value ||
                (account.id == 0L && originalAccounts != dashboardAccounts.value) ||
                selectionState.value != previousSelection) return false
            selectionState.value = selected.distinctBy { it.id }
            return true
        } finally {
            source.invalidate()
        }
    }

    val showSumDetails: Flow<Boolean> by lazy {
        dataStore.data.map {
            it[prefHandler.getBooleanPreferencesKey(PrefKey.GROUP_HEADER)] != false
        }
    }

    val futureCriterion: Flow<FutureCriterion> by lazy {
        dataStore.data.map {
            enumValueOrDefault(
                it[prefHandler.getStringPreferencesKey(PrefKey.CRITERION_FUTURE)],
                FutureCriterion.EndOfDay
            )
        }
    }

    val accountGrouping: PreferenceAccessor<AccountGrouping<*>, String> by lazy {

        PreferenceAccessor(
            dataStore = dataStore,
            key = prefHandler.getStringPreferencesKey(PrefKey.ACCOUNT_GROUPING),
            defaultValue = AccountGrouping.DEFAULT,
            mapper = object : Mapper<AccountGrouping<*>, String> {
                override fun toPreference(userValue: AccountGrouping<*>): String = userValue.name

                override fun fromPreference(persistedValue: String) =
                    AccountGrouping.valueOf(persistedValue)
            }
        )
    }

    private val pagerCache = mutableMapOf<Any, PagerInfo>()
    protected val currentQueryKeys = mutableMapOf<Any, Any>()

    private data class PagerInfo(
        val factory: ClearingLastPagingSourceFactory<Int, Transaction2, *>,
        val flow: Flow<PagingData<Transaction2>>
    )

    fun getTransactions(account: PageAccount): Flow<PagingData<Transaction2>> {
        val stableId = account.stableId
        val queryKey = account.queryKey

        val existingQueryKey = currentQueryKeys[stableId]
        if (existingQueryKey != queryKey) {
            // Sort order or grouping changed: Recreate Pager and clear old factory
            pagerCache[stableId]?.factory?.clear()

            val factory = ClearingLastPagingSourceFactory {
                buildTransactionPagingSource(account)
            }
            val flow = Pager(
                config = PagingConfig(
                    pageSize = PAGE_SIZE,
                    prefetchDistance = 40
                ),
                pagingSourceFactory = factory
            ).flow.cachedIn(viewModelScope)

            pagerCache[stableId] = PagerInfo(factory, flow)
            currentQueryKeys[stableId] = queryKey
        }

        return pagerCache.getValue(stableId).flow
    }

    private val sums: Map<PageAccount, Flow<SumInfo>> = lazyMap { account ->
        contentResolver.observeQuery(
            uri = account.uriBuilderForTransactionList(extended = false)
                .appendBooleanQueryParameter(QUERY_PARAMETER_MAPPED_OBJECTS)
                .build()
        ).mapToOne {
            SumInfo.fromCursor(it)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, SumInfo.EMPTY)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun buildHeaderData(account: PageAccount, v2: Boolean = false) =
        combine(dashboardEffectiveFilter(account.id), dashboardAccounts) { filter, accounts ->
            val selected = accounts?.takeIf { account.id == 0L }?.let { AccountCriterion("", it) }
            val combined = when {
                selected == null -> filter
                filter == null -> selected
                else -> AndCriterion(setOf(filter, selected))
            }
            combined to (selected != null)
        }.flatMapLatest { (filter, includeSelectedAccounts) ->
            val groupingQuery =
                if (v2) account.groupingQueryV2(filter) else account.groupingQuery(filter)
            contentResolver.observeQuery(
                uri = groupingQuery.first.apply {
                    if (includeSelectedAccounts) {
                        appendQueryParameter(TransactionProvider.QUERY_PARAMETER_INCLUDE_ALL, "true")
                        appendQueryParameter(QUERY_PARAMETER_INCLUDE_SUBACCOUNTS, "true")
                    }
                }.build(),
                selection = groupingQuery.second,
                selectionArgs = groupingQuery.third
            ).map { query ->
                try {
                    query.run()
                } catch (e: SQLiteException) {
                    CrashHandler.report(e)
                    null
                }?.use { cursor ->
                    HeaderData.fromSequence(
                        account.openingBalance,
                        account.grouping,
                        account.currencyUnit,
                        cursor.asSequence
                    )
                }
            }
                .flowOn(Dispatchers.IO)
                .combine(dateInfo) { headerData, dateInfo ->
                    headerData?.let { HeaderData(account, it, dateInfo, filter != null) }
                        ?: HeaderDataError
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, HeaderDataEmpty)

    protected val tags: StateFlow<Map<String, Pair<String, Int?>>> by lazy {
        contentResolver.tagMapFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, emptyMap())
    }

    open fun buildTransactionPagingSource(account: PageAccount) =
        TransactionPagingSource(
            getApplication(),
            account,
            dashboardEffectiveFilter(account.id),
            tags,
            currencyContext,
            viewModelScope,
            prefHandler,
            accountSelection = dashboardAccounts.takeIf { account.id == 0L }
        )

    protected val dashboardAccounts = MutableStateFlow<List<Long>?>(null)

    fun setDashboardAccounts(accountIds: List<Long>?) {
        dashboardAccounts.value = accountIds?.distinct()?.sorted()?.takeIf { it.size > 1 }
    }

    private val dashboardWatch = MutableStateFlow<TagCriterion?>(null)

    val watchTagIds
        get() = contentResolver.observeQuery(
            TransactionProvider.TAGS_URI, arrayOf(KEY_ROWID), "$KEY_LABEL = ?", arrayOf(INPUT_WATCH_TAG)
        ).mapToList { it.getLong(0) }.map { it.firstOrNull() }

    fun setDashboardWatch(tag: TagCriterion?) {
        dashboardWatch.value = tag
    }

    private val dashboardPeriod = MutableStateFlow<DateCriterion?>(null)
    private val dashboardFutureLimit = MutableStateFlow<DateCriterion?>(null)

    fun setDashboardFutureLimit(lastVisibleDate: LocalDate?) {
        dashboardFutureLimit.value = lastVisibleDate?.let {
            DateCriterion(com.maxaseel.mybudgetpro.provider.filter.Operation.LTE, it)
        }
    }

    fun setDashboardMonth(month: LocalDate?) {
        dashboardPeriod.value = month?.let {
            val (start, end) = dashboardMonthRange(it, prefHandler.monthStart)
            DateCriterion(start, end)
        }
    }

    private val dashboardFilters: Map<Long, StateFlow<Criterion?>> = lazyMap { accountId ->
        val saved = filterPersistence.getValue(accountId).whereFilter
        fun combined(filter: Criterion?, period: DateCriterion?, watch: TagCriterion?, future: DateCriterion?): Criterion? {
            val base = combineDashboardPeriod(filter, period)
            val withWatch = if (watch == null) base else if (base == null) watch else AndCriterion(setOf(base, watch))
            return combineDashboardPeriod(withWatch, future)
        }
        combine(saved, dashboardPeriod, dashboardWatch, dashboardFutureLimit, ::combined)
            .stateIn(viewModelScope, SharingStarted.Eagerly, combined(saved.value, dashboardPeriod.value, dashboardWatch.value, dashboardFutureLimit.value))
    }

    internal fun dashboardEffectiveFilter(accountId: Long): StateFlow<Criterion?> = dashboardFilters.getValue(accountId)

    val filterPersistence: Map<Long, FilterPersistence> = lazyMap {
        FilterPersistence(
            dataStore,
            prefNameForCriteria(it),
            viewModelScope
        )
    }

    val scrollToCurrentDate: Map<Long, MutableState<Boolean>> =
        lazyMap {
            mutableStateOf(scrollToCurrentDatePreference != ScrollToCurrentDate.Never)
        }

    val scrollToCurrentDatePreference
        get() = prefHandler.enumValueOrDefault(
            PrefKey.SCROLL_TO_CURRENT_DATE,
            ScrollToCurrentDate.Never
        )

    var balanceDate =
        savedStateHandle.getLiveData<LocalDate>(BALANCE_DATE_KEY, LocalDate.now()).asFlow()

    fun setBalanceDate(date: LocalDate) {
        savedStateHandle[BALANCE_DATE_KEY] = date
    }

    /**
     * Observes the latest commodity/currency exchange prices.
     *
     * @param date Optional date threshold. If null, retrieves the most recent prices for each pair.
     * @return A [Flow] emitting a map of [CurrencyPair] (commodity -> currency) to its latest [DatedPrice] (date -> value).
     */
    fun getLatestPrices(date: LocalDate? = null): Flow<Map<CurrencyPair, DatedPrice>> =
        contentResolver
            .observeQuery(
                LATEST_PRICES_URI.let {
                    if (date == null) {
                        it
                    } else {
                        it.buildUpon()
                            .appendQueryParameter(KEY_DATE, date.toString()).build()
                    }
                }
            )
            .mapToList { cursor ->
                CurrencyPair(
                    cursor.getString(KEY_COMMODITY),
                    cursor.getString(KEY_CURRENCY)
                ) to
                    DatedPrice(
                        cursor.getLocalDate(KEY_DATE),
                        cursor.getDouble(KEY_VALUE)
                    )
            }
            .map { it.toMap() }
            .onEach {
                Timber.d("Latest prices for $date: %s", it)
            }

    @OptIn(ExperimentalCoroutinesApi::class)
    val accountsForBalanceSheet: StateFlow<Pair<LocalDate, List<FullAccount>>> =
        balanceDate.flatMapLatest { date ->
            combine(
                contentResolver.observeQuery(
                    balanceUri(if (date == LocalDate.now()) "now" else date.toString(), true),
                    selection = "$KEY_EXCLUDE_FROM_TOTALS = 0"
                )
                    .mapToList { it.fromCursor(currencyContext) }
                    .map { it.nest() },
                getLatestPrices(date)
            ) { accounts, prices ->
                date to accounts.map {
                    it.enrich(
                        prices,
                        currencyContext.homeCurrencyUnit
                    )
                }
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribedWithTimeout,
            LocalDate.now() to emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val debtSum: StateFlow<Long> = balanceDate.flatMapLatest { date ->
        loadDebts(
            date = date,
            showSealed = true,
            showZero = false
        ).map {
            it.fold(0L) { sum, debt -> sum + debt.currentEquivalentBalance }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, 0L)

    val sortOrderAccounts: Sort
        get() = prefHandler.enumValueOrDefault(
            PrefKey.SORT_ORDER_ACCOUNTS,
            Sort.USAGES
        )

    val List<FullAccount>.withNaturalSort: List<FullAccount>
        get() = if (sortOrderAccounts == Sort.LABEL) {
            val (aggregates, nonAggregates) = partition { it.isAggregate }
            nonAggregates.safeSortedWith(compareBy(getNaturalComparator()) { it.label }) +
                aggregates
        } else {
            this
        }

    fun headerData(account: PageAccount, v2: Boolean) = buildHeaderData(account, v2)

    fun budgetData(account: PageAccount): Flow<BudgetData?> =
        if (licenceHandler.hasTrialAccessTo(ContribFeature.BUDGET)) {
            when {
                account.id != 0L -> account.id.toString()

                // real account or legacy aggregate
                account.accountGrouping == AccountGrouping.CURRENCY -> account.currency

                else -> null
            }?.let { accountSegment ->
                contentResolver.observeQuery(
                    uri = BaseTransactionProvider.defaultBudgetAllocationUri(
                        accountSegment,
                        account.grouping
                    )
                ).map { it }
                    .mapToListWithExtra {
                        BudgetRow(
                            headerId = Grouping.groupId(
                                it.getInt(KEY_YEAR),
                                it.getInt(KEY_SECOND_GROUP)
                            ),
                            amount = it.getLongOrNull(KEY_BUDGET),
                            rollOverPrevious = it.getLongOrNull(KEY_BUDGET_ROLLOVER_PREVIOUS),
                            oneTime = it.getInt(KEY_ONE_TIME) == 1
                        )
                    }.map {
                        BudgetData(it.first.getLong(KEY_BUDGETID), it.second)
                    }
            } ?: emptyFlow()
        } else {
            emptyFlow()
        }

    fun sumInfo(account: PageAccount) = sums.getValue(account)

    suspend fun performPersistGrouping(grouping: Grouping) {
        withContext(coroutineContext()) {
            if (selectedAccountId.value == DataBaseAccount.HOME_AGGREGATE_ID) {
                prefHandler.putString(GROUPING_AGGREGATE, grouping.name)
                triggerAccountListRefresh()
            } else {
                repository.setGrouping(selectedAccountId.value, grouping)
            }
        }
    }

    suspend fun performPersistSort(transactionSort: TransactionSort) {
        withContext(coroutineContext()) {
            if (selectedAccountId.value == DataBaseAccount.HOME_AGGREGATE_ID) {
                persistSortDirectionHomeAggregate(transactionSort)
            } else {
                repository.setSort(selectedAccountId.value, transactionSort)
            }
        }
    }

    private fun persistSortDirectionHomeAggregate(transactionSort: TransactionSort) {
        prefHandler.putString(SORT_BY_AGGREGATE, transactionSort.column)
        prefHandler.putString(SORT_DIRECTION_AGGREGATE, transactionSort.sortDirection.name)
        triggerAccountListRefresh()
    }

    fun triggerAccountListRefresh() {
        contentResolver.triggerAccountListRefresh()
    }

    fun linkTransfer(itemIds: LongArray) = liveData(context = coroutineContext()) {
        emit(
            runCatching {
                check(
                    contentResolver.update(
                        TRANSACTIONS_URI.buildUpon()
                            .appendPath(URI_SEGMENT_LINK_TRANSFER)
                            .appendPath(repository.getUuidForTransaction(itemIds[0]))
                            .build(),
                        ContentValues(1).apply {
                            put(KEY_UUID, repository.getUuidForTransaction(itemIds[1]))
                        },
                        null,
                        null
                    ) == 2
                )
            }
        )
    }

    fun unlinkTransfer(itemId: Long) = liveData(context = coroutineContext()) {
        emit(
            runCatching {
                check(
                    contentResolver.update(
                        ContentUris.appendId(
                            TRANSACTIONS_URI.buildUpon().appendPath(URI_SEGMENT_UNLINK_TRANSFER),
                            itemId
                        ).build(),
                        null,
                        null,
                        null
                    ) == 2
                )
            }
        )
    }

    fun transformToTransfer(transactionId: Long, transferAccount: Long) =
        liveData(context = coroutineContext()) {
            emit(
                runCatching {
                    check(
                        contentResolver.insert(
                            ContentUris.appendId(
                                ContentUris.appendId(TRANSACTIONS_URI.buildUpon(), transactionId)
                                    .appendPath(URI_SEGMENT_TRANSFORM_TO_TRANSFER),
                                transferAccount
                            )
                                .build(),
                            null
                        ) != null
                    )
                }
            )
        }

    fun deleteAccounts(accountIds: LongArray): LiveData<Result<Unit>> =
        liveData(context = coroutineContext()) {
            emit(deleteAccountsInternal(accountIds))
        }

    fun setSealed(accountId: Long, isSealed: Boolean) {
        setAccountProperty(accountId, KEY_SEALED, isSealed)
    }

    fun setExcludeFromTotals(accountId: Long, excludeFromTotals: Boolean) {
        setAccountProperty(accountId, KEY_EXCLUDE_FROM_TOTALS, excludeFromTotals)
    }

    fun setDynamicExchangeRate(accountId: Long, dynamicExchangeRate: Boolean) {
        setAccountProperty(accountId, KEY_DYNAMIC, dynamicExchangeRate)
    }

    fun setFlag(accountId: Long, flagId: Long) {
        setAccountProperty(accountId, KEY_FLAG, flagId)
    }

    private fun setAccountProperty(accountId: Long, column: String, value: Any?) {
        if (DataBaseAccount.isAggregate(accountId)) {
            CrashHandler.report(
                IllegalStateException("setBooleanProperty for $column called on aggregate account")
            )
        } else {
            viewModelScope.launch(context = coroutineContext()) {
                repository.setAccountProperty(accountId, column, value)
            }
        }
    }

    fun balanceAccount(accountId: Long, reset: Boolean): LiveData<Result<Unit>> =
        liveData(context = coroutineContext()) {
            emit(
                runCatching {
                    val args = ContentValues()
                    args.put(KEY_CR_STATUS, CrStatus.RECONCILED.name)
                    contentResolver.update(
                        TRANSACTIONS_URI,
                        args,
                        "$KEY_ACCOUNTID = ? AND $KEY_PARENTID is null AND $KEY_CR_STATUS = '${CrStatus.CLEARED.name}'",
                        arrayOf(accountId.toString())
                    )
                    if (reset) {
                        reset(
                            account = repository.loadAccount(accountId)!!,
                            filter = CrStatusCriterion(listOf(CrStatus.RECONCILED)),
                            handleDelete = EXPORT_HANDLE_DELETED_UPDATE_BALANCE,
                            helperComment = null
                        )
                    }
                    Unit
                }
            )
        }

    fun undeleteTransactions(itemIds: List<Long>): LiveData<Int> =
        liveData(context = coroutineContext()) {
            emit(
                itemIds.count {
                    try {
                        repository.undeleteTransaction(it) > 0
                    } catch (e: SQLiteConstraintException) {
                        CrashHandler.reportWithDbSchema(contentResolver, e)
                        false
                    }
                }
            )
        }

    val cloneAndRemapProgress: LiveData<Pair<Int, Int>>
        field = MutableLiveData<Pair<Int, Int>>()

    private fun RepositoryTransaction.clone(): RepositoryTransaction {
        fun Transaction.clone(uuid: String) =
            copy(id = 0, uuid = uuid, crStatus = CrStatus.UNRECONCILED)

        val uuid = generateUuid()
        return copy(
            data = data.clone(uuid),
            transferPeer = transferPeer?.clone(uuid),
            splitParts = splitParts?.map {
                it.clone()
            }
        )
    }

    fun cloneAndRemap(
        transactionIds: List<Long>,
        column: String,
        value: Long,
        updateValueDate: Boolean = false,
        preserveAmountSigns: Boolean = false
    ) {
        viewModelScope.launch(coroutineDispatcher) {
            var successCount = 0
            var failureCount = 0
            for (id in transactionIds) {
                val transaction = repository.loadTransaction(id).clone()
                val clone = repository.createTransaction(transaction)
                val update = remapDo(
                    listOf(clone.id),
                    column,
                    value,
                    updateValueDate,
                    preserveAmountSigns
                )

                if (update > 0) {
                    repository.saveTagsForTransaction(
                        repository.loadTagsForTransaction(id).map { it.id }.toLongArray(),
                        clone.id
                    )
                    repository.addAttachments(clone.id, repository.loadAttachments(id))
                    successCount++
                } else {
                    failureCount++
                }
                cloneAndRemapProgress.postValue(Pair(successCount, failureCount))
            }
        }
    }

    suspend fun selectedComment(id: Long): String? = withContext(coroutineDispatcher) {
        repository.loadTransaction(id, withTransfer = false).data.comment
    }

    suspend fun setSelectedComment(ids: List<Long>, comment: String): Int =
        withContext(coroutineDispatcher) {
            if (ids.isEmpty()) return@withContext 0
            contentResolver.update(
                TRANSACTIONS_URI,
                ContentValues(1).apply { put(KEY_COMMENT, comment.takeIf { it.isNotEmpty() }) },
                buildRemapSelection(ids, KEY_COMMENT),
                null
            )
        }

    fun remap(
        transactionIds: List<Long>,
        column: String,
        value: Long,
        updateValueDate: Boolean = false,
        preserveAmountSigns: Boolean = false
    ): LiveData<Int> =
        liveData(context = coroutineDispatcher) {
            emit(
                run {
                    remapDo(transactionIds, column, value, updateValueDate, preserveAmountSigns)
                }
            )
        }

    private fun remapDo(
        transactionIds: List<Long>,
        column: String,
        value: Long,
        updateValueDate: Boolean = false,
        preserveAmountSigns: Boolean = false
    ): Int {
        if (transactionIds.isEmpty()) return 0
        return when (column) {
            KEY_AMOUNT -> remapAmount(transactionIds, value, preserveAmountSigns)

            KEY_DATE if !updateValueDate -> remapDateWithoutValueDate(
                buildRemapSelection(transactionIds, column),
                value
            )

            else -> remapColumn(
                buildRemapSelection(transactionIds, column),
                column,
                value
            )
        }
    }

    private fun buildRemapSelection(transactionIds: List<Long>, column: String): String {
        val list = transactionIds.joinToString()
        var selection = "$KEY_ROWID IN ($list)"
        if (column == KEY_ACCOUNTID) {
            selection += " OR $KEY_PARENTID IN ($list)"
        }
        if (column == KEY_CATID || column == KEY_DATE || column == KEY_COMMENT) {
            selection += " OR $KEY_TRANSFER_PEER IN ($list)"
        }
        return selection
    }

    private fun remapAmount(transactionIds: List<Long>, value: Long, preserveSigns: Boolean): Int =
        contentResolver.call(
            DUAL_URI,
            METHOD_REMAP_AMOUNT,
            null,
            Bundle().apply {
                putLongArray(KEY_TRANSACTION_IDS, transactionIds.toLongArray())
                putLong(KEY_AMOUNT, value)
                putBoolean(KEY_PRESERVE_AMOUNT_SIGNS, preserveSigns)
            }
        )!!.getInt(KEY_RESULT)

    private fun remapDateWithoutValueDate(selection: String, value: Long): Int {
        val cashAccountType = repository.findAccountType(PREDEFINED_NAME_CASH)
        val cashTypeId = cashAccountType?.id ?: -1L
        val dateValue = value.takeIf { it != NULL_ITEM_ID }

        val cashSelection =
            """($selection) AND $KEY_ACCOUNTID IN (SELECT $KEY_ROWID FROM $TABLE_ACCOUNTS WHERE $KEY_TYPE = $cashTypeId)"""
        val cashUpdate = contentResolver.update(
            TRANSACTIONS_URI,
            ContentValues().apply {
                put(KEY_DATE, dateValue)
                put(KEY_VALUE_DATE, dateValue)
            },
            cashSelection,
            null
        )
        val nonCashSelection =
            """($selection) AND $KEY_ACCOUNTID NOT IN (SELECT $KEY_ROWID FROM $TABLE_ACCOUNTS WHERE $KEY_TYPE = $cashTypeId)"""
        val nonCashUpdate = contentResolver.update(
            TRANSACTIONS_URI,
            ContentValues().apply {
                put(KEY_DATE, dateValue)
            },
            nonCashSelection,
            null
        )
        return cashUpdate + nonCashUpdate
    }

    private fun remapColumn(selection: String, column: String, value: Long): Int =
        contentResolver.update(
            TRANSACTIONS_URI,
            ContentValues().apply {
                put(column, value.takeIf { it != NULL_ITEM_ID })
                if (column == KEY_DATE) {
                    put(KEY_VALUE_DATE, value.takeIf { it != NULL_ITEM_ID })
                }
            },
            selection,
            null
        )

    fun tag(transactionIds: List<Long>, tagList: ArrayList<Tag>, replace: Boolean) {
        val tagIds = tagList.map { tag -> tag.id }
        viewModelScope.launch(coroutineDispatcher) {
            for (id in transactionIds) {
                contentResolver.call(
                    DUAL_URI,
                    METHOD_SAVE_TRANSACTION_TAGS,
                    null,
                    Bundle().apply {
                        putBoolean(KEY_REPLACE, replace)
                        putLong(KEY_TRANSACTIONID, id)
                        putLongArray(KEY_TAGLIST, tagIds.toLongArray())
                    }
                )
            }
        }
    }

    fun toggleCrStatus(id: Long) {
        selectionState.unselect { it.id == id }
        viewModelScope.launch(coroutineDispatcher) {
            contentResolver.update(
                TRANSACTIONS_URI
                    .buildUpon()
                    .appendPath(id.toString())
                    .appendPath(URI_SEGMENT_TOGGLE_CRSTATUS)
                    .build(),
                null,
                null,
                null
            )
        }
    }

    suspend fun setCrStatus(itemIds: List<Long>, status: CrStatus): Int {
        require(status == CrStatus.CLEARED || status == CrStatus.UNRECONCILED) {
            "setCrStatus only supports CLEARED and UNRECONCILED, got $status"
        }
        if (itemIds.isEmpty()) return 0
        val sourceStatus = if (status == CrStatus.CLEARED) {
            CrStatus.UNRECONCILED
        } else {
            CrStatus.CLEARED
        }
        return viewModelScope.async(coroutineDispatcher) {
            contentResolver.update(
                TRANSACTIONS_URI,
                ContentValues(1).apply {
                    put(KEY_CR_STATUS, status.name)
                },
                "$KEY_ROWID IN (${itemIds.joinToString()}) AND $KEY_CR_STATUS = ?",
                arrayOf(sourceStatus.name)
            )
        }.await()
    }

    fun split(ids: LongArray) = liveData(context = coroutineContext()) {
        emit(repository.groupToSplitTransaction(ids))
    }

    fun revokeSplit(id: Long) = liveData(context = coroutineContext()) {
        val values = ContentValues(1).apply {
            put(KEY_ROWID, id)
        }
        if (contentResolver.update(
                UNSPLIT_URI,
                values,
                null,
                null
            ) > 0
        ) {
            emit(ResultUnit)
        } else {
            emit(Result.failure(Exception()))
        }
    }

    @Suppress("ComplexCondition")
    fun canLinkSelection(): Boolean {
        val selection = selectionState.value
        if (selection.size != 2 || selection.any {
                it.isSplit || it.isTransfer || it.crStatus == CrStatus.VOID
            }
        ) {
            return false
        }
        val (transaction1, transaction2) = selection
        return transaction1.accountId != transaction2.accountId && (
            transaction1.amount.amountMinor == -transaction2.amount.amountMinor ||
                transaction1.amount.currencyUnit.code !=
                transaction2.amount.currencyUnit.code
            )
    }

    override fun onCleared() {
        pagerCache.values.forEach { it.factory.clear() }
    }

    fun unarchive(id: Long) {
        viewModelScope.launch(coroutineContext()) {
            repository.unarchive(id)
        }
    }

    suspend fun resolveExtraInfo(transaction: Transaction2): ResolvedExtraInfo? = withContext(
        Dispatchers.IO
    ) {
        runCatching {
            if (transaction.isTrade) {
                repository.loadTrade(transaction.id)?.let { ResolvedExtraInfo.Trade(it) }
            } else if (transaction.isSplit) {
                repository.calculateSplitSummary(transaction.id)
                    ?.let { ResolvedExtraInfo.Split(it) }
            } else {
                null
            }
        }.onFailure {
            CrashHandler.report(it)
        }.getOrNull()
    }

    fun print(account: PageAccount, whereFilter: Criterion?) {
        viewModelScope.launch(coroutineContext()) {
            publishPdfResult(
                AppDirHelper.checkAppDir(getApplication()).mapCatching {
                    val colorSource = enumValueOrDefault(
                        dataStore.data.first()[
                            prefHandler.getStringPreferencesKey(
                                PrefKey.TRANSACTION_AMOUNT_COLOR_SOURCE
                            )
                        ],
                        ColorSource.TYPE
                    )
                    pdfPrinter.print(localizedContext, account, it, whereFilter, colorSource)
                }
            )
        }
    }

    fun printBalanceSheet() {
        viewModelScope.launch(coroutineContext()) {
            publishPdfResult(
                AppDirHelper.checkAppDir(getApplication()).mapCatching {
                    val (date, accounts) = accountsForBalanceSheet.first()
                    balanceSheetPdfGenerator.generatePdf(
                        context = localizedContext,
                        destDir = it,
                        data = accounts.partitionByAccountType(),
                        date = date,
                        debts = debtSum.first()
                    )
                }
            )
        }
    }

    val banks: StateFlow<List<Bank>> by lazy {
        repository.loadBanks().stateIn(
            viewModelScope,
            SharingStarted.Lazily,
            emptyList()
        )
    }

    suspend fun checkSealedStatus(itemIds: List<Long>, withTransfer: Boolean) =
        repository.checkSealedStatus(itemIds, withTransfer)

    suspend fun checkSealedStatus(accountId: Long) = repository.checkSealedStatus(accountId)

    suspend fun checkTransferAccountOfSplitParts(itemIds: List<Long>) =
        repository.checkTransferAccountOfSplitParts(itemIds)

    companion object {
        fun prefNameForCriteriaLegacy(accountId: Long) = "filter_%s_$accountId"
        fun prefNameForCriteria(accountId: Long) = "filter_$accountId"
    }
}

internal fun combineDashboardPeriod(filter: Criterion?, period: DateCriterion?): Criterion? = when {
    period == null -> filter
    filter == null -> period
    else -> AndCriterion(setOf(filter, period))
}
