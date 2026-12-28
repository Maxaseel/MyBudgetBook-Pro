package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.viewModelScope
import app.cash.copper.flow.mapToOne
import app.cash.copper.flow.observeQuery
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.budgetAllocationQueryUri
import com.maxaseel.mybudgetpro.db2.findAccountByUuid
import com.maxaseel.mybudgetpro.db2.importBudget
import com.maxaseel.mybudgetpro.db2.sumLoaderForBudget
import com.maxaseel.mybudgetpro.model2.BudgetExport
import com.maxaseel.mybudgetpro.provider.DatabaseConstants.thisYearOfWeekStart
import com.maxaseel.mybudgetpro.provider.KEY_BUDGET
import com.maxaseel.mybudgetpro.provider.KEY_SUM_EXPENSES
import com.maxaseel.mybudgetpro.provider.filter.FilterPersistence
import com.maxaseel.mybudgetpro.provider.filter.SimpleCriterion
import com.maxaseel.mybudgetpro.provider.filter.asSimpleList
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.sync.GenericAccountService
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.enumValueOrDefault
import com.maxaseel.mybudgetpro.viewmodel.BudgetViewModel2.Companion.aggregateNeutralPrefKey
import com.maxaseel.mybudgetpro.viewmodel.data.Budget
import com.maxaseel.mybudgetpro.viewmodel.data.getLabelForBudgetType
import timber.log.Timber
import com.maxaseel.mybudgetpro.db2.loadBudgetProgress
import com.maxaseel.mybudgetpro.model.Grouping as BudgetGrouping
import com.maxaseel.mybudgetpro.provider.DatabaseConstants
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BudgetListViewModel(application: Application) : BudgetViewModel(application) {
    private val groupingSortKey = stringPreferencesKey("budgetListGrouping")

    enum class Grouping(val commandId: Int) {
        Account(R.id.GROUPING_BUDGETS_ACCOUNT_COMMAND),
        Grouping(R.id.GROUPING_BUDGETS_GROUPING_COMMAND)
    }

    sealed interface ImportInfo {
        val uuid: String
    }

    data class Importable(
        override val uuid: String,
        val budget: BudgetExport,
        val accountId: Long
    ) : ImportInfo

    data class NotImportable(override val uuid: String, val title: String) : ImportInfo

    private val _importInfo = MutableStateFlow<Pair<String, List<ImportInfo>>?>(null)
    val importInfo: StateFlow<Pair<String, List<ImportInfo>>?> = _importInfo.asStateFlow()

    fun grouping() = dataStore.data.map { preferences ->
        enumValueOrDefault(preferences[groupingSortKey], Grouping.Account)
    }

    suspend fun setGrouping(grouping: Grouping) {
        dataStore.edit {
            it[groupingSortKey] = grouping.name
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val dataGrouped: StateFlow<Pair<Grouping, List<Pair<String, List<Budget>>>>> by lazy {
        dataStore.data.map { preferences ->
            enumValueOrDefault(preferences[groupingSortKey], Grouping.Account)
        }.flatMapLatest { grouping ->
            data.map {
                grouping to if (grouping == Grouping.Account) {
                    it.groupBy { it.accountId }
                        .values
                        .sortedWith(
                            compareBy(
                                { it.first().accountId < 0 },
                                { it.first().accountName }
                            )
                        )
                        .map {
                            it.first().label(localizedContext) to it
                        }
                } else {
                    it.groupBy { it.grouping }
                        .toSortedMap()
                        .values
                        .map {
                            localizedContext.getString(
                                it.first().grouping.getLabelForBudgetType()
                            ) to
                                it
                        }
                }
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribedWithTimeout,
            Grouping.Account to emptyList()
        )
    }

    fun budgetCriteria(budget: Budget): Flow<List<SimpleCriterion<*>>> = FilterPersistence(
        dataStore,
        prefNameForCriteria(budget.id),
        viewModelScope
    ).whereFilter.map { it.asSimpleList }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun budgetAmounts(budget: Budget): Flow<Pair<Long, Long>> =
        combine(budgetCriteria(budget), dataStore.data) { _, data -> data }
            .map {
                it[aggregateNeutralPrefKey(budget.id)] == true
            }.flatMapLatest { aggregateNeutral ->
                Timber.d("(Re)Loading, %d", budget.id)
                val (sumUri, sumSelection, sumSelectionArguments) = repository.sumLoaderForBudget(
                    budget,
                    aggregateNeutral,
                    null
                )

                val allocationUri = budgetAllocationQueryUri(
                    budget.id,
                    if (budget.grouping ==
                        com.maxaseel.mybudgetpro.model.Grouping.NONE
                    ) {
                        null
                    } else {
                        thisYearOfWeekStart
                    },
                    budget.grouping.queryArgumentForThisSecond
                )

                combine(
                    contentResolver.observeQuery(
                        sumUri,
                        arrayOf(KEY_SUM_EXPENSES),
                        sumSelection,
                        sumSelectionArguments,
                        null,
                        true
                    )
                        .mapToOne { it.getLong(KEY_SUM_EXPENSES) },
                    contentResolver.observeQuery(allocationUri, projection = arrayOf(KEY_BUDGET))
                        .mapToOne(0) {
                            it.getLong(0)
                        }
                ) { spent, allocated ->
                    Timber.d("Emitting, %d", budget.id)
                    spent to allocated
                }
            }

    internal suspend fun projectedBudgetRemainders(
        budgets: List<Budget>,
        start: LocalDate,
        end: LocalDate,
        today: LocalDate
    ): List<Long> = withContext(Dispatchers.IO) {
        val first = maxOf(start, today.plusDays(1))
        if (first > end) return@withContext emptyList()
        val periods = mutableMapOf<BudgetGrouping, Set<Pair<Int, Int>>>()
        budgets.flatMap { budget ->
            if (budget.grouping == BudgetGrouping.NONE) {
                if (budget.start == null || budget.end == null ||
                    budget.start > end || budget.end < first
                ) emptyList()
                else listOfNotNull(repository.loadBudgetProgress(budget.id, null)?.remainingBudget)
            } else {
                periods.getOrPut(budget.grouping) { budgetPeriods(budget.grouping, first, end) }
                    .mapNotNull { period ->
                        repository.loadBudgetProgress(budget.id, period)
                            ?.takeIf { it.groupInfo.duration.end >= first && it.allocated > 0 }
                            ?.remainingBudget
                    }
            }
        }
    }

    private fun budgetPeriods(
        grouping: BudgetGrouping,
        first: LocalDate,
        end: LocalDate
    ): Set<Pair<Int, Int>> = buildSet {
        var day = first
        while (day <= end) {
            val epoch = day.atStartOfDay(ZoneId.systemDefault()).toEpochSecond().toString()
            val (year, second) = with(DatabaseConstants) {
                when (grouping) {
                    BudgetGrouping.DAY -> yearForColumn(epoch) to dayForColumn(epoch)
                    BudgetGrouping.WEEK -> yearOfWeekStartForColumn(epoch) to weekForColumn(epoch)
                    BudgetGrouping.MONTH -> yearOfMonthStartForColumn(epoch) to monthForColumn(epoch)
                    BudgetGrouping.YEAR -> yearOfYearStartForColumn(epoch) to "0"
                    BudgetGrouping.NONE -> error("Fixed budgets have no recurring period")
                }
            }
            contentResolver.query(TransactionProvider.DUAL_URI, arrayOf(year, second),
                null, null, null)?.use { if (it.moveToFirst()) add(it.getInt(0) to it.getInt(1)) }
            day = day.plusDays(1)
        }
    }

    val allBudgets
        get() = dataGrouped.value.second.flatMap { it.second }

    fun importBudgets(accountName: String) {
        viewModelScope.launch(context = coroutineContext()) {
            GenericAccountService.getSyncBackendProvider(localizedContext, accountName)
                .mapCatching { backend ->
                    val allBudgets = allBudgets
                    val budgets = backend.budgets
                    accountName to
                        budgets.filter { remote ->
                            allBudgets.none { local -> local.uuid == remote.first }
                        }.map { (uuid, budget) ->
                            budget.accountUuid?.let {
                                repository.findAccountByUuid(it)?.let {
                                    Importable(uuid, budget, it)
                                } ?: NotImportable(uuid, budget.title)
                            } ?: Importable(uuid, budget, 0L)
                        }
                }.onSuccess { result ->
                    _importInfo.update { result }
                }.onFailure {
                    CrashHandler.report(it)
                }
        }
    }

    fun importDialogDismissed() {
        _importInfo.update {
            null
        }
    }

    fun importBudgetsDo(uuids: List<String>) {
        importInfo.value?.let { (accountName, list) ->
            val budgetsToImport = list
                .filterIsInstance<Importable>()
                .filter { uuids.contains(it.uuid) }
            viewModelScope.launch(context = coroutineContext()) {
                budgetsToImport.forEach {
                    val budgetId = repository.importBudget(it.budget, 0, it.accountId, it.uuid)
                    setBudgetSynced(budgetId, it.accountId, prefHandler, accountName)
                }
            }
        }
        importDialogDismissed()
    }
}
