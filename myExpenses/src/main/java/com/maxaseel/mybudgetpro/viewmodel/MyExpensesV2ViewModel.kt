package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import android.content.ContentValues
import android.content.Intent
import androidx.annotation.OpenForTesting
import androidx.annotation.StringRes
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import app.cash.copper.flow.mapToList
import app.cash.copper.flow.observeQuery
import arrow.core.Tuple4
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.StartScreen
import com.maxaseel.mybudgetpro.adapter.ClearingLastPagingSourceFactory
import com.maxaseel.mybudgetpro.adapter.TradePagingSource
import com.maxaseel.mybudgetpro.compose.transactions.Action
import com.maxaseel.mybudgetpro.compose.transactions.FabStyle
import com.maxaseel.mybudgetpro.db2.RepositoryTransaction
import com.maxaseel.mybudgetpro.db2.createAccount
import com.maxaseel.mybudgetpro.db2.createDualSplitTransaction
import com.maxaseel.mybudgetpro.db2.createTransaction
import com.maxaseel.mybudgetpro.db2.entities.Transaction
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.db2.findSiblingParentId
import com.maxaseel.mybudgetpro.db2.getCategoryPath
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.db2.loadSubAccounts
import com.maxaseel.mybudgetpro.db2.loadTrade
import com.maxaseel.mybudgetpro.db2.loadTransaction
import com.maxaseel.mybudgetpro.db2.savePrice
import com.maxaseel.mybudgetpro.db2.setBalanceType
import com.maxaseel.mybudgetpro.db2.storeExchangeRate
import com.maxaseel.mybudgetpro.db2.updateAccount
import com.maxaseel.mybudgetpro.db2.updateDualSplitTransaction
import com.maxaseel.mybudgetpro.db2.updateTransaction
import com.maxaseel.mybudgetpro.dialog.MenuItem
import com.maxaseel.mybudgetpro.model.AccountFlag
import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.model.AccountGroupingKey
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.BalanceType
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.model.generateUuid
import com.maxaseel.mybudgetpro.model.sort.Sort
import com.maxaseel.mybudgetpro.model.sort.TransactionSort
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.preference.EnumPreferenceAccessor
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.preference.PreferenceAccessor
import com.maxaseel.mybudgetpro.preference.PreferenceState
import com.maxaseel.mybudgetpro.preference.enumValueOrDefault
import com.maxaseel.mybudgetpro.preference.isWebUiActive
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.GROUPING_AGGREGATE
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.HOME_AGGREGATE_ID
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.SORT_BY_AGGREGATE
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.uriBuilderForTransactionList
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.CTE_SEARCH
import com.maxaseel.mybudgetpro.provider.KEY_STATUS
import com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE
import com.maxaseel.mybudgetpro.provider.TABLE_TRANSACTIONS
import com.maxaseel.mybudgetpro.provider.QUERY_PARAMETER_INCLUDE_SUBACCOUNTS
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT_HOME_EQUIVALENT
import com.maxaseel.mybudgetpro.provider.KEY_CATID
import com.maxaseel.mybudgetpro.provider.KEY_COLOR
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_CR_STATUS
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_DISPLAY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_DYNAMIC
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PATH
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_YEAR
import com.maxaseel.mybudgetpro.provider.KEY_SECOND_GROUP
import com.maxaseel.mybudgetpro.provider.KEY_SUM_INCOME
import com.maxaseel.mybudgetpro.provider.KEY_SUM_EXPENSES
import com.maxaseel.mybudgetpro.provider.KEY_SUM_TRANSFERS
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_PEER
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_ASSET
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_CASH
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_CONTAINER
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.TransactionProvider.ACCOUNTS_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.QUERY_PARAMETER_SEARCH
import com.maxaseel.mybudgetpro.provider.mapToListCatching
import com.maxaseel.mybudgetpro.provider.triggerAccountListRefresh
import com.maxaseel.mybudgetpro.retrofit.ExchangeRateSource
import com.maxaseel.mybudgetpro.util.enumValueOrDefault
import com.maxaseel.mybudgetpro.util.epoch2LocalDate
import com.maxaseel.mybudgetpro.util.toEpoch
import com.maxaseel.mybudgetpro.util.toStartOfDayEpoch
import com.maxaseel.mybudgetpro.viewmodel.data.AggregateAccount
import com.maxaseel.mybudgetpro.viewmodel.data.CategoryRef
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount.Companion.fromCursor
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount.Companion.nest
import com.maxaseel.mybudgetpro.viewmodel.data.FundingSource
import com.maxaseel.mybudgetpro.viewmodel.data.PageAccount
import com.maxaseel.mybudgetpro.viewmodel.data.Trade
import com.maxaseel.mybudgetpro.viewmodel.data.TradeIntent
import com.maxaseel.mybudgetpro.viewmodel.data.TradeType
import com.maxaseel.mybudgetpro.viewmodel.data.Transaction2
import com.maxaseel.mybudgetpro.viewmodel.data.TransactionEditData
import com.maxaseel.mybudgetpro.viewmodel.data.TransferEditData
import com.maxaseel.mybudgetpro.viewmodel.data.mapper.TransactionMapper.mapTransaction
import timber.log.Timber

enum class AccountsScreenTab(@param:StringRes val resourceId: Int) {
    LIST(R.string.accounts),
    BALANCE_SHEET(R.string.balance_sheet)
}

@OpenForTesting
open class MyExpensesV2ViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : MyExpensesViewModel(application, savedStateHandle) {

    private val _intentEvents = MutableSharedFlow<Intent>(replay = 1)
    val intentEvents = _intentEvents.asSharedFlow()

    private val _tradeToEdit = MutableStateFlow<Trade?>(null)
    val tradeToEdit = _tradeToEdit.asStateFlow()

    private val _lastTradeFeeCategories = MutableStateFlow<List<CategoryRef>>(emptyList())
    val lastTradeFeeCategories: StateFlow<List<CategoryRef>> by lazy {
        viewModelScope.launch(coroutineDispatcher) {
            val saved = prefHandler.getString(PrefKey.LAST_TRADE_FEE_CATEGORIES)
            if (!saved.isNullOrEmpty()) {
                _lastTradeFeeCategories.value = saved.split(",")
                    .mapNotNull { it.toLongOrNull() }
                    .mapNotNull { catId ->
                        repository.getCategoryPath(catId)?.let { path -> CategoryRef(catId, path) }
                    }
            }
        }
        _lastTradeFeeCategories.asStateFlow()
    }

    fun handleIntent(intent: Intent) {
        viewModelScope.launch {
            intent.extras?.let { extras ->
                if (extras.containsKey(KEY_ROWID)) {
                    val accountId = extras.getLong(KEY_ROWID)
                    if (accountId >= 0) {
                        selectAccount(extras.getLong(KEY_ROWID))
                    } else {
                        // legacy handling from account widget
                        if (accountId == HOME_AGGREGATE_ID) {
                            setGrouping(AccountGrouping.NONE)
                        } else {
                            setGrouping(AccountGrouping.CURRENCY)
                            extras.getString(KEY_CURRENCY)?.let {
                                setFilter(currencyContext[it])
                            }
                        }
                        selectAccount(0)
                    }
                    _intentEvents.emit(intent)
                }
            }
        }
    }

    private val _activeFilter = MutableStateFlow<AccountGroupingKey?>(null)
    val activeFilter: StateFlow<AccountGroupingKey?> = _activeFilter.asStateFlow()

    private val _currentAccountsTab by lazy {
        MutableStateFlow(
            if (startScreen ==
                StartScreen.BalanceSheet
            ) {
                AccountsScreenTab.BALANCE_SHEET
            } else {
                AccountsScreenTab.LIST
            }
        )
    }

    val currentAccountsTab by lazy { _currentAccountsTab.asStateFlow() }

    val defaultAction by lazy {
        dataStore.data.map {
            it[prefHandler.getStringPreferencesKey(PrefKey.DEFAULT_ACTION)]
        }
    }

    val lastAction by lazy {
        EnumPreferenceAccessor(
            dataStore,
            stringPreferencesKey("lastAction"),
            Action.Expense,
            Action.STANDARD_ACTIONS
        )
    }

    val lastActionPortfolio by lazy {
        EnumPreferenceAccessor(
            dataStore,
            stringPreferencesKey("lastActionPortfolio"),
            Action.Buy,
            Action.PORTFOLIO_ACTIONS
        )
    }

    val fabStyle by lazy {
        dataStore.data.map {
            enumValueOrDefault(
                it[prefHandler.getStringPreferencesKey(PrefKey.FAB_STYLE)],
                FabStyle.Standard
            )
        }
    }

    val aggregateAccountBalanceType by lazy {
        EnumPreferenceAccessor(
            dataStore,
            stringPreferencesKey("aggregateAccountBalanceType"),
            BalanceType.CURRENT
        )
    }

    fun setGrouping(grouping: AccountGrouping<*>) {
        setFilter(null)
        viewModelScope.launch {
            accountGrouping.set(grouping)
        }
    }

    fun maybeResetFilter(filter: AccountGroupingKey) {
        if (_activeFilter.value != filter) {
            setFilter(null)
        }
    }

    fun setFilter(filter: AccountGroupingKey?) {
        _activeFilter.value = filter
        if (filter != null) {
            prefHandler.putString(PrefKey.UI_SCREEN_LAST_ACCOUNT_GROUP_FILTER, filter.id.toString())
        } else {
            prefHandler.remove(PrefKey.UI_SCREEN_LAST_ACCOUNT_GROUP_FILTER)
        }
    }

    fun setStartFilter() {
        Timber.d("setStartFilter")
        startFilter?.let { start ->
            availableGroupFilters.value?.let { available ->
                available.firstOrNull { it.id.toString() == start }?.let {
                    setFilter(it)
                }
            }
        }
    }

    fun navigateToGroup(filter: AccountGroupingKey?) {
        setFilter(filter)
        selectAccount(0)
    }

    fun setSortOrderAccounts(sort: Sort, isFlagFirst: Boolean) {
        viewModelScope.launch {
            prefHandler.putString(
                PrefKey.SORT_ORDER_ACCOUNTS,
                sort.name
            )
            sortByFlagFirst.set(isFlagFirst)
            contentResolver.triggerAccountListRefresh()
        }
    }

    val accountDataV2: StateFlow<Result<List<FullAccount>>?> by lazy {
        combine(
            contentResolver.observeQuery(
                uri = ACCOUNTS_URI
                    .buildUpon()
                    .appendQueryParameter(
                        TransactionProvider.QUERY_PARAMETER_FULL_PROJECTION_WITH_SUMS,
                        "now"
                    )
                    .build(),
                notifyForDescendants = true
            )
                .mapToListCatching {
                    it.fromCursor(currencyContext)
                }
                .map { result ->
                    result.map { it.nest().withNaturalSort }
                },
            getLatestPrices()
        ) { accounts, prices ->
            accounts.map { result ->
                result.map {
                    it.enrich(
                        prices,
                        currencyContext.homeCurrencyUnit
                    )
                }
            }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, null)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val accountList by lazy {
        combine(
            accountDataV2.mapNotNull { it?.getOrNull() },
            _activeFilter,
            accountGrouping.flow,
            aggregateAccountBalanceType.flow,
            dashboardAccounts
        ) { accounts, activeFilter, accountGrouping, aggregateAccountBalanceType, selectedAccounts ->
            Tuple4(accounts, if (selectedAccounts != null) null else activeFilter, accountGrouping, aggregateAccountBalanceType)
        }.flatMapLatest { (accounts, activeFilter, grouping, aggregateAccountBalanceType) ->

            combine(
                groupingMap.getValue(groupingAggregateKey(grouping, activeFilter)).flow,
                sortMap.getValue(sortAggregateKey(grouping, activeFilter)).flow
            ) { aggregateGrouping, aggregateSort ->

                val filteredByGroupFilter =
                    if (activeFilter == null || grouping == AccountGrouping.NONE) {
                        accounts
                    } else {
                        accounts.filter { account -> grouping.getGroupKey(account) == activeFilter }
                    }

                val aggregateAccountGrouping =
                    if (activeFilter != null) grouping else AccountGrouping.NONE

                val filteredByVisibility =
                    if (grouping == AccountGrouping.FLAG && activeFilter != null) {
                        filteredByGroupFilter
                    } else {
                        filteredByGroupFilter.filter { it.visible }
                    }

                val result = if (filteredByGroupFilter.size < 2) {
                    filteredByVisibility
                } else {
                    val filteredForTotals = filteredByGroupFilter.filter { !it.excludeFromTotals }
                    filteredByVisibility + AggregateAccount(
                        currencyUnit = activeFilter as? CurrencyUnit
                            ?: currencyContext.homeCurrencyUnit,
                        type = activeFilter as? AccountType ?: AccountType.CASH,
                        flag = activeFilter as? AccountFlag ?: AccountFlag.DEFAULT,
                        isSingleCurrency = filteredByVisibility.distinctBy {
                            it.currency
                        }.size == 1,
                        grouping = if (aggregateSort.column ==
                            KEY_DATE
                        ) {
                            aggregateGrouping
                        } else {
                            Grouping.NONE
                        },
                        accountGrouping = aggregateAccountGrouping,
                        sortBy = aggregateSort.column,
                        sortDirection = aggregateSort.sortDirection,
                        balanceType = aggregateAccountBalanceType,
                        equivalentOpeningBalance = filteredForTotals.sumOf {
                            it.equivalentOpeningBalance
                        },
                        equivalentCurrentBalance = filteredForTotals.sumOf {
                            it.equivalentEffectiveBalance
                        },
                        equivalentSumIncome = filteredForTotals.sumOf { it.equivalentSumIncome },
                        equivalentSumExpense = filteredForTotals.sumOf { it.equivalentSumExpense },
                        equivalentSumTransfer = filteredForTotals.sumOf {
                            it.equivalentSumTransfer
                        },
                        equivalentTotal = if (filteredForTotals.any { it.total != null }) {
                            filteredForTotals.sumOf {
                                it.equivalentTotal ?: it.equivalentCurrentBalance
                            }
                        } else {
                            null
                        }
                    ).let { aggregateAccount ->
                        if (aggregateAccountGrouping ==
                            AccountGrouping.CURRENCY
                        ) {
                            aggregateAccount.copy(
                                openingBalance = filteredForTotals.sumOf { it.openingBalance },
                                currentBalance = filteredForTotals.sumOf { it.effectiveBalance },
                                sumIncome = filteredForTotals.sumOf { it.sumIncome },
                                sumExpense = filteredForTotals.sumOf { it.sumExpense },
                                sumTransfer = filteredForTotals.sumOf { it.sumTransfer },
                                total = if (filteredForTotals.any { it.total != null }) {
                                    filteredForTotals.sumOf {
                                        it.total ?: it.currentBalance
                                    }
                                } else {
                                    null
                                }
                            )
                        } else {
                            aggregateAccount
                        }
                    }
                }
                if (result.none { it.accountId == selectedAccountId.value }) {
                    result.firstOrNull()?.let {
                        selectAccount(it.id)
                    }
                }
                result
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, emptyList())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val availableGroupFilters: StateFlow<List<AccountGroupingKey>?> by lazy {
        accountGrouping.statefulFlow.flatMapLatest { preferenceState ->
            when (preferenceState) {
                is PreferenceState.Loading -> emptyFlow()

                is PreferenceState.Loaded -> {
                    accountDataV2.map { result ->
                        result?.getOrNull()?.let { accounts ->
                            preferenceState.value.sortedGroupKeys(accounts)
                        }
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, null)
    }

    val hasPortfolioAccounts: StateFlow<Boolean> by lazy {
        accountDataV2.map { it?.getOrNull()?.any { it.isPortfolio } == true }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, false)
    }

    val hasInactiveAccounts: StateFlow<Boolean> by lazy {
        accountDataV2.map {
            it?.getOrNull()?.any { account -> !account.visible } == true
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, false)
    }

    val canCreatePortfolio: StateFlow<Boolean> by lazy {
        hasPortfolioAccounts.map { hasAny ->
            !hasAny || licenceHandler.hasAccessTo(ContribFeature.PORTFOLIO)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, true)
    }

    val canAddMultipleCostLegs: Boolean
        get() = licenceHandler.hasAccessTo(ContribFeature.PORTFOLIO)

    val groupingMap: Map<String, PreferenceAccessor<Grouping, String>> = lazyMap {
        EnumPreferenceAccessor(
            dataStore = dataStore,
            key = stringPreferencesKey(it),
            defaultValue = Grouping.NONE
        )
    }

    val sortMap: Map<String, PreferenceAccessor<TransactionSort, String>> = lazyMap {
        EnumPreferenceAccessor(
            dataStore = dataStore,
            key = stringPreferencesKey(it),
            defaultValue = TransactionSort.DATE_DESC
        )
    }

    fun groupingAggregateKey(grouping: AccountGrouping<*>, filter: AccountGroupingKey?) =
        aggregateKey(grouping, filter, "", GROUPING_AGGREGATE)

    fun sortAggregateKey(grouping: AccountGrouping<*>, filter: AccountGroupingKey?) =
        aggregateKey(grouping, filter, "sort_", SORT_BY_AGGREGATE)

    fun aggregateKey(
        grouping: AccountGrouping<*>,
        filter: AccountGroupingKey?,
        prefix: String,
        homeKey: String
    ) =
        if (grouping == AccountGrouping.NONE || filter == null) {
            homeKey
        } else {
            "$prefix${grouping.name}_${filter.id}"
        }

    fun persistGroupingV2(grouping: Grouping) {
        viewModelScope.launch(context = coroutineContext()) {
            if (selectedAccountId.value == 0L) {
                groupingMap.getValue(
                    groupingAggregateKey(
                        accountGrouping.get(),
                        _activeFilter.value
                    )
                ).set(grouping)
            } else {
                performPersistGrouping(grouping)
            }
        }
    }

    fun persistSortV2(transactionSort: TransactionSort) {
        viewModelScope.launch(context = coroutineContext()) {
            if (selectedAccountId.value == 0L) {
                sortMap.getValue(
                    sortAggregateKey(
                        accountGrouping.get(),
                        _activeFilter.value
                    )
                ).set(transactionSort)
            } else {
                performPersistSort(transactionSort)
            }
        }
    }

    fun persistBalanceType(balanceType: BalanceType) {
        viewModelScope.launch(context = coroutineContext()) {
            if (selectedAccountId.value == 0L) {
                aggregateAccountBalanceType.set(balanceType)
            } else {
                repository.setBalanceType(selectedAccountId.value, balanceType)
            }
        }
    }

    fun createPortfolio(
        label: String,
        currency: String,
        color: Int,
        exchangeRate: Double,
        dynamicExchangeRates: Boolean,
        type: AccountType
    ) {
        viewModelScope.launch(coroutineDispatcher) {
            val portfolio = Account(
                label = label,
                currency = currency,
                color = color,
                type = type,
                portfolioRole = PORTFOLIO_CONTAINER,
                dynamicExchangeRates = dynamicExchangeRates,
                exchangeRate = exchangeRate
            )
            val accountId = repository.createAccount(portfolio).id
            val homeCurrency = currencyContext.homeCurrencyUnit
            if (currency != homeCurrency.code) {
                repository.storeExchangeRate(accountId, exchangeRate, currency, homeCurrency.code)
            }
            selectAccount(accountId)
        }
    }

    fun updatePortfolio(
        id: Long,
        label: String,
        currency: String,
        color: Int,
        exchangeRate: Double,
        dynamicExchangeRates: Boolean,
        type: AccountType
    ) {
        viewModelScope.launch(coroutineDispatcher) {
            repository.updateAccount(id) {
                put(KEY_LABEL, label)
                put(KEY_CURRENCY, currency)
                put(KEY_COLOR, color)
                put(KEY_DYNAMIC, dynamicExchangeRates)
                put(com.maxaseel.mybudgetpro.provider.KEY_TYPE, type.id)
            }
            val homeCurrency = currencyContext.homeCurrencyUnit
            if (currency != homeCurrency.code && !dynamicExchangeRates) {
                repository.storeExchangeRate(id, exchangeRate, currency, homeCurrency.code)
            }
        }
    }

    private val _startScreen: StartScreen by lazy {
        prefHandler.enumValueOrDefault(PrefKey.UI_START_SCREEN, StartScreen.LastVisited)
    }

    val startScreen: StartScreen by lazy {
        if (savedStateHandle.contains(KEY_ROWID)) {
            StartScreen.Transactions
        } else {
            val preference = if (prefHandler.getString(PrefKey.DASHBOARD_START_TAB) != null) StartScreen.Home else _startScreen
            if (preference == StartScreen.LastVisited) {
                prefHandler.enumValueOrDefault(
                    PrefKey.UI_SCREEN_LAST_VISITED,
                    StartScreen.Home
                )
            } else {
                preference
            }
        }
    }

    private val dashboardCardsKey = stringSetPreferencesKey("dashboard_visible_cards")
    private val dashboardOrderKey = stringPreferencesKey("dashboard_card_order")
    private val defaultDashboardOrder = listOf(
        "CashFlow", "TopExpenses", "Development", "Average", "Recent", "Week"
    )

    val dashboardCards by lazy {
        dataStore.data.map { it[dashboardCardsKey] ?: defaultDashboardOrder.toSet() }
    }
    val dashboardCardOrder by lazy {
        dataStore.data.map { prefs -> dashboardOrder(prefs[dashboardOrderKey]) }
    }

    private fun dashboardOrder(value: String?) =
        (value.orEmpty().split(",").filter { it in defaultDashboardOrder } +
            defaultDashboardOrder).distinct()

    fun moveDashboardCard(name: String, offset: Int) {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val order = dashboardOrder(prefs[dashboardOrderKey]).toMutableList()
                val from = order.indexOf(name)
                val to = from + offset
                if (from >= 0 && to in order.indices) {
                    order.removeAt(from)
                    order.add(to, name)
                    prefs[dashboardOrderKey] = order.joinToString(",")
                }
            }
        }
    }

    fun setDashboardCardVisible(name: String, visible: Boolean) {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val current = prefs[dashboardCardsKey]
                    ?: defaultDashboardOrder.toSet()
                prefs[dashboardCardsKey] = if (visible) current + name else current - name
            }
        }
    }

    val dashboardCurrency: CurrencyUnit
        get() = currencyContext.homeCurrencyUnit

    fun dashboardCalendarGroups(
        accountId: Long?,
        accountIds: List<Long>? = null,
        filter: com.maxaseel.mybudgetpro.provider.filter.Criterion? = null
    ): Flow<Result<List<CalendarGroup>>> {
        val account = PageAccount(
            id = accountId ?: HOME_AGGREGATE_ID,
            label = "",
            currencyUnit = dashboardCurrency,
            grouping = Grouping.DAY
        )
        val selected = accountIds?.let {
            com.maxaseel.mybudgetpro.provider.filter.AccountCriterion("", it)
        }
        val combined = when {
            selected == null -> filter
            filter == null -> selected
            else -> com.maxaseel.mybudgetpro.provider.filter.AndCriterion(setOf(filter, selected))
        }
        val query = account.groupingQuery(combined)
        if (accountIds != null) {
            query.first.appendQueryParameter(TransactionProvider.QUERY_PARAMETER_INCLUDE_ALL, "true")
                .appendQueryParameter(QUERY_PARAMETER_INCLUDE_SUBACCOUNTS, "true")
        }
        return contentResolver.observeQuery(
            uri = TransactionProvider.TRANSACTIONS_URI,
            notifyForDescendants = true
        ).map {
            try {
                val cursor = checkNotNull(contentResolver.query(query.first.build(), null, query.second, query.third, null))
                Result.success(cursor.use {
                    buildList {
                        while (cursor.moveToNext()) {
                            fun longColumn(name: String) = cursor.getLong(cursor.getColumnIndexOrThrow(name))
                            add(CalendarGroup(
                                date = LocalDate.ofYearDay(
                                    cursor.getInt(cursor.getColumnIndexOrThrow(KEY_YEAR)),
                                    cursor.getInt(cursor.getColumnIndexOrThrow(KEY_SECOND_GROUP))
                                ),
                                income = longColumn(KEY_SUM_INCOME),
                                expenses = longColumn(KEY_SUM_EXPENSES),
                                transfers = longColumn(KEY_SUM_TRANSFERS)
                            ))
                        }
                    }
                })
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Result.failure(error)
            }
        }.flowOn(Dispatchers.IO)
    }

    fun dashboardEntries(accountId: Long?, first: LocalDate, endExclusive: LocalDate, accountIds: List<Long>? = null,
        filter: com.maxaseel.mybudgetpro.provider.filter.Criterion? = null, includeTransfers: Boolean = false) =
        contentResolver.observeQuery(
            uriBuilderForTransactionList(accountId = accountId ?: HOME_AGGREGATE_ID).apply {
                if (accountIds != null) {
                    appendQueryParameter(TransactionProvider.QUERY_PARAMETER_INCLUDE_ALL, "true")
                    appendQueryParameter(QUERY_PARAMETER_INCLUDE_SUBACCOUNTS, "true")
                }
            }.build(),
            projection = arrayOf(
                KEY_DATE,
                if (accountId == null) KEY_AMOUNT_HOME_EQUIVALENT else KEY_AMOUNT,
                KEY_PATH,
                KEY_PAYEE_NAME,
                KEY_COMMENT,
                KEY_PARENTID,
                KEY_CATID,
                KEY_ROWID,
                KEY_ACCOUNTID,
                KEY_STATUS,
                "(SELECT parent.$KEY_STATUS FROM $TABLE_TRANSACTIONS parent WHERE parent.$KEY_ROWID = $CTE_SEARCH.$KEY_PARENTID) AS dashboard_parent_status",
                KEY_TRANSFER_PEER,
                KEY_CR_STATUS,
                KEY_COMMENT_2,
                KEY_COMMENT_3
            ),
            selection = (if (includeTransfers) "" else "$KEY_TRANSFER_PEER IS NULL AND ") +
                "$KEY_CR_STATUS != ? AND $KEY_DATE >= ? AND $KEY_DATE < ?" +
                (accountIds?.let { " AND $KEY_ACCOUNTID IN (${it.joinToString(",") { "?" }})" } ?: "") +
                (filter?.let { " AND (${it.getSelectionForParts()})" } ?: ""),
            selectionArgs = (listOf(
                "VOID",
                first.toStartOfDayEpoch().toString(),
                endExclusive.toStartOfDayEpoch().toString()
            ) + accountIds.orEmpty().map(Long::toString) + filter?.getSelectionArgs(true).orEmpty()).toTypedArray()
        ).mapToList { cursor ->
            DashboardEntry(
                date = epoch2LocalDate(cursor.getLong(0)),
                amount = cursor.getLong(1),
                category = cursor.getString(2),
                title = cursor.getString(3) ?: cursor.getString(4),
                isPart = !cursor.isNull(5) && (cursor.isNull(10) || cursor.getInt(10) != STATUS_ARCHIVE),
                isSplit = !cursor.isNull(6) && cursor.getLong(6) == SPLIT_CATID,
                transactionId = cursor.getLong(7),
                accountId = cursor.getLong(8),
                parentId = if (cursor.isNull(5)) null else cursor.getLong(5),
                status = cursor.getInt(9),
                isTransfer = !cursor.isNull(11),
                comment = cursor.getString(4),
                transferPeerId = if (cursor.isNull(11)) null else cursor.getLong(11),
                crStatus = com.maxaseel.mybudgetpro.model.CrStatus.valueOf(cursor.getString(12)),
                comment2 = cursor.getString(13),
                comment3 = cursor.getString(14)
            )
        }

    val startFilter by lazy {
        prefHandler.getString(PrefKey.UI_SCREEN_LAST_ACCOUNT_GROUP_FILTER)
    }

    fun setLastVisited(screen: StartScreen) {
        prefHandler.putString(PrefKey.UI_SCREEN_LAST_VISITED, screen.name)
    }

    fun setAccountsTab(tab: AccountsScreenTab) {
        _currentAccountsTab.value = tab
        // You already have setLastVisited, you can call it here too
        setLastVisited(tab)
    }

    fun getRoundingMode(accountId: Long): Flow<RoundingMode> = dataStore.data.map {
        enumValueOrDefault(
            it[stringPreferencesKey("rounding_mode_$accountId")],
            RoundingMode.HALF_UP
        )
    }

    fun setRoundingMode(accountId: Long, mode: RoundingMode) {
        viewModelScope.launch {
            dataStore.edit {
                it[stringPreferencesKey("rounding_mode_$accountId")] = mode.name
            }
        }
    }

    fun setLastVisited(accountsScreenTab: AccountsScreenTab) {
        setLastVisited(
            when (accountsScreenTab) {
                AccountsScreenTab.LIST -> StartScreen.Accounts
                AccountsScreenTab.BALANCE_SHEET -> StartScreen.BalanceSheet
            }
        )
    }

    val sortByFlagFirst by lazy {
        PreferenceAccessor(
            dataStore,
            prefHandler.getBooleanPreferencesKey(PrefKey.SORT_ACCOUNT_LIST_BY_FLAG_FIRST),
            defaultValue = true
        )
    }

    val premiumNudgeDismissed by lazy {
        PreferenceAccessor(
            dataStore,
            prefHandler.getBooleanPreferencesKey(PrefKey.PREMIUM_NUDGE_DISMISSED),
            defaultValue = false
        )
    }

    fun dismissPremiumNudge() {
        viewModelScope.launch {
            premiumNudgeDismissed.set(true)
        }
    }

    val inactiveAccountTooltipDismissed by lazy {
        PreferenceAccessor(
            dataStore,
            prefHandler.getBooleanPreferencesKey(PrefKey.INACTIVE_ACCOUNT_TOOLTIP_DISMISSED),
            defaultValue = false
        )
    }

    fun dismissInactiveAccountTooltip() {
        viewModelScope.launch {
            inactiveAccountTooltipDismissed.set(true)
        }
    }

    enum class AccountPanelState {
        EXPANDED,
        COLLAPSED,
        DEFAULT
    }

    val accountPanelState by lazy {
        EnumPreferenceAccessor(
            dataStore,
            stringPreferencesKey("accountPanelState"),
            AccountPanelState.DEFAULT
        )
    }

    val navigationMode by lazy {
        EnumPreferenceAccessor(
            dataStore,
            MenuItem.NavigationMode.PREFERENCE_KEY,
            MenuItem.NavigationMode.DEFAULT
        )
    }

    val mainMenuAccessor by lazy {
        menuAccessor(MenuItem.MenuContext.V2Navigation)
    }

    val transactionMenuAccessor by lazy {
        menuAccessor(MenuItem.MenuContext.V2Transactions)
    }

    private fun menuAccessor(menuContext: MenuItem.MenuContext) =
        PreferenceAccessor(
            dataStore,
            menuContext.prefKey,
            MenuItem.getDefaultConfiguration(menuContext),
            MenuItem.mapper
        )

    val isWebUiActive: Flow<Boolean> by lazy {
        dataStore.isWebUiActive
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribedWithTimeout,
                initialValue = false
            )
    }

    fun findMatchingTransactions(
        accountId: Long,
        totalOutlay: BigDecimal,
        date: LocalDateTime,
        currencyUnit: CurrencyUnit,
        isBuy: Boolean
    ): Flow<List<Transaction2>> {
        val targetAmount = if (isBuy) totalOutlay.negate() else totalOutlay
        val amountMinor =
            Money.buildWithMajor(currencyUnit, targetAmount).getOrNull()?.amountMinor ?: 0L

        val startOfDay = date.toLocalDate().atStartOfDay(ZoneId.systemDefault()).toEpochSecond()
        val endOfDay =
            date.toLocalDate().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toEpochSecond() - 1

        return contentResolver.observeQuery(
            projection = Transaction2.projection(
                isAggregate = false,
                grouping = Grouping.NONE,
                prefHandler = prefHandler
            ),
            uri = TransactionProvider.EXTENDED_URI.buildUpon()
                .appendQueryParameter(QUERY_PARAMETER_SEARCH, "1").build(),
            selection =
                "$KEY_ACCOUNTID = ? AND $KEY_DISPLAY_AMOUNT = ? AND $KEY_DATE BETWEEN ? AND ? " +
                    "AND $KEY_TRANSFER_PEER IS NULL AND $KEY_PARENTID IS NULL",
            selectionArgs = arrayOf(
                accountId.toString(),
                amountMinor.toString(),
                startOfDay.toString(),
                endOfDay.toString()
            )
        ).mapToList { cursor ->
            Transaction2.fromCursor(
                currencyContext = currencyContext,
                cursor = cursor,
                tags = tags.value,
                grouping = Grouping.NONE
            )
        }
    }

    fun saveTrade(currentAccount: FullAccount, intent: TradeIntent) {
        viewModelScope.launch(coroutineDispatcher) {
            saveTrades(currentAccount, listOf(intent))
            _tradeToEdit.value = null
        }
    }

    fun loadTrade(transactionId: Long) {
        viewModelScope.launch(coroutineDispatcher) {
            _tradeToEdit.value = repository.loadTrade(transactionId)
        }
    }

    fun editTrade(trade: Trade) {
        _tradeToEdit.value = trade
    }

    fun clearTradeToEdit() {
        _tradeToEdit.value = null
    }

    suspend fun saveTrades(
        currentAccount: FullAccount,
        intents: List<TradeIntent>,
        onProgress: (Int) -> Unit = {}
    ) {
        withContext(coroutineDispatcher) {
            repository.bulkStart()
            try {
                val knownSubaccounts = repository.loadSubAccounts(currentAccount.id).map {
                    FullAccount(
                        id = it.id,
                        label = it.label,
                        currencyUnit = currencyContext[it.currency],
                        type = it.type!!,
                        portfolioRole = it.portfolioRole,
                        parentId = it.parentId
                    )
                }.toMutableList()
                intents.forEachIndexed { index, intent ->
                    saveTradeInternal(currentAccount, intent, knownSubaccounts)
                    onProgress(index + 1)
                }
            } finally {
                repository.bulkEnd()
            }
        }
    }

    private fun saveTradeInternal(
        currentAccount: FullAccount,
        intent: TradeIntent,
        knownSubaccounts: MutableList<FullAccount>
    ) {
        if (intent.type is TradeType.Transfer) {
            saveAssetTransfer(currentAccount, intent, knownSubaccounts)
            return
        }
        val isAssetTrade = intent.type is TradeType.AssetTrade
        val portfolioCurrency = currentAccount.currencyUnit
        val transferCategory = prefHandler.defaultTransferCategory

        val targetAccountId = if (isAssetTrade) {
            findOrCreateAssetAccount(
                currentAccount.id,
                intent.targetAsset,
                knownSubaccounts
            )
        } else {
            findOrCreateCashAccount(
                currentAccount.id,
                currentAccount.currency,
                currentAccount.color,
                knownSubaccounts
            )
        }

        val principalAmount = intent.principal
        val totalImpact = if (intent.type.isIncoming) {
            principalAmount + intent.fee
        } else {
            principalAmount - intent.fee
        }

        val parts = mutableListOf<TransactionEditData>()

        // Part A: Target Leg (Portfolio <-> Asset/Cash sub-account)
        val targetLegHubAmount = if (intent.type.isIncoming) {
            -principalAmount
        } else {
            principalAmount
        }
        val targetLegSubAmount = if (intent.type.isIncoming) {
            intent.quantity
        } else {
            -intent.quantity
        }

        parts.add(
            TransactionEditData(
                accountId = currentAccount.id,
                amount = targetLegHubAmount,
                transferEditData = TransferEditData(
                    transferAccountId = targetAccountId,
                    transferAmount = targetLegSubAmount
                ),
                isSplitPart = true,
                uuid = generateUuid(),
                categoryId = transferCategory
            )
        )

        // Part B: Funding/Source Leg (Portfolio <-> Cash Sub-account or External Account)
        val fundingLegHubAmount = if (intent.type.isIncoming) {
            totalImpact
        } else {
            -totalImpact
        }

        val fundingTransferAccountId =
            if (intent.linkedTransactionId != null) {
                null
            } else {
                when (intent.fundingSource) {
                    FundingSource.ACCOUNT -> intent.peerAccountId

                    FundingSource.PORTFOLIO -> findOrCreateCashAccount(
                        currentAccount.id,
                        currentAccount.currency,
                        currentAccount.color,
                        knownSubaccounts
                    )

                    FundingSource.EXTERNAL -> null
                }
            }

        val fundingLegUuid = generateUuid()
        parts.add(
            TransactionEditData(
                accountId = currentAccount.id,
                amount = fundingLegHubAmount,
                transferEditData = fundingTransferAccountId?.let {
                    TransferEditData(
                        transferAccountId = it
                    )
                },
                isSplitPart = true,
                uuid = fundingLegUuid,
                categoryId = if (intent.linkedTransactionId != null) null else transferCategory
            )
        )

        // Part C: Additional Costs / Fees / Taxes (Expenses)
        val validCosts = intent.additionalCosts.filter { it.amount.amountMinor != 0L }
        for ((amount, category) in validCosts) {
            parts.add(
                TransactionEditData(
                    accountId = currentAccount.id,
                    amount = -amount,
                    isSplitPart = true,
                    uuid = generateUuid(),
                    categoryId = category?.id
                )
            )
        }

        val categoryIdsToSave = validCosts.mapNotNull { it.category?.id }
        prefHandler.putString(
            PrefKey.LAST_TRADE_FEE_CATEGORIES,
            categoryIdsToSave.joinToString(",")
        )
        _lastTradeFeeCategories.value = validCosts.mapNotNull { it.category }

        // Parent transaction amount is the sum of all parts in Portfolio currency
        val totalPortfolioAmount = parts
            .fold(Money(portfolioCurrency, 0L)) { acc, part -> acc + part.amount }

        val previousTrade = intent.tradeId?.let { repository.loadTransaction(it).data }
        val parent = TransactionEditData(
            id = intent.tradeId ?: 0L,
            accountId = currentAccount.id,
            amount = totalPortfolioAmount,
            date = intent.date,
            comment = intent.comment,
            comment2 = intent.comment2 ?: previousTrade?.comment2,
            comment3 = intent.comment3 ?: previousTrade?.comment3,
            uuid = generateUuid(),
            categoryId = SPLIT_CATID,
            splitParts = parts
        )

        if (intent.tradeId != null) {
            repository.updateTransaction(mapTransaction(parent))
        } else {
            repository.createTransaction(mapTransaction(parent))
        }

        if (intent.linkedTransactionId != null) {
            val existingUuid = repository.getUuidForTransaction(intent.linkedTransactionId)
            if (existingUuid != null) {
                contentResolver.update(
                    TransactionProvider.TRANSACTIONS_URI.buildUpon()
                        .appendPath(TransactionProvider.URI_SEGMENT_LINK_TRANSFER)
                        .appendPath(fundingLegUuid)
                        .build(),
                    ContentValues(1).apply {
                        put(KEY_UUID, existingUuid)
                    },
                    null,
                    null
                )
            }
        }

        // Also update the Price History table for valuation
        if (intent.price > BigDecimal.ZERO) {
            repository.savePrice(
                portfolioCurrency,
                intent.targetAsset,
                intent.date.toLocalDate(),
                ExchangeRateSource.User,
                intent.price
            )
        }
    }

    private data class TradePagerInfo(
        val factory: ClearingLastPagingSourceFactory<Int, Trade, *>,
        val flow: Flow<PagingData<Trade>>
    )

    private val tradePagerCache = mutableMapOf<Long, TradePagerInfo>()

    fun getTrades(account: PageAccount): Flow<PagingData<Trade>> {
        val stableId = account.id
        val queryKey = account.queryKey

        val existingQueryKey = currentQueryKeys[stableId]
        if (existingQueryKey != queryKey) {
            // Sort order or grouping changed: Recreate Pager and clear old factory
            tradePagerCache[stableId]?.factory?.clear()
            val factory: ClearingLastPagingSourceFactory<Int, Trade, TradePagingSource> =
                ClearingLastPagingSourceFactory {
                    TradePagingSource(
                        getApplication(),
                        repository,
                        account,
                        filterPersistence.getValue(account.id).whereFilter,
                        PAGE_SIZE,
                        viewModelScope
                    )
                }
            val flow = Pager(
                config = PagingConfig(
                    pageSize = PAGE_SIZE,
                    enablePlaceholders = true
                ),
                pagingSourceFactory = factory
            ).flow.cachedIn(viewModelScope)
            tradePagerCache[stableId] = TradePagerInfo(factory, flow)
            currentQueryKeys[stableId] = queryKey
        }
        return tradePagerCache.getValue(stableId).flow
    }

    private fun findOrCreateAssetAccount(
        portfolioId: Long,
        asset: CurrencyUnit,
        knownSubaccounts: MutableList<FullAccount>
    ): Long = knownSubaccounts.find { it.currency == asset.code && it.parentId == portfolioId }?.id
        ?: run {
            val account = Account(
                label = asset.description,
                currency = asset.code,
                parentId = portfolioId,
                type = repository.findAccountType(AccountType.INVESTMENT.name)!!,
                portfolioRole = PORTFOLIO_ASSET,
                dynamicExchangeRates = true
            )
            val newAccount = repository.createAccount(account)
            val fullAccount = FullAccount(
                id = newAccount.id,
                label = newAccount.label,
                currencyUnit = currencyContext[newAccount.currency],
                type = AccountType.INVESTMENT,
                portfolioRole = PORTFOLIO_ASSET,
                parentId = portfolioId
            )
            knownSubaccounts.add(fullAccount)
            newAccount.id
        }

    private fun findOrCreateCashAccount(
        portfolioId: Long,
        portfolioCurrency: String,
        portfolioColor: Int,
        knownSubaccounts: MutableList<FullAccount>
    ): Long = knownSubaccounts.find { it.type.isCashAccount && it.parentId == portfolioId }?.id
        ?: run {
            val cashAccount = Account(
                label = localizedContext.getString(R.string.account_type_cash),
                currency = portfolioCurrency,
                parentId = portfolioId,
                type = repository.findAccountType(AccountType.CASH.name)!!,
                color = portfolioColor,
                portfolioRole = PORTFOLIO_CASH
            )
            val newAccount = repository.createAccount(cashAccount)
            val fullAccount = FullAccount(
                id = newAccount.id,
                label = newAccount.label,
                currencyUnit = currencyContext[newAccount.currency],
                type = AccountType.CASH,
                portfolioRole = PORTFOLIO_CASH,
                parentId = portfolioId
            )
            knownSubaccounts.add(fullAccount)
            newAccount.id
        }

    private fun saveAssetTransfer(
        currentPortfolio: FullAccount,
        intent: TradeIntent,
        knownSubaccounts: MutableList<FullAccount>
    ) {
        val otherPortfolioId = intent.peerAccountId ?: return
        val otherPortfolio = repository.loadAccount(otherPortfolioId) ?: return

        val isIncoming = intent.type.isIncoming
        val (sourcePortfolio, targetPortfolio) = if (isIncoming) {
            otherPortfolio to currentPortfolio
        } else {
            currentPortfolio to otherPortfolio
        }

        val sourceCurrency = currencyContext[sourcePortfolio.currency]
        val targetCurrency = currencyContext[targetPortfolio.currency]
        val valuation = intent.principal
        val quantity = intent.quantity
        val transferCategory = prefHandler.defaultTransferCategory
        val dateEpoch = intent.date.toEpoch()

        val peerKnownSubAccounts = repository.loadSubAccounts(otherPortfolioId).map {
            FullAccount(
                id = it.id,
                label = it.label,
                currencyUnit = currencyContext[it.currency],
                type = it.type!!,
                portfolioRole = it.portfolioRole,
                parentId = it.parentId
            )
        }
        val sourceKnownSubaccounts = if (isIncoming) {
            peerKnownSubAccounts.toMutableList()
        } else {
            knownSubaccounts
        }

        val targetKnownSubaccounts = if (isIncoming) {
            knownSubaccounts
        } else {
            peerKnownSubAccounts.toMutableList()
        }

        val sourceAssetAccountId = findOrCreateAssetAccount(
            sourcePortfolio.id,
            intent.targetAsset,
            sourceKnownSubaccounts
        )

        val targetAssetAccountId = findOrCreateAssetAccount(
            targetPortfolio.id,
            intent.targetAsset,
            targetKnownSubaccounts
        )

        val oldParent = intent.tradeId?.let { repository.loadTransaction(it) }
        val changedComment2 = intent.comment2?.takeIf { it != oldParent?.data?.comment2.orEmpty() }
        val changedComment3 = intent.comment3?.takeIf { it != oldParent?.data?.comment3.orEmpty() }
        val oldSiblingParent = intent.tradeId?.let { repository.findSiblingParentId(it) }?.let {
            repository.loadTransaction(it)
        }

        val oldRepoTrans1 = intent.tradeId?.let { if (isIncoming) oldSiblingParent else oldParent }
        val oldRepoTrans2 = intent.tradeId?.let { if (isIncoming) oldParent else oldSiblingParent }

        val hubToHubUuid =
            oldRepoTrans1?.splitParts?.find {
                it.data.transferAccountId == targetPortfolio.id
            }?.data?.uuid
                ?: generateUuid()

        // --- Source Portfolio Split ---
        val sourceParts = mutableListOf<Pair<Transaction, Transaction?>>()
        val oldParts1 = oldRepoTrans1?.splitParts ?: emptyList()

        // Leg A1: Internal Spoke (Asset -> Hub)
        val oldA1 = oldParts1.find { it.data.transferAccountId == sourceAssetAccountId }
        val legA1Source = Transaction(
            id = oldA1?.id ?: 0L,
            comment2 = oldA1?.data?.comment2,
            comment3 = oldA1?.data?.comment3,
            accountId = sourcePortfolio.id,
            amount = Money.convertBigDecimal(valuation.amountMajor, sourceCurrency.fractionDigits),
            transferAccountId = sourceAssetAccountId,
            uuid = oldA1?.data?.uuid ?: generateUuid(),
            categoryId = transferCategory,
            date = dateEpoch,
            valueDate = dateEpoch,
            transferPeerId = oldA1?.transferPeer?.id
        )
        val legA1Peer = Transaction(
            id = oldA1?.transferPeer?.id ?: 0L,
            comment2 = oldA1?.transferPeer?.comment2,
            comment3 = oldA1?.transferPeer?.comment3,
            accountId = sourceAssetAccountId,
            amount = Money.convertBigDecimal(
                quantity.amountMajor.negate(),
                intent.targetAsset.fractionDigits
            ),
            transferAccountId = sourcePortfolio.id,
            categoryId = transferCategory,
            date = dateEpoch,
            valueDate = dateEpoch,
            uuid = legA1Source.uuid,
            currency = intent.targetAsset.code,
            transferPeerId = legA1Source.id
        )
        sourceParts.add(legA1Source to legA1Peer)

        // Leg A2: External Link (Source Hub -> Target Hub)
        val oldA2 = oldParts1.find { it.data.transferAccountId == targetPortfolio.id }
        sourceParts.add(
            Transaction(
                id = oldA2?.id ?: 0L,
                comment2 = oldA2?.data?.comment2,
                comment3 = oldA2?.data?.comment3,
                accountId = sourcePortfolio.id,
                amount = Money.convertBigDecimal(
                    valuation.amountMajor.negate(),
                    sourceCurrency.fractionDigits
                ),
                transferAccountId = targetPortfolio.id,
                uuid = hubToHubUuid,
                categoryId = transferCategory,
                date = dateEpoch,
                valueDate = dateEpoch,
                transferPeerId = oldA2?.transferPeer?.id
            ) to null
        )

        val parentA = Transaction(
            id = oldRepoTrans1?.id ?: 0L,
            accountId = sourcePortfolio.id,
            amount = 0L,
            date = dateEpoch,
            valueDate = dateEpoch,
            comment = intent.comment,
            comment2 = changedComment2 ?: oldRepoTrans1?.data?.comment2,
            comment3 = changedComment3 ?: oldRepoTrans1?.data?.comment3,
            uuid = oldRepoTrans1?.data?.uuid ?: generateUuid(),
            categoryId = SPLIT_CATID,
            currency = sourceCurrency.code
        )

        // --- Target Portfolio Split ---
        val targetParts = mutableListOf<Pair<Transaction, Transaction?>>()
        val oldParts2 = oldRepoTrans2?.splitParts ?: emptyList()

        // Leg B1: External Link (Source Hub -> Target Hub)
        val oldB1 = oldParts2.find { it.data.transferAccountId == sourcePortfolio.id }
        targetParts.add(
            Transaction(
                id = oldB1?.id ?: 0L,
                comment2 = oldB1?.data?.comment2,
                comment3 = oldB1?.data?.comment3,
                accountId = targetPortfolio.id,
                amount = Money.convertBigDecimal(
                    valuation.amountMajor,
                    targetCurrency.fractionDigits
                ),
                transferAccountId = sourcePortfolio.id,
                uuid = hubToHubUuid,
                categoryId = transferCategory,
                date = dateEpoch,
                valueDate = dateEpoch,
                transferPeerId = oldB1?.transferPeer?.id
            ) to null
        )

        // Leg B2: Internal Spoke (Hub -> Asset)
        val oldB2 = oldParts2.find { it.data.transferAccountId == targetAssetAccountId }
        val legB2Source = Transaction(
            id = oldB2?.id ?: 0L,
            comment2 = oldB2?.data?.comment2,
            comment3 = oldB2?.data?.comment3,
            accountId = targetPortfolio.id,
            amount = Money.convertBigDecimal(
                valuation.amountMajor.negate(),
                targetCurrency.fractionDigits
            ),
            transferAccountId = targetAssetAccountId,
            uuid = oldB2?.data?.uuid ?: generateUuid(),
            categoryId = transferCategory,
            date = dateEpoch,
            valueDate = dateEpoch,
            transferPeerId = oldB2?.transferPeer?.id
        )
        val legB2Peer = Transaction(
            id = oldB2?.transferPeer?.id ?: 0L,
            comment2 = oldB2?.transferPeer?.comment2,
            comment3 = oldB2?.transferPeer?.comment3,
            accountId = targetAssetAccountId,
            amount = Money.convertBigDecimal(
                quantity.amountMajor,
                intent.targetAsset.fractionDigits
            ),
            transferAccountId = targetPortfolio.id,
            categoryId = transferCategory,
            date = dateEpoch,
            valueDate = dateEpoch,
            uuid = legB2Source.uuid,
            currency = intent.targetAsset.code,
            transferPeerId = legB2Source.id
        )
        targetParts.add(legB2Source to legB2Peer)

        val parentB = Transaction(
            id = oldRepoTrans2?.id ?: 0L,
            accountId = targetPortfolio.id,
            amount = 0L,
            date = dateEpoch,
            valueDate = dateEpoch,
            comment = intent.comment,
            comment2 = changedComment2 ?: oldRepoTrans2?.data?.comment2,
            comment3 = changedComment3 ?: oldRepoTrans2?.data?.comment3,
            uuid = oldRepoTrans2?.data?.uuid ?: generateUuid(),
            categoryId = SPLIT_CATID,
            currency = targetCurrency.code
        )

        if (intent.tradeId != null) {
            repository.updateDualSplitTransaction(
                RepositoryTransaction(
                    parentA,
                    splitParts = sourceParts.map { RepositoryTransaction(it.first, it.second) }
                ),
                RepositoryTransaction(
                    parentB,
                    splitParts = targetParts.map { RepositoryTransaction(it.first, it.second) }
                )
            )
        } else {
            repository.createDualSplitTransaction(parentA, sourceParts, parentB, targetParts)
        }
        if (intent.price > BigDecimal.ZERO) {
            repository.savePrice(
                currentPortfolio.currencyUnit,
                intent.targetAsset,
                intent.date.toLocalDate(),
                ExchangeRateSource.User,
                intent.price
            )
        }
    }
}
