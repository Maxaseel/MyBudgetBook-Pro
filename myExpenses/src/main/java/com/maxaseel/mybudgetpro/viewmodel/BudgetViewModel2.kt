package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import android.content.ContentProviderOperation
import android.content.ContentValues
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import app.cash.copper.flow.mapToOne
import app.cash.copper.flow.observeQuery
import arrow.core.Tuple5
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.SortDelegate
import com.maxaseel.mybudgetpro.db2.budgetAllocationQueryUri
import com.maxaseel.mybudgetpro.db2.deleteBudget
import com.maxaseel.mybudgetpro.db2.getCategoryInfoList
import com.maxaseel.mybudgetpro.db2.getMethod
import com.maxaseel.mybudgetpro.db2.getPartyName
import com.maxaseel.mybudgetpro.db2.getTag
import com.maxaseel.mybudgetpro.db2.getUuidForAccount
import com.maxaseel.mybudgetpro.db2.importBudget
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.model.sort.Sort
import com.maxaseel.mybudgetpro.model2.BudgetAllocationExport
import com.maxaseel.mybudgetpro.model2.BudgetExport
import com.maxaseel.mybudgetpro.model2.CategoryPath
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNT_UUID
import com.maxaseel.mybudgetpro.provider.KEY_BUDGET
import com.maxaseel.mybudgetpro.provider.KEY_BUDGETID
import com.maxaseel.mybudgetpro.provider.KEY_BUDGET_ROLLOVER_NEXT
import com.maxaseel.mybudgetpro.provider.KEY_BUDGET_ROLLOVER_PREVIOUS
import com.maxaseel.mybudgetpro.provider.KEY_CATID
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DESCRIPTION
import com.maxaseel.mybudgetpro.provider.KEY_END
import com.maxaseel.mybudgetpro.provider.KEY_GROUPING
import com.maxaseel.mybudgetpro.provider.KEY_IS_DEFAULT
import com.maxaseel.mybudgetpro.provider.KEY_ONE_TIME
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SECOND_GROUP
import com.maxaseel.mybudgetpro.provider.KEY_START
import com.maxaseel.mybudgetpro.provider.KEY_TITLE
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.KEY_YEAR
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.AccountCriterion
import com.maxaseel.mybudgetpro.provider.filter.CategoryCriterion
import com.maxaseel.mybudgetpro.provider.filter.CrStatusCriterion
import com.maxaseel.mybudgetpro.provider.filter.FilterPersistence
import com.maxaseel.mybudgetpro.provider.filter.MethodCriterion
import com.maxaseel.mybudgetpro.provider.filter.PayeeCriterion
import com.maxaseel.mybudgetpro.provider.filter.TagCriterion
import com.maxaseel.mybudgetpro.provider.filter.asSet
import com.maxaseel.mybudgetpro.provider.getBoolean
import com.maxaseel.mybudgetpro.provider.getEnum
import com.maxaseel.mybudgetpro.provider.getIntOrNull
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getLongOrNull
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringOrNull
import com.maxaseel.mybudgetpro.provider.useAndMapToList
import com.maxaseel.mybudgetpro.sync.GenericAccountService
import com.maxaseel.mybudgetpro.util.GroupingInfo
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.viewmodel.data.Budget
import com.maxaseel.mybudgetpro.viewmodel.data.BudgetAllocation
import com.maxaseel.mybudgetpro.viewmodel.data.Category
import com.maxaseel.mybudgetpro.widget.BudgetWidget
import com.maxaseel.mybudgetpro.widget.WIDGET_LIST_DATA_CHANGED
import com.maxaseel.mybudgetpro.widget.updateWidgets

class BudgetViewModel2(application: Application, savedStateHandle: SavedStateHandle) :
    DistributionViewModelBase<Budget>(application, savedStateHandle) {

    private val editRollOver = mutableStateOf(false)
    private var duringRollOverSave = false
    fun startRollOverEdit(): Boolean {
        if (duringRollOverSave) return false
        editRollOver.value = true
        return true
    }

    fun stopRollOverEdit() {
        editRollOver.value = false
    }

    val duringRollOverEdit: Boolean
        get() = editRollOver.value

    val editRollOverMap = SnapshotStateMap<Long, Long>()

    private val _allocatedOnly = MutableStateFlow(false)

    fun setAllocatedOnly(newValue: Boolean) {
        _allocatedOnly.tryEmit(newValue)
    }

    val allocatedOnly: Boolean
        get() = _allocatedOnly.value

    private lateinit var budgetFlow: Flow<BudgetAllocation>
    lateinit var categoryTreeForBudget: Flow<Category>

    val sum: StateFlow<Long> by lazy {
        sums.map { it.second }.stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, 0)
    }

    val sortOrder by lazy {
        MutableStateFlow(sortDelegate.currentSortOrder)
    }

    val sortDelegate by lazy {
        SortDelegate(
            defaultSortOrder = Sort.ALLOCATED,
            prefKey = PrefKey.SORT_ORDER_BUDGET_CATEGORIES,
            options = arrayOf(Sort.LABEL, Sort.ALLOCATED, Sort.SPENT, Sort.AVAILABLE),
            prefHandler = prefHandler
        )
    }

    fun setSortOrder(sort: Sort) {
        prefHandler.putString(sortDelegate.prefKey, sort.name)
        sortOrder.value = sort
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun initWithBudget(budgetId: Long, groupingYear: Int, groupingSecond: Int) {
        viewModelScope.launch {
            contentResolver.observeQuery(
                uri = BaseTransactionProvider.budgetUri(budgetId),
                notifyForDescendants = true
            ).mapToOne(mapper = repository.budgetCreatorFunction).collect { budget ->
                publishAccountInfo(budget)
                if (groupingInfo == null) {
                    if (groupingYear == 0 && groupingSecond == 0) {
                        setGrouping(budget.grouping)
                    } else {
                        groupingInfo = GroupingInfo(budget.grouping, groupingYear, groupingSecond)
                    }
                }
            }
        }

        viewModelScope.launch {
            FilterPersistence(
                dataStore,
                BudgetViewModel.prefNameForCriteria(budgetId),
                viewModelScope
            ).whereFilter.collect(::publishWhereFilter)
        }

        budgetFlow = groupingInfoFlow.filterNotNull().flatMapLatest { info ->
            contentResolver.observeQuery(budgetAllocationQueryUri(budgetId, info))
                .mapToOne(BudgetAllocation.EMPTY, mapper = BudgetAllocation.Companion::fromCursor)
        }

        categoryTreeForBudget = combine(
            accountInfo.filterNotNull(),
            aggregateNeutral,
            _allocatedOnly,
            groupingInfoFlow.filterNotNull(),
            whereFilter
        ) { accountInfo, aggregateNeutral, allocatedOnly, grouping, whereFilter ->
            Tuple5(
                accountInfo,
                aggregateNeutral,
                allocatedOnly,
                grouping,
                whereFilter
            )
        }.combine(budgetFlow) { tuple, budget -> tuple to budget }
            .flatMapLatest { (tuple, budget) ->
                val (accountInfo, aggregateNeutral, allocatedOnly, grouping, whereFilter) = tuple
                categoryTreeWithSum(
                    accountInfo = accountInfo,
                    isIncome = false,
                    aggregateNeutral = aggregateNeutral,
                    groupingInfo = grouping,
                    whereFilter = whereFilter,
                    keepCriterion = if (allocatedOnly) {
                        { !(it.budget == BudgetAllocation.EMPTY && it.sum == 0L) }
                    } else {
                        null
                    }
                ).map { it.copy(budget = budget) }
            }
    }

    override fun dateFilterClause(groupingInfo: GroupingInfo): String? =
        if (groupingInfo.grouping == Grouping.NONE) {
            accountInfo.value?.durationAsSqlFilter()
        } else {
            super.dateFilterClause(groupingInfo)
        }

    override val defaultDisplayTitle: String?
        get() = accountInfo.value?.durationPrettyPrint()

    private val GroupingInfo.asContentValues: ContentValues
        get() = ContentValues().also {
            if (grouping != Grouping.NONE) {
                it.put(KEY_YEAR, year)
                it.put(KEY_SECOND_GROUP, second)
            }
        }

    fun updateBudget(budgetId: Long, categoryId: Long, amount: Money, oneTime: Boolean) {
        groupingInfo?.also {
            val contentValues = it.asContentValues.apply {
                put(KEY_BUDGET, amount.amountMinor)
                if (it.grouping != Grouping.NONE) {
                    put(KEY_ONE_TIME, oneTime)
                }
            }
            viewModelScope.launch(context = coroutineContext()) {
                contentResolver.update(
                    BaseTransactionProvider.budgetAllocationUri(budgetId, categoryId),
                    contentValues,
                    null,
                    null
                )
            }
        } ?: run {
            CrashHandler.report(Exception("Trying to update budget while groupingInfo is not set"))
        }
    }

    fun deleteBudget(budgetId: Long) = liveData(context = coroutineContext()) {
        emit(repository.deleteBudget(budgetId) == 1)
    }

    fun rollOverClear() {
        viewModelScope.launch(context = coroutineContext()) {
            val budget = accountInfo.value!!
            val selection =
                "$KEY_BUDGETID = ? AND $KEY_YEAR = ? AND $KEY_SECOND_GROUP = ?"
            val nextGrouping = nextGrouping()!!
            val ops = arrayListOf(
                ContentProviderOperation.newUpdate(TransactionProvider.BUDGET_ALLOCATIONS_URI)
                    .withSelection(
                        selection,
                        arrayOf(
                            budget.id.toString(),
                            groupingInfo!!.year.toString(),
                            groupingInfo!!.second.toString()
                        )
                    )
                    .withValues(ContentValues().apply { putNull(KEY_BUDGET_ROLLOVER_NEXT) })
                    .build(),
                ContentProviderOperation.newUpdate(TransactionProvider.BUDGET_ALLOCATIONS_URI)
                    .withSelection(
                        selection,
                        arrayOf(
                            budget.id.toString(),
                            nextGrouping.year.toString(),
                            nextGrouping.second.toString()
                        )
                    )
                    .withValues(ContentValues().apply { putNull(KEY_BUDGET_ROLLOVER_PREVIOUS) })
                    .build()
            )
            contentResolver.applyBatch(TransactionProvider.AUTHORITY, ops)
        }
    }

    private suspend fun saveRollOverList(rollOverList: List<Pair<Long, Long>>) {
        val budget = accountInfo.value!!
        val nextGrouping = nextGrouping()!!
        val ops = ArrayList<ContentProviderOperation>()
        rollOverList.forEach {
            val (categoryId, rollOver) = it
            val budgetAllocationUri =
                BaseTransactionProvider.budgetAllocationUri(budget.id, categoryId)
            ops.add(
                ContentProviderOperation.newUpdate(budgetAllocationUri)
                    .withValues(
                        groupingInfo!!.asContentValues.apply {
                            put(KEY_BUDGET_ROLLOVER_NEXT, rollOver)
                        }
                    ).build()
            )
            ops.add(
                ContentProviderOperation.newUpdate(budgetAllocationUri)
                    .withValues(
                        nextGrouping.asContentValues.apply {
                            put(KEY_BUDGET_ROLLOVER_PREVIOUS, rollOver)
                        }
                    ).build()
            )
        }
        val updateCount =
            contentResolver.applyBatch(TransactionProvider.AUTHORITY, ops).sumOf { it.count!! }
        if (updateCount != rollOverList.size * 2) {
            CrashHandler.throwOrReport(
                "Expected update count 2 times ${rollOverList.size}, but actual is $updateCount"
            )
        }
    }

    fun rollOverTotal() {
        viewModelScope.launch(context = coroutineContext()) {
            val tree = categoryTreeForBudget.first()
            if (tree.hasRolloverNext) {
                CrashHandler.throwOrReport("Rollovers already exist")
            } else {
                saveRollOverList(
                    listOf(
                        0L to tree.budget.totalAllocated + sum.value
                    )
                )
            }
        }
    }

    fun rollOverCategories() {
        viewModelScope.launch(context = coroutineContext()) {
            val tree = categoryTreeForBudget.first()
            if (tree.hasRolloverNext) {
                CrashHandler.throwOrReport("Rollovers already exist")
            } else {
                saveRollOverList(
                    tree.children.mapNotNull { category ->
                        (category.budget.totalAllocated + category.aggregateSum).takeIf { it != 0L }
                            ?.let {
                                category.id to it
                            }
                    }
                )
            }
        }
    }

    fun rollOverSave() {
        duringRollOverSave = true
        viewModelScope.launch(context = coroutineContext()) {
            saveRollOverList(editRollOverMap.toList())
            duringRollOverSave = false
            editRollOverMap.clear()
        }
    }

    override val aggregateNeutralPrefKey by lazy {
        aggregateNeutralPrefKey(savedStateHandle[KEY_ROWID]!!)
    }

    override suspend fun persistAggregateNeutral(aggregateNeutral: Boolean) {
        super.persistAggregateNeutral(aggregateNeutral)
        updateWidgets(getApplication(), BudgetWidget::class.java, WIDGET_LIST_DATA_CHANGED)
    }

    override val withIncomeSum = false

    fun exportBudget(accountName: String? = null) {
        val budget = accountInfo.value!!
        val budgetId = budget.id
        val accountName = accountName ?: getSyncAccountName(budget) ?: return
        viewModelScope.launch(context = coroutineContext()) {
            GenericAccountService.getSyncBackendProvider(localizedContext, accountName)
                .mapCatching { backend ->
                    contentResolver.query(
                        BaseTransactionProvider.budgetUri(budgetId),
                        null,
                        null,
                        null,
                        null
                    )?.use {
                        if (it.moveToFirst()) {
                            val grouping: Grouping = it.getEnum(KEY_GROUPING, Grouping.NONE)
                            val criteria = whereFilter.value.asSet
                            it.getString(KEY_UUID) to BudgetExport(
                                title = it.getString(KEY_TITLE),
                                description = it.getString(KEY_DESCRIPTION),
                                grouping = grouping,
                                accountUuid = it.getStringOrNull(KEY_ACCOUNT_UUID),
                                currency = it.getString(KEY_CURRENCY),
                                start = if (grouping ==
                                    Grouping.NONE
                                ) {
                                    it.getString(KEY_START)
                                } else {
                                    null
                                },
                                end = if (grouping ==
                                    Grouping.NONE
                                ) {
                                    it.getString(KEY_END)
                                } else {
                                    null
                                },
                                isDefault = it.getBoolean(KEY_IS_DEFAULT),
                                categoryFilter = criteria
                                    .filterIsInstance<CategoryCriterion>()
                                    .firstOrNull()
                                    ?.values
                                    ?.map { categoryInfo.getValue(it) },
                                partyFilter = criteria
                                    .filterIsInstance<PayeeCriterion>()
                                    .firstOrNull()
                                    ?.values
                                    ?.mapNotNull { repository.getPartyName(it) },
                                methodFilter = criteria
                                    .filterIsInstance<MethodCriterion>()
                                    .firstOrNull()
                                    ?.values
                                    ?.mapNotNull { repository.getMethod(it) },
                                statusFilter = criteria
                                    .filterIsInstance<CrStatusCriterion>()
                                    .firstOrNull()
                                    ?.values
                                    ?.map { it.name },
                                tagFilter = criteria
                                    .filterIsInstance<TagCriterion>()
                                    .firstOrNull()
                                    ?.values
                                    ?.mapNotNull { repository.getTag(it) },
                                accountFilter = criteria
                                    .filterIsInstance<AccountCriterion>()
                                    .firstOrNull()
                                    ?.values
                                    ?.mapNotNull { repository.getUuidForAccount(it) },
                                allocations = contentResolver.query(
                                    TransactionProvider.BUDGET_ALLOCATIONS_URI,
                                    arrayOf(
                                        KEY_CATID,
                                        KEY_YEAR,
                                        KEY_SECOND_GROUP,
                                        KEY_BUDGET,
                                        KEY_BUDGET_ROLLOVER_PREVIOUS,
                                        KEY_BUDGET_ROLLOVER_NEXT,
                                        KEY_ONE_TIME
                                    ),
                                    "$KEY_BUDGETID = ?",
                                    arrayOf(budgetId.toString()),
                                    null
                                )?.useAndMapToList { cursor ->
                                    BudgetAllocationExport(
                                        cursor.getLong(KEY_CATID).takeIf { it != 0L }
                                            ?.let { categoryInfo.getValue(it) },
                                        cursor.getIntOrNull(KEY_YEAR),
                                        cursor.getIntOrNull(KEY_SECOND_GROUP),
                                        cursor.getLong(KEY_BUDGET),
                                        cursor.getLongOrNull(KEY_BUDGET_ROLLOVER_PREVIOUS),
                                        cursor.getLongOrNull(KEY_BUDGET_ROLLOVER_NEXT),
                                        cursor.getBoolean(KEY_ONE_TIME)
                                    )
                                } ?: emptyList()
                            )
                        } else {
                            null
                        }
                    }?.let {
                        backend.writeBudget(it.first, it.second)
                    }
                }.fold(
                    onSuccess = {
                        setSynced(accountName)
                        it
                    },
                    onFailure = {
                        CrashHandler.report(it)
                        getString(R.string.write_fail_reason_cannot_write) + ": " + it.message
                    }
                )?.let(::publishSyncResult)
        }
    }

    fun importBudget() {
        val budget = accountInfo.value!!
        val uuid = budget.uuid ?: return
        val accountName = getSyncAccountName(budget) ?: return
        viewModelScope.launch(context = coroutineContext()) {
            GenericAccountService.getSyncBackendProvider(localizedContext, accountName)
                .mapCatching { backend ->
                    repository.importBudget(
                        backend.getBudget(uuid),
                        budget.id,
                        budget.accountId,
                        null
                    )
                }
        }
    }

    fun setSynced(accountName: String) {
        accountInfo.value?.let {
            setBudgetSynced(it.id, it.accountId, prefHandler, accountName)
        }
    }

    fun getSyncAccountName(budget: Budget) =
        if (budget.accountId > 0) {
            budget.syncAccountName
        } else {
            getSyncAccountForAggregateBudget(budget.id)
        }

    fun isSynced() = accountInfo.value?.let { budget ->
        if (budget.accountId > 0) {
            budget.syncAccountName != null &&
                prefHandler.getBoolean(KEY_BUDGET_IS_SYNCED + budget.id, false)
        } else {
            getSyncAccountForAggregateBudget(budget.id) != null
        }
    } == true

    private fun getSyncAccountForAggregateBudget(budgetId: Long) =
        prefHandler.getString(KEY_BUDGET_AGGREGATE_SYNC_ACCOUNT_NAME + budgetId, null)
            .takeIf { sync ->
                GenericAccountService.getAccounts(getApplication()).any {
                    it.name == sync
                }
            }

    val categoryInfo: Map<Long, CategoryPath> = lazyMap {
        repository.getCategoryInfoList(it) ?: emptyList()
    }

    companion object {

        fun aggregateNeutralPrefKey(budgetId: Long) =
            booleanPreferencesKey(AGGREGATE_NEUTRAL_PREF_KEY_PREFIX + budgetId)

        private const val AGGREGATE_NEUTRAL_PREF_KEY_PREFIX = "budgetAggregateNeutral_"
    }
}
