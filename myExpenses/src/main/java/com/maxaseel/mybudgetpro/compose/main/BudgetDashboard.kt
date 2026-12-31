package com.maxaseel.mybudgetpro.compose.main

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.maxaseel.mybudgetpro.viewmodel.dashboardMonthFor
import com.maxaseel.mybudgetpro.viewmodel.dashboardMonthRange
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Subject
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.maxaseel.mybudgetpro.compose.transactions.LocalDashboardDailyBalance
import com.maxaseel.mybudgetpro.compose.transactions.LocalDashboardSort
import com.maxaseel.mybudgetpro.compose.transactions.LocalDashboardSortBalances
import com.maxaseel.mybudgetpro.viewmodel.dashboardCashFlow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.CalculatorInput
import com.maxaseel.mybudgetpro.activity.BaseActivity
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.activity.ManageBudgets
import com.maxaseel.mybudgetpro.activity.BudgetEdit
import com.maxaseel.mybudgetpro.activity.BudgetActivity
import com.maxaseel.mybudgetpro.activity.ManageCategories
import com.maxaseel.mybudgetpro.activity.ManageMethods
import com.maxaseel.mybudgetpro.compose.LocalColors
import com.maxaseel.mybudgetpro.compose.ColoredAmountText
import com.maxaseel.mybudgetpro.compose.OverFlowMenu
import com.maxaseel.mybudgetpro.compose.MenuEntry
import com.maxaseel.mybudgetpro.compose.TestTags
import androidx.compose.ui.platform.testTag
import com.maxaseel.mybudgetpro.compose.transactions.SelectionAction
import com.maxaseel.mybudgetpro.compose.transactions.dashboardSelectionMenu
import com.maxaseel.mybudgetpro.compose.transactions.canEditComment
import com.maxaseel.mybudgetpro.compose.transactions.Action
import com.maxaseel.mybudgetpro.compose.transactions.ActionMenu
import com.maxaseel.mybudgetpro.compose.transactions.LocalDashboardTransactionStyle
import com.maxaseel.mybudgetpro.compose.transactions.LocalDashboardDefaultDailyGrouping
import com.maxaseel.mybudgetpro.dialog.MenuItem
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.util.convAmount
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.preference.PreferenceState
import com.maxaseel.mybudgetpro.viewmodel.BudgetListViewModel
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import com.maxaseel.mybudgetpro.viewmodel.DashboardTotals
import com.maxaseel.mybudgetpro.viewmodel.MyExpensesV2ViewModel
import com.maxaseel.mybudgetpro.viewmodel.dashboardTotals
import com.maxaseel.mybudgetpro.viewmodel.dashboardCategoryGroups
import com.maxaseel.mybudgetpro.viewmodel.dashboardCombinedBalance
import com.maxaseel.mybudgetpro.viewmodel.calendarDay
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlin.math.roundToLong
import com.maxaseel.mybudgetpro.provider.filter.TagCriterion

internal enum class DashboardTab(@param:StringRes val label: Int, val icon: ImageVector) {
    Home(R.string.dashboard_home, Icons.Default.Home),
    Transactions(R.string.import_select_transactions, Icons.Default.Receipt),
    Overview(R.string.dashboard_overview, Icons.Default.BarChart),
    Statistics(R.string.dashboard_statistics, Icons.Default.ShowChart),
    Diagram(R.string.dashboard_diagram, Icons.Default.PieChart),
    Calendar(R.string.dashboard_calendar, Icons.Default.CalendarMonth),
    Budgets(R.string.menu_budget, Icons.Default.BarChart),
    Savings(R.string.dashboard_savings, Icons.Default.Savings)
}

internal enum class DashboardFooterAdd { Transaction, Budget }

internal fun dashboardFooterAdd(tab: DashboardTab, portfolio: Boolean): DashboardFooterAdd? =
    when (tab) {
        DashboardTab.Budgets -> DashboardFooterAdd.Budget
        DashboardTab.Overview -> DashboardFooterAdd.Transaction
        DashboardTab.Transactions, DashboardTab.Statistics ->
            DashboardFooterAdd.Transaction.takeUnless { portfolio }
        else -> null
    }

private enum class DashboardCard(@param:StringRes val label: Int) {
    CashFlow(R.string.dashboard_cash_flow_chart),
    TopExpenses(R.string.dashboard_top_expenses),
    Development(R.string.dashboard_development),
    Average(R.string.dashboard_average),
    Recent(R.string.dashboard_recent),
    Week(R.string.dashboard_last_seven_days)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetDashboard(
    viewModel: MyExpensesV2ViewModel,
    accounts: List<FullAccount>,
    selectedAccountId: Long,
    mainMenu: List<MenuItem>,
    onPrepareMenuItem: (Int) -> Boolean,
    onAppEvent: AppEventHandler,
    onAccounts: () -> Unit,
    transactionContent: @Composable () -> Unit,
    onTransactions: (Long?, Boolean) -> Unit
) {
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0].let {
        if (it.language == "ar" || it.language == "en") it else Locale.US
    }
    val formatter = context.injector.currencyFormatter()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val prefHandler = context.injector.prefHandler()
    val sharedPreferences = remember(context) { PreferenceManager.getDefaultSharedPreferences(context) }
    var preferences by remember(prefHandler) { mutableStateOf(DashboardPreferences.read(prefHandler)) }
    DisposableEffect(sharedPreferences, prefHandler) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            preferences = DashboardPreferences.read(prefHandler)
        }
        sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val tabs = preferences.tabs
    var lastTab by rememberSaveable { mutableStateOf(preferences.start.name) }
    val pagerState = key(tabs) {
        val initial = tabs.indexOfFirst { it.name == lastTab }.takeIf { it >= 0 }
            ?: tabs.indexOf(preferences.start)
        rememberPagerState(initialPage = initial, pageCount = { tabs.size })
    }
    val tab = tabs[pagerState.currentPage]
    LaunchedEffect(tab) { lastTab = tab.name }
    val toolbarScroll = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    val activity = LocalActivity.current
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }
    var monthKey by rememberSaveable {
        mutableStateOf(dashboardMonthFor(LocalDate.now(), preferences.monthStart).atDay(1).toString())
    }
    var selectedAccountIds by remember(sharedPreferences) {
        mutableStateOf(DashboardAccountSelection.read(sharedPreferences))
    }
    var pendingAccountIds by rememberSaveable { mutableStateOf<List<Long>>(emptyList()) }
    val accountId = selectedAccountIds?.singleOrNull()
    val multipleAccountIds = selectedAccountIds?.takeIf { it.size > 1 }
    var showAccountPicker by rememberSaveable { mutableStateOf(false) }
    var showPeriodPicker by rememberSaveable { mutableStateOf(false) }
    var showCardPicker by rememberSaveable { mutableStateOf(false) }
    var showViewOptions by rememberSaveable { mutableStateOf(false) }
    var showStatisticsGrouping by rememberSaveable { mutableStateOf(false) }
    var showStatisticsSort by rememberSaveable { mutableStateOf(false) }
    var statistics by remember(sharedPreferences) { mutableStateOf(StatisticsState.read(sharedPreferences)) }
    fun updateStatistics(state: StatisticsState) {
        statistics = state
        state.save(sharedPreferences)
    }
    var showSortOptions by rememberSaveable { mutableStateOf(false) }
    var dashboardSortName by rememberSaveable(selectedAccountId) {
        mutableStateOf(sharedPreferences.getString("dashboard_transaction_sort_$selectedAccountId", null))
    }
    val dashboardSort = MonthSort.entries.firstOrNull { it.name == dashboardSortName }

    var displayOptions by remember(sharedPreferences) {
        mutableStateOf(DashboardViewOption.entries.associateWith {
            sharedPreferences.getBoolean(it.key, it.default)
        })
    }
    val hideFuture = displayOptions.getValue(DashboardViewOption.HideFuture)
    val dailyBalance = displayOptions.getValue(DashboardViewOption.DailyBalance)
    val includeBudgets = displayOptions.getValue(DashboardViewOption.IncludeBudgets)
    val exhaustBudgets = displayOptions.getValue(DashboardViewOption.ExhaustBudgets)
    val ignoreTransfers = displayOptions.getValue(DashboardViewOption.IgnoreTransfers)
    var today by remember { mutableStateOf(LocalDate.now()) }
    var watchList by rememberSaveable { mutableStateOf(false) }
    val watching = preferences.watchEnabled && watchList && tab == DashboardTab.Transactions
    val watchLabel = stringResource(R.string.input_watch_list)
    LaunchedEffect(watching, watchLabel) {
        if (watching) {
            viewModel.watchTagIds.collect { id -> viewModel.setDashboardWatch(TagCriterion(watchLabel, id ?: -1L)) }
        } else {
            viewModel.setDashboardWatch(null)
        }
    }
    var amountsVisible by rememberSaveable { mutableStateOf(true) }
    var selectedCategory by rememberSaveable { mutableStateOf<DashboardCategorySelection?>(null) }
    var selectedOverviewMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCalendarDate by rememberSaveable { mutableStateOf<String?>(null) }
    val account = accounts.firstOrNull { it.id == accountId }
    val pageAccounts by viewModel.accountList.collectAsStateWithLifecycle()
    val currentPageAccount = pageAccounts.firstOrNull { it.id == selectedAccountId } ?: pageAccounts.firstOrNull()
    var groupingChosen by rememberSaveable(selectedAccountId) {
        mutableStateOf(DashboardGroupingChoice.wasChosen(context, selectedAccountId))
    }
    val transactionMenu = viewModel.transactionMenuAccessor.statefulFlow.collectAsState(PreferenceState.Loading).value
    val isWebUiActive by viewModel.isWebUiActive.collectAsState(initial = false)
    val visibleAccounts = accounts.filter { it.isVisible && !it.isPortfolioAsset }
    val month = LocalDate.parse(monthKey)
    val (rangeStart, rangeEnd) = dashboardMonthRange(month, preferences.monthStart)
    val rangeEndExclusive = rangeEnd.plusDays(1)
    val last = minOf(rangeEnd, LocalDate.now())
    val weekStart = last.minusDays(6)
    val currency = account?.currencyUnit ?: viewModel.dashboardCurrency
    val chosenAccounts = visibleAccounts.filter { selectedAccountIds == null || it.id in selectedAccountIds!! }
    val includedAccounts = if (selectedAccountIds == null) chosenAccounts.filterNot { it.excludeFromTotals } else chosenAccounts
    val accountTitle = when {
        account != null -> account.label
        multipleAccountIds != null -> chosenAccounts.joinToString(", ") { it.label }
        else -> stringResource(R.string.dashboard_accounts)
    }
    val goals = chosenAccounts.filter { (it.criterion ?: 0L) > 0L }
    val comparableGoals = goals.all { it.currencyUnit == currency }
    LaunchedEffect(tab, selectedAccountIds, visibleAccounts) {
        val valid = selectedAccountIds?.filter { id -> visibleAccounts.any { it.id == id } }
        if (valid != selectedAccountIds) {
            selectedAccountIds = valid?.takeIf { it.isNotEmpty() }
            return@LaunchedEffect
        }
        viewModel.setDashboardAccounts(if (tab == DashboardTab.Transactions) multipleAccountIds else null)
        if (tab == DashboardTab.Transactions) {
            viewModel.selectAccount(account?.id ?: visibleAccounts.singleOrNull()?.id ?: 0L)
        } else {
            viewModel.clearSelection()
        }
    }
    LaunchedEffect(tab, month, preferences.monthStart) {
        viewModel.clearSelection()
        viewModel.setDashboardMonth(if (tab == DashboardTab.Transactions) month else null)
    }
    LaunchedEffect(tab, hideFuture) {
        if (tab == DashboardTab.Transactions || tab == DashboardTab.Statistics) {
            while (true) {
                val now = ZonedDateTime.now()
                today = now.toLocalDate()
                viewModel.setDashboardFutureLimit(today.takeIf { tab == DashboardTab.Transactions && hideFuture })
                delay(Duration.between(now, today.plusDays(1).atStartOfDay(now.zone)).toMillis().coerceAtLeast(1L))
            }
        } else viewModel.setDashboardFutureLimit(null)
    }
    DisposableEffect(viewModel) {
        onDispose {
            viewModel.setDashboardMonth(null)
            viewModel.setDashboardAccounts(null)
            viewModel.setDashboardWatch(null)
            viewModel.setDashboardFutureLimit(null)
        }
    }
    val enabledCardNames by viewModel.dashboardCards.collectAsStateWithLifecycle(
        initialValue = DashboardCard.entries.map { it.name }.toSet()
    )
    val activeCardOrder by viewModel.dashboardCardOrder.collectAsStateWithLifecycle(
        initialValue = DashboardCard.entries.map { it.name }
    )
    val orderedCards = activeCardOrder.mapNotNull { name -> DashboardCard.entries.find { it.name == name } }
    val flow = remember(viewModel, account?.id, multipleAccountIds, rangeStart, rangeEndExclusive, weekStart) {
        viewModel.dashboardEntries(account?.id, minOf(rangeStart, weekStart), rangeEndExclusive, multipleAccountIds)
    }
    val entries = key(flow) {
        flow.collectAsStateWithLifecycle(initialValue = emptyList()).value
    }
    val transactions = remember(entries) { entries.filterNot { it.isPart } }
    val inMonth = remember(transactions, rangeStart, tab, hideFuture, today) {
        transactions.filter { it.date >= rangeStart &&
            (tab != DashboardTab.Transactions || !hideFuture || it.date <= today) }
    }
    val topExpenses = remember(entries, rangeStart) {
        entries.asSequence()
            .filter { it.date >= rangeStart && it.amount < 0 && !it.isSplit }
            .groupBy { it.category }
            .mapValues { (_, rows) -> rows.sumOf { it.amount } }
            .toList()
            .sortedBy { (_, amount) -> amount }
            .take(5)
    }
    val totals = remember(inMonth) { inMonth.dashboardTotals() }
    val transactionCashFlow = if (tab == DashboardTab.Transactions) {
        val flow = remember(viewModel, account?.id, multipleAccountIds, rangeStart, rangeEndExclusive) {
            viewModel.dashboardEntries(account?.id, rangeStart, rangeEndExclusive,
                multipleAccountIds, includeTransfers = true)
        }
        val rows = key(flow) { flow.collectAsStateWithLifecycle(initialValue = emptyList()).value }
        val cashFlow = remember(rows, today, dailyBalance, hideFuture, ignoreTransfers) {
            rows.dashboardCashFlow(today.takeIf { dailyBalance || hideFuture }, ignoreTransfers)
        }
        val adjustment = if (includeBudgets && rangeEnd > today) {
            key(rangeStart, rangeEnd, selectedAccountIds, currency.code, exhaustBudgets, today) {
                DashboardBudgetAdjustment(rangeStart, rangeEnd, today,
                    includedAccounts.map { it.id }.toSet(), selectedAccountIds == null,
                    currency.code, exhaustBudgets, rows)
            }
        } else 0L
        cashFlow - adjustment
    } else totals.balance
    val statisticsRows = if (tab == DashboardTab.Statistics) {
        val end = maxOf(rangeEnd, today).plusDays(1)
        val flow = remember(viewModel, account?.id, multipleAccountIds, rangeStart, end) {
            viewModel.dashboardEntries(account?.id, rangeStart, end, multipleAccountIds, includeTransfers = true)
        }
        key(flow) { flow.collectAsStateWithLifecycle(initialValue = emptyList()).value }
    } else emptyList()
    val statisticsAmounts = remember(statisticsRows, rangeStart, rangeEnd, today, statistics) {
        StatisticsAmounts(statisticsRows, rangeStart, rangeEnd, today, statistics)
    }
    val statisticsBudget = if (tab == DashboardTab.Statistics && rangeEnd > today &&
        statistics[DashboardViewOption.IncludeBudgets]
    ) {
        val exhaust = statistics[DashboardViewOption.ExhaustBudgets]
        key(rangeStart, rangeEnd, selectedAccountIds, currency.code, exhaust, today) {
            DashboardBudgetAdjustment(rangeStart, rangeEnd, today,
                includedAccounts.map { it.id }.toSet(), selectedAccountIds == null,
                currency.code, exhaust, statisticsRows, retainOverspent = true)
        }
    } else 0L
    val categoryGroups = remember(statisticsAmounts, rangeStart, rangeEndExclusive) {
        val amounts = statisticsAmounts.countedCategories.dashboardCategoryGroups(rangeStart, rangeEndExclusive)
            .associateBy { it.label }
        statisticsAmounts.visibleCategories.dashboardCategoryGroups(rangeStart, rangeEndExclusive).map { group ->
            val counted = amounts[group.label]
            val amountsByPath = counted?.children.orEmpty().associateBy { it.path }
            group.copy(amount = counted?.amount ?: 0L, children = group.children.map {
                it.copy(amount = amountsByPath[it.path]?.amount ?: 0L)
            })
        }
    }
    var collapsedCategories by remember(monthKey, selectedAccountIds) { mutableStateOf(emptySet<String>()) }

    val currentBalance = if (preferences.clearedBalanceOnly) {
        account?.let { if (it.type.supportsReconciliation) it.clearedTotal else it.effectiveBalance }
            ?: includedAccounts.filter { item -> multipleAccountIds == null ||
                includedAccounts.none { it.id == item.parentId } }.sumOf {
                if (!it.type.supportsReconciliation) it.equivalentEffectiveBalance else {
                    val rate = it.latestExchangeRate?.second ?: it.initialExchangeRate ?: 1.0
                    (it.clearedTotal * rate).roundToLong()
                }
            }
    } else account?.effectiveBalance
        ?: includedAccounts.dashboardCombinedBalance(avoidDoubleCountingChildren = multipleAccountIds != null)

    fun format(amount: Long) = if (amountsVisible) formatter.convAmount(amount, currency) else "•••"
    fun formatCalendar(amount: Long) = if (amountsVisible) {
        formatter.convAmount(amount, currency) { numberFormat ->
            numberFormat.decimalFormatSymbols = numberFormat.decimalFormatSymbols.apply { currencySymbol = "" }
        }.trim()
    } else "•••"
    fun command(item: MenuItem) {
        when (item) {
            MenuItem.Reset -> viewModel.selectAccount(account?.id ?: visibleAccounts.singleOrNull()?.id ?: 0L)
            MenuItem.Budget, MenuItem.History, MenuItem.Distribution -> viewModel.selectAccount(account?.id ?: 0L)
            else -> Unit
        }
        onAppEvent(AppEvent.MenuItemClicked(item.id))
    }
    fun showTransactionSearch() {
        scope.launch {
            pagerState.animateScrollToPage(tabs.indexOf(DashboardTab.Transactions))
            onTransactions(account?.id, true)
        }
    }
    fun closeDrawerAnd(action: () -> Unit) {
        scope.launch {
            drawer.close()
            action()
        }
    }

    selectedOverviewMonth?.let { monthValue ->
        val detailMonth = LocalDate.parse(monthValue)
        val (detailStart, detailEnd) = dashboardMonthRange(detailMonth, preferences.monthStart)
        val savedFilter = viewModel.filterPersistence.getValue(account?.id ?: 0L)
            .whereFilter.collectAsStateWithLifecycle().value
        var retry by remember(monthValue) { mutableStateOf(0) }
        val detailFlow = remember(account?.id, multipleAccountIds, detailStart, detailEnd, savedFilter, retry) {
            viewModel.dashboardEntries(account?.id, detailStart, detailEnd.plusDays(1), multipleAccountIds, savedFilter,
                includeTransfers = true)
                .map { Result.success(it) }.catch { emit(Result.failure(it)) }
        }
        val detail = key(detailFlow) { detailFlow.collectAsStateWithLifecycle(initialValue = null).value }
        val balanceFlow = remember(account?.id, multipleAccountIds, retry) {
            viewModel.dashboardCalendarGroups(account?.id, multipleAccountIds)
        }
        val balanceData = key(balanceFlow) { balanceFlow.collectAsStateWithLifecycle(initialValue = null).value }
        BackHandler { selectedOverviewMonth = null }
        if (detail == null || balanceData == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (detail.isFailure || balanceData.isFailure) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.dashboard_overview_error))
                TextButton(onClick = { retry++ }) { Text(stringResource(R.string.dashboard_calendar_retry)) }
                TextButton(onClick = { selectedOverviewMonth = null }) { Text(stringResource(R.string.menu_close)) }
            }
        } else {
            val opening = account?.openingBalance ?: includedAccounts
                .filter { multipleAccountIds != null || it.parentId == null }
                .sumOf { it.equivalentOpeningBalance }
            DashboardMonthTransactions(
                detailMonth, detailStart, detailEnd.plusDays(1), detail.getOrThrow(), accounts,
                accountTitle, balanceData.getOrThrow(), opening, locale, ::formatCalendar,
                onClose = { selectedOverviewMonth = null },
                onTransaction = { entry -> onAppEvent(AppEvent.ShowTransactionDetails(entry.detailTransactionId)) },
                onAdd = {
                    viewModel.selectAccount(account?.id ?: visibleAccounts.singleOrNull()?.id ?: 0L)
                    onAppEvent(AppEvent.CreateTransaction(Action.Expense, visibleAccounts.size > 1))
                },
                viewModel = viewModel,
                onSelectionAction = { onAppEvent(AppEvent.ContextMenuItemClicked(it)) }
            )
        }
        return
    }

    selectedCategory?.let { selection ->
        BackHandler { selectedCategory = null }
        DashboardCategoryTransactions(
            selection, month, statisticsAmounts.categoryEntries, accounts, accountTitle, locale, ::formatCalendar,
            onClose = { selectedCategory = null },
            onTransaction = { entry -> onAppEvent(AppEvent.ShowTransactionDetails(entry.detailTransactionId)) },
            rangeStart = rangeStart,
            rangeEndExclusive = rangeEndExclusive,
            futureAfter = today.takeIf { statistics[DashboardViewOption.DailyBalance] },
            countThrough = today.takeUnless { statistics[DashboardViewOption.DailyBalance] },
            visibleThrough = today.takeIf { statistics[DashboardViewOption.HideFuture] },
            viewModel = viewModel,
            onSelectionAction = { onAppEvent(AppEvent.ContextMenuItemClicked(it)) }
        )
        return
    }

    val recentEntries = remember(transactions, weekStart, last) {
        transactions.filter { it.date in weekStart..last }.sortedByDescending { it.date }.take(7)
    }
    val recentActions = if (tab == DashboardTab.Home && DashboardCard.Recent.name in enabledCardNames) {
        rememberDashboardTransactionActions(viewModel, recentEntries, accounts)
    } else null
    BackHandler(enabled = recentActions?.isActive == true) { recentActions?.clear?.invoke() }

    BackHandler(enabled = preferences.confirmExit && !drawer.isOpen && viewModel.selectionState.value.isEmpty()) {
        showExitConfirmation = true
    }
    if (showExitConfirmation) {
        AlertDialog(
            onDismissRequest = { showExitConfirmation = false },
            title = { Text(stringResource(R.string.general_exit_prompt)) },
            confirmButton = {
                TextButton(onClick = { showExitConfirmation = false; activity?.finish() }) {
                    Text(stringResource(R.string.general_exit_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmation = false }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                    DrawerSection(R.string.dashboard_management)
                    DashboardDrawerItem(R.string.accounts, Icons.Default.AccountBalance) { closeDrawerAnd(onAccounts) }
                    if (preferences.watchEnabled) {
                        DashboardDrawerItem(if (watchList) R.string.input_watch_close else R.string.input_watch_list,
                            Icons.Default.Visibility) {
                            closeDrawerAnd {
                                watchList = !watchList
                                scope.launch { pagerState.animateScrollToPage(tabs.indexOf(DashboardTab.Transactions)) }
                            }
                        }
                    }
                    DashboardDrawerItem(R.string.dashboard_category_management, Icons.Default.Category) {
                        closeDrawerAnd { context.startActivity(Intent(context, ManageCategories::class.java)) }
                    }
                    DashboardDrawerItem(R.string.pref_manage_methods_title, Icons.Default.Payment) {
                        closeDrawerAnd { context.startActivity(Intent(context, ManageMethods::class.java)) }
                    }
                    DashboardDrawerItem(R.string.menu_manage_plans, Icons.Default.Sync) {
                        closeDrawerAnd { command(MenuItem.Templates) }
                    }
                    DashboardDrawerItem(R.string.dashboard_budget_management, Icons.Default.BarChart) {
                        closeDrawerAnd { context.startActivity(Intent(context, ManageBudgets::class.java)) }
                    }
                    DashboardDrawerItem(R.string.pref_manage_parties_title, Icons.Default.Receipt) {
                        closeDrawerAnd { command(MenuItem.Parties) }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    DrawerSection(R.string.dashboard_utilities)
                    DashboardDrawerItem(R.string.menu_search, Icons.Default.ManageSearch) {
                        closeDrawerAnd { showTransactionSearch() }
                    }
                    DashboardDrawerItem(R.string.dashboard_calculator, Icons.Default.Calculate) {
                        closeDrawerAnd { context.startActivity(Intent(context, CalculatorInput::class.java)) }
                    }
                    DashboardDrawerItem(R.string.menu_backup, Icons.Default.Save) { closeDrawerAnd { command(MenuItem.Backup) } }
                    DashboardDrawerItem(R.string.pref_restore_title, Icons.Default.Restore) {
                        closeDrawerAnd { command(MenuItem.Restore) }
                    }
                    DashboardDrawerItem(R.string.export_screen_title, Icons.Default.Save) {
                        closeDrawerAnd { command(MenuItem.Reset) }
                    }
                    DashboardDrawerItem(R.string.dashboard_csv_import, Icons.Default.Receipt) {
                        closeDrawerAnd { context.startActivity(Intent(context, CsvImportActivity::class.java)) }
                    }
                    mainMenu.filterNot { it in setOf(
                        MenuItem.Templates, MenuItem.Budget, MenuItem.Parties, MenuItem.Search,
                        MenuItem.Reset, MenuItem.Backup, MenuItem.Restore, MenuItem.Settings, MenuItem.Help
                    ) }.forEach { item ->
                        NavigationDrawerItem(
                            label = { Text(item.getLabel(context)) },
                            icon = { Icon(painterResource(item.icon), null) },
                            selected = item == MenuItem.WebUI && isWebUiActive,
                            onClick = { closeDrawerAnd {
                                onAppEvent(AppEvent.MenuItemClicked(item.id, if (item == MenuItem.WebUI) !isWebUiActive else null))
                            } }
                        )
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    DashboardDrawerItem(R.string.settings_label, Icons.Default.Settings) {
                        closeDrawerAnd { command(MenuItem.Settings) }
                    }
                }
            }
        }
    ) {
        Scaffold(
            modifier = if (preferences.scrollToolbar) Modifier.nestedScroll(toolbarScroll.nestedScrollConnection) else Modifier,
            snackbarHost = { recentActions?.let { SnackbarHost(it.messages) } },
            topBar = {
                Column {
                    val topBarHeight = 56.dp + 28.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
                    val selection = viewModel.selectionState.value
                    if (recentActions != null && recentActions.selected.isNotEmpty()) {
                        DashboardSelectionBar(recentActions, ::format) {
                            onAppEvent(AppEvent.ContextMenuItemClicked(it))
                        }
                    } else if (tab == DashboardTab.Transactions && currentPageAccount != null && selection.isNotEmpty()) {
                        BackHandler { viewModel.clearSelection() }
                        TopAppBar(
                            expandedHeight = topBarHeight,
                            navigationIcon = {
                                IconButton(onClick = { viewModel.clearSelection() }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.menu_close), Modifier.size(20.dp))
                                }
                            },
                            title = {
                                Column(Modifier.testTag(TestTags.CAB)) {
                                    Text(
                                        if (selection.size == 1) selection.single().title
                                            ?: stringResource(R.string.selection_one)
                                        else stringResource(R.string.selection_count, selection.size),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.titleMedium,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    ColoredAmountText(
                                        amount = viewModel.selectedTransactionSum,
                                        currency = currentPageAccount.currencyUnit,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        colorFix = false
                                    )
                                }
                            },
                            actions = {
                                fun action(value: SelectionAction) {
                                    onAppEvent(AppEvent.ContextMenuItemClicked(value))
                                }
                                if (selection.size == 1) {
                                    IconButton(onClick = { action(SelectionAction.Clone) }) {
                                        Icon(Icons.Default.ContentCopy, stringResource(R.string.menu_clone_transaction), Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = { action(SelectionAction.CreateTemplate) }) {
                                        Icon(Icons.Default.ContentPaste, stringResource(R.string.menu_create_template_from_transaction), Modifier.size(20.dp))
                                    }
                                } else {
                                    if (selection.none { it.isTransfer || it.isPortfolio }) {
                                        IconButton(onClick = { action(SelectionAction.RemapPayee) }) {
                                            Icon(Icons.Default.Subject, stringResource(R.string.selection_new_title), Modifier.size(20.dp))
                                        }
                                    }
                                    if (selection.canEditComment()) {
                                        IconButton(onClick = { action(SelectionAction.EditComment) }) {
                                            Icon(Icons.Default.Comment, stringResource(R.string.selection_new_comment), Modifier.size(20.dp))
                                        }
                                    }
                                }
                                OverFlowMenu(
                                    menu = dashboardSelectionMenu(
                                        selection, currentPageAccount, accounts.size,
                                        viewModel::canLinkSelection, ::action
                                    )
                                )
                            }
                        )
                    } else TopAppBar(
                        scrollBehavior = toolbarScroll.takeIf { preferences.scrollToolbar },
                        expandedHeight = topBarHeight,
                        title = {
                            Column {
                                Text(if (watching) watchLabel else stringResource(tab.label),
                                    style = MaterialTheme.typography.titleMedium, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                if (tab == DashboardTab.Statistics) {
                                    Text(stringResource(statistics.group.label),
                                        style = MaterialTheme.typography.labelMedium, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawer.open() } }) {
                                Icon(Icons.Default.Menu, stringResource(R.string.drawer_open), Modifier.size(20.dp))
                            }
                        },
                        actions = {
                            if (tab == DashboardTab.Statistics) {
                                val display: @Composable () -> Unit = {
                                    IconButton(onClick = { showViewOptions = true }) {
                                        Icon(Icons.Default.Visibility, stringResource(R.string.dashboard_view_options),
                                            Modifier.size(20.dp), tint = if (showViewOptions ||
                                                statistics.options.any { (option, value) -> option.default != value })
                                                MaterialTheme.colorScheme.primary else androidx.compose.material3.LocalContentColor.current)
                                    }
                                }
                                val group: @Composable () -> Unit = {
                                    IconButton(onClick = { showStatisticsGrouping = true }) {
                                        Icon(Icons.Default.Storage, stringResource(R.string.statistics_group_by),
                                            Modifier.size(20.dp), tint = if (showStatisticsGrouping ||
                                                statistics.group != StatisticsGroup.Categories)
                                                MaterialTheme.colorScheme.primary else androidx.compose.material3.LocalContentColor.current)
                                    }
                                }
                                val sort: @Composable () -> Unit = {
                                    IconButton(onClick = { showStatisticsSort = true }) {
                                        Icon(Icons.Default.Sort, stringResource(R.string.statistics_sort_by),
                                            Modifier.size(20.dp), tint = if (showStatisticsSort ||
                                                statistics.sort != StatisticsSort.Amount)
                                                MaterialTheme.colorScheme.primary else androidx.compose.material3.LocalContentColor.current)
                                    }
                                }
                                val overflow: @Composable () -> Unit = {
                                    OverFlowMenu(menu = listOf(
                                        MenuEntry(if (amountsVisible) R.string.dashboard_hide_amounts else R.string.dashboard_show_amounts, "statistics_amounts") { amountsVisible = !amountsVisible },
                                        MenuEntry(R.string.menu_distribution, "statistics_distribution") { command(MenuItem.Distribution) },
                                        MenuEntry(R.string.settings_label, "statistics_settings") { command(MenuItem.Settings) }
                                    ))
                                }
                                val actions = listOf(display, group, sort, overflow)
                                val visualOrder = if (LocalLayoutDirection.current == LayoutDirection.Rtl)
                                    actions.asReversed() else actions
                                visualOrder.forEach { it() }
                            } else {
                                IconButton(onClick = { showViewOptions = true }) {
                                    Icon(Icons.Default.Visibility, stringResource(R.string.dashboard_view_options), Modifier.size(20.dp))
                                }
                                if (tab == DashboardTab.Transactions && currentPageAccount != null && transactionMenu is PreferenceState.Loaded) {
                                    IconButton(onClick = { showSortOptions = true }) {
                                        Icon(Icons.Default.Sort, stringResource(R.string.display_options_sort_list_by), Modifier.size(20.dp))
                                    }
                                    ActionMenu(
                                        currentAccount = currentPageAccount,
                                        items = transactionMenu.value.filter { it != MenuItem.Help && onPrepareMenuItem(it.id) },
                                        onEvent = object : AppEventHandler {
                                            override fun invoke(event: AppEvent) {
                                                if (event is AppEvent.SetTransactionGrouping || event is AppEvent.SetTransactionSort) {
                                                    if (event is AppEvent.SetTransactionGrouping) groupingChosen = true
                                                    dashboardSortName = null
                                                    sharedPreferences.edit().remove("dashboard_transaction_sort_$selectedAccountId").apply()
                                                }
                                                onAppEvent(event)
                                            }
                                        },
                                        groupingOverride = if (dailyBalance && !groupingChosen && currentPageAccount.grouping == Grouping.NONE &&
                                            currentPageAccount.sortBy == KEY_DATE) Grouping.DAY else null,
                                        isChecked = { item ->
                                            when (item) {
                                                MenuItem.Search -> viewModel.filterPersistence.getValue(selectedAccountId)
                                                    .whereFilter.collectAsState(null).value != null
                                                MenuItem.ShowStatusHandle -> viewModel.showStatusHandle.flow.collectAsState(false).value
                                                else -> false
                                            }
                                        },
                                        extraItems = listOf(
                                            MenuEntry(if (amountsVisible) R.string.dashboard_hide_amounts else R.string.dashboard_show_amounts, "dashboard_amounts") { amountsVisible = !amountsVisible },
                                            MenuEntry(R.string.settings_label, "dashboard_settings") { command(MenuItem.Settings) }
                                        )
                                    )
                                } else {
                                    IconButton(onClick = { showCardPicker = true }) {
                                        Icon(Icons.Default.Settings, stringResource(R.string.dashboard_configure), Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    )
                    SecondaryScrollableTabRow(selectedTabIndex = pagerState.currentPage, edgePadding = 0.dp) {
                        tabs.forEachIndexed { index, item ->
                            Tab(
                                selected = item == tab,
                                modifier = Modifier.widthIn(min = 64.dp),
                                onClick = { scope.launch { pagerState.animateScrollToPage(index) } }
                            ) {
                                Column(
                                    Modifier.heightIn(min = if (preferences.icons) 64.dp else 48.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (preferences.icons) {
                                        Icon(item.icon, null, Modifier.size(20.dp))
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    Text(stringResource(item.label), style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { monthKey = month.minusMonths(1).toString() }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                stringResource(R.string.dashboard_previous_month),
                                Modifier.size(20.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = { showPeriodPicker = true },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(month.format(DateTimeFormatter.ofPattern("LLLL", locale)))
                        }
                        OutlinedButton(onClick = { showPeriodPicker = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text(month.format(DateTimeFormatter.ofPattern("uuuu", locale)))
                        }
                        IconButton(onClick = { showTransactionSearch() }) {
                            Icon(Icons.Default.FilterAlt, stringResource(R.string.filter), Modifier.size(20.dp))
                        }
                        IconButton(onClick = { monthKey = month.plusMonths(1).toString() }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                stringResource(R.string.dashboard_next_month),
                                Modifier.size(20.dp)
                            )
                        }
                    }
                    HorizontalDivider()
                }
            },
            bottomBar = {
                val footerAdd = dashboardFooterAdd(
                    tab, (account ?: visibleAccounts.singleOrNull())?.isPortfolio == true
                )
                val footerContent: @Composable () -> Unit = {
                    Column(
                        Modifier.fillMaxWidth()
                            .then(if (tab != DashboardTab.Budgets && tab != DashboardTab.Savings) {
                                Modifier.clickable {
                                    pendingAccountIds = selectedAccountIds ?: includedAccounts.map { it.id }
                                    showAccountPicker = true
                                }
                            } else Modifier)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (tab == DashboardTab.Budgets) {
                            DashboardBudgetFooter(month, selectedAccountIds, currency.code, amountsVisible)
                        } else {
                            val balance = if (tab == DashboardTab.Calendar && !preferences.clearedBalanceOnly) {
                                account?.currentBalance ?: includedAccounts
                                    .filter { multipleAccountIds != null || it.parentId == null }
                                    .sumOf { it.equivalentCurrentBalance }
                            } else if (tab == DashboardTab.Statistics) {
                                val base = account?.effectiveBalance
                                    ?: includedAccounts.dashboardCombinedBalance(avoidDoubleCountingChildren = true)
                                base + statisticsAmounts.balanceDelta() - statisticsBudget
                            } else currentBalance
                            val footerCashFlow = if (tab == DashboardTab.Statistics) statisticsAmounts.cashFlow else transactionCashFlow
                            val footerDirection = if (tab == DashboardTab.Savings || tab == DashboardTab.Statistics) LocalLayoutDirection.current
                                else LayoutDirection.Ltr
                            CompositionLocalProvider(LocalLayoutDirection provides footerDirection) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (tab == DashboardTab.Savings) {
                                        BalanceLabel(Modifier.weight(1f),
                                            if (comparableGoals) format(goals.sumOf { it.effectiveBalance }) else "—",
                                            R.string.dashboard_current_balance)
                                    } else {
                                        DashboardFooterValue(Modifier.weight(1f), preferences.left, footerCashFlow, balance, amountsVisible, ::format)
                                    }
                                    if (footerAdd != null) {
                                        Spacer(Modifier.width(DashboardAddButtonDiameter + 8.dp))
                                    } else if (tab != DashboardTab.Transactions && tab != DashboardTab.Diagram && tab != DashboardTab.Calendar) {
                                        FilledTonalIconButton(enabled = tab == DashboardTab.Savings || (account ?: visibleAccounts.singleOrNull())?.sealed != true, onClick = {
                                            if (tab == DashboardTab.Savings) {
                                                onAppEvent(AppEvent.CreateAccount)
                                            } else {
                                                viewModel.selectAccount(account?.id ?: visibleAccounts.singleOrNull()?.id ?: 0L)
                                                onAppEvent(AppEvent.CreateTransaction(Action.Expense, visibleAccounts.size > 1))
                                            }
                                        }) {
                                            Icon(Icons.Default.Add, stringResource(R.string.menu_create_transaction))
                                        }
                                    }
                                    if (tab == DashboardTab.Savings) {
                                        BalanceLabel(Modifier.weight(1f),
                                            if (comparableGoals) format(goals.sumOf { it.criterion ?: 0L }) else "—",
                                            R.string.dashboard_savings)
                                    } else {
                                        DashboardFooterValue(Modifier.weight(1f), preferences.right, footerCashFlow, balance, amountsVisible, ::format)
                                    }
                                }
                            }
                            if (tab != DashboardTab.Savings) {
                                Text(accountTitle, style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                        }
                    }
                }
                Box(Modifier.navigationBarsPadding()) {
                    if (footerAdd != null) {
                        DashboardTransactionFooter(
                            enabled = footerAdd == DashboardFooterAdd.Budget ||
                                (account ?: visibleAccounts.singleOrNull())?.sealed != true,
                            onAdd = {
                                if (footerAdd == DashboardFooterAdd.Budget) {
                                    context.startActivity(Intent(context, BudgetEdit::class.java))
                                } else {
                                    viewModel.selectAccount(account?.id ?: visibleAccounts.singleOrNull()?.id ?: 0L)
                                    onAppEvent(AppEvent.CreateTransaction(Action.Expense, visibleAccounts.size > 1))
                                }
                            },
                            addDescription = if (footerAdd == DashboardFooterAdd.Budget) {
                                R.string.menu_create_budget
                            } else R.string.menu_create_transaction,
                            alignRight = footerAdd == DashboardFooterAdd.Budget,
                            content = footerContent
                        )
                    } else {
                        Surface(tonalElevation = 3.dp, content = footerContent)
                    }
                }
            }
        ) { padding ->
            val hasOverlappingAdd = dashboardFooterAdd(
                tab, (account ?: visibleAccounts.singleOrNull())?.isPortfolio == true
            ) != null
            val direction = LocalLayoutDirection.current
            val contentPadding = if (hasOverlappingAdd) PaddingValues(
                start = padding.calculateStartPadding(direction),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(direction),
                bottom = (padding.calculateBottomPadding() - DashboardAddButtonOverlap).coerceAtLeast(0.dp)
            ) else padding
            HorizontalPager(state = pagerState, modifier = Modifier.padding(contentPadding).fillMaxSize()) { page ->
                val pageTab = tabs[page]
                if (pageTab == DashboardTab.Transactions) {
                    val sortBalancesFlow = remember(viewModel, account?.id, multipleAccountIds) {
                        viewModel.dashboardCalendarGroups(account?.id, multipleAccountIds)
                    }
                    val sortBalanceResult = key(sortBalancesFlow) {
                        sortBalancesFlow.collectAsStateWithLifecycle(initialValue = null).value
                    }
                    val opening = account?.openingBalance ?: includedAccounts
                        .filter { multipleAccountIds != null || it.parentId == null }
                        .sumOf { it.equivalentOpeningBalance }
                    val sortBalances = remember(sortBalanceResult, opening) {
                        val groups = sortBalanceResult?.getOrNull().orEmpty().groupBy { it.date }.toSortedMap()
                        var running = opening
                        groups.mapValues { (_, days) ->
                            running += days.sumOf { it.income + it.expenses + it.transfers }
                            running
                        }
                    }
                    CompositionLocalProvider(
                        LocalDashboardSort provides dashboardSort,
                        LocalDashboardSortBalances provides sortBalances,
                        LocalDashboardTransactionStyle provides true,
                        LocalDashboardDefaultDailyGrouping provides (dailyBalance && !groupingChosen),
                        LocalDashboardDailyBalance provides dailyBalance
                    ) { transactionContent() }
                } else if (pageTab == DashboardTab.Calendar || pageTab == DashboardTab.Overview) {
                    var calendarRetry by remember(selectedAccountIds) { mutableStateOf(0) }
                    val calendarFlow = remember(viewModel, account?.id, multipleAccountIds, calendarRetry) {
                        viewModel.dashboardCalendarGroups(account?.id, multipleAccountIds)
                    }
                    val calendarResult = key(calendarFlow) {
                        calendarFlow.collectAsStateWithLifecycle(initialValue = null).value
                    }
                    val savedFilter = viewModel.filterPersistence.getValue(account?.id ?: 0L)
                        .whereFilter.collectAsStateWithLifecycle().value
                    val filteredFlow = remember(viewModel, account?.id, multipleAccountIds, savedFilter, calendarFlow, pageTab) {
                        if (pageTab == DashboardTab.Overview && savedFilter != null) {
                            viewModel.dashboardCalendarGroups(account?.id, multipleAccountIds, savedFilter)
                        } else calendarFlow
                    }
                    val filteredResult = if (filteredFlow === calendarFlow) calendarResult else key(filteredFlow) {
                        filteredFlow.collectAsStateWithLifecycle(initialValue = null).value
                    }
                    val openingBalance = account?.openingBalance ?: includedAccounts
                        .filter { multipleAccountIds != null || it.parentId == null }
                        .sumOf { it.equivalentOpeningBalance }
                    if (calendarResult == null || filteredResult == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (calendarResult.isFailure || filteredResult.isFailure) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(if (pageTab == DashboardTab.Overview)
                                R.string.dashboard_overview_error else R.string.dashboard_calendar_error))
                            TextButton(onClick = { calendarRetry++ }) {
                                Text(stringResource(R.string.dashboard_calendar_retry))
                            }
                        }
                    } else if (pageTab == DashboardTab.Calendar) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            DashboardCalendar(month, calendarResult.getOrThrow(), openingBalance, locale, ::formatCalendar) {
                                selectedCalendarDate = it.toString()
                            }
                        }
                        selectedCalendarDate?.let { selectedDate ->
                            val date = LocalDate.parse(selectedDate)
                            var dayRetry by remember(selectedDate, selectedAccountIds) { mutableStateOf(0) }
                            val dayFlow = remember(viewModel, account?.id, multipleAccountIds, date, dayRetry) {
                                viewModel.dashboardEntries(account?.id, date, date.plusDays(1), multipleAccountIds,
                                    includeTransfers = true)
                                    .map { Result.success(it) }.catch { emit(Result.failure(it)) }
                            }
                            val dayResult = key(dayFlow) { dayFlow.collectAsStateWithLifecycle(initialValue = null).value }
                            DashboardDayTransactions(
                                calendarDay(date, openingBalance, calendarResult.getOrThrow()), dayResult,
                                accounts, account == null, locale, ::formatCalendar,
                                onDate = { selectedCalendarDate = it.toString() },
                                onDismiss = { selectedCalendarDate = null },
                                onRetry = { dayRetry++ },
                                onTransaction = { onAppEvent(AppEvent.ShowTransactionDetails(it.detailTransactionId)) },
                                onAdd = { day ->
                                    viewModel.selectAccount(account?.id ?: visibleAccounts.singleOrNull()?.id ?: 0L)
                                    onAppEvent(AppEvent.CreateTransaction(Action.Expense, visibleAccounts.size > 1, day))
                                },
                                viewModel = viewModel,
                                onSelectionAction = { onAppEvent(AppEvent.ContextMenuItemClicked(it)) }
                            )
                        }
                    } else {
                        DashboardOverview(
                            month, calendarResult.getOrThrow(), filteredResult.getOrThrow(),
                            openingBalance, locale, amountsVisible, ::formatCalendar,
                            onMonth = { selectedMonth ->
                                selectedOverviewMonth = selectedMonth.toString()
                            },
                            onHistory = { command(MenuItem.History) },
                            monthStart = preferences.monthStart
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                when (pageTab) {
                    DashboardTab.Home -> {
                        orderedCards.filter { it.name in enabledCardNames }.forEach { card ->
                            DashboardPanel(card.label) {
                                when (card) {
                                    DashboardCard.CashFlow -> CashFlowPie(totals)
                                    DashboardCard.Development -> DailyChart(month, month.lengthOfMonth(), inMonth)
                                    DashboardCard.Average -> IncomeSummary(totals, ::format, average = true)
                                    DashboardCard.TopExpenses -> {
                                        if (topExpenses.isEmpty()) Text(stringResource(R.string.dashboard_empty))
                                        topExpenses.forEach { (category, amount) ->
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(category ?: stringResource(R.string.unmapped), Modifier.weight(1f))
                                                Text(format(amount), color = LocalColors.current.expense)
                                            }
                                        }
                                    }
                                    DashboardCard.Recent -> {
                                        if (recentEntries.isEmpty()) Text(stringResource(R.string.dashboard_empty))
                                        recentEntries.forEach { item ->
                                            val row = if (recentActions != null) with(recentActions) {
                                                Modifier.fillMaxWidth().transactionSelection(item) {
                                                    onAppEvent(AppEvent.ShowTransactionDetails(item.detailTransactionId))
                                                }
                                            } else Modifier.fillMaxWidth()
                                            Row(
                                                row.then(if (recentActions?.isSelected(item) == true) {
                                                    Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                                } else Modifier),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    item.title ?: item.category ?: stringResource(R.string.unmapped),
                                                    Modifier.weight(1f)
                                                )
                                                Text(format(item.amount))
                                            }
                                        }
                                    }
                                    DashboardCard.Week -> DailyChart(weekStart, 7, transactions)
                                }
                            }
                        }
                        Button(onClick = { showCardPicker = true }) {
                            Text(stringResource(R.string.dashboard_configure))
                        }
                    }

                    DashboardTab.Statistics -> {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(horizontal = 12.dp)) {
                                StatisticsLine(stringResource(R.string.income), statisticsAmounts.totals.income, ::format, heading = true)
                                HorizontalDivider()
                                StatisticsLine(stringResource(R.string.expense), statisticsAmounts.totals.expenses, ::format, heading = true)
                            }
                        }
                        if (statistics.group != StatisticsGroup.Categories) {
                            val flowMode = statistics.group == StatisticsGroup.CashFlow
                            val rows = includedAccounts.filter { !flowMode || statisticsAmounts.accountFlowVisible(it.id) }
                            fun amount(item: FullAccount) = if (flowMode) statisticsAmounts.accountFlow(item.id)
                                else (if (account != null) item.effectiveBalance else item.equivalentEffectiveBalance) +
                                    statisticsAmounts.balanceDelta(item.id)
                            DashboardPanel(statistics.group.label) {
                                if (rows.isEmpty()) Text(stringResource(R.string.dashboard_empty))
                                statistics.sort.order(rows, locale, { it.label }, ::amount).forEach { item ->
                                    StatisticsLine(item.label, amount(item), ::format,
                                        muted = flowMode && statisticsAmounts.accountFlowFuture(item.id))
                                }
                            }
                        } else {
                            if (categoryGroups.isEmpty()) {
                                DashboardPanel(R.string.dashboard_category_breakdown) {
                                    Text(stringResource(R.string.dashboard_empty))
                                }
                            }
                            val unassigned = stringResource(R.string.unmapped)
                            val separator = com.maxaseel.mybudgetpro.db2.DEFAULT_CATEGORY_PATH_SEPARATOR
                            val visibleByRoot = statisticsAmounts.visibleCategories.groupBy { it.category?.substringBefore(separator) }
                            val visibleByPath = statisticsAmounts.visibleCategories.groupBy { it.category }
                            statistics.sort.order(categoryGroups, locale, { it.label ?: unassigned }, { it.amount }).forEach { group ->
                                val categoryKey = group.label?.let { "category:$it" } ?: "unassigned"
                                val rootTitle = group.label ?: stringResource(R.string.unmapped)
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(horizontal = 12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            StatisticsLine(rootTitle, group.amount, ::format,
                                                Modifier.weight(1f).clickable {
                                                    selectedCategory = DashboardCategorySelection(group.label, rootTitle, true)
                                                }, heading = true,
                                                muted = statisticsAmounts.futureOnly(visibleByRoot[group.label].orEmpty()))
                                            IconButton(onClick = {
                                                collapsedCategories = if (categoryKey in collapsedCategories) {
                                                    collapsedCategories - categoryKey
                                                } else collapsedCategories + categoryKey
                                            }) {
                                                Icon(
                                                    if (categoryKey in collapsedCategories) Icons.Default.KeyboardArrowDown
                                                    else Icons.Default.KeyboardArrowUp,
                                                    stringResource(if (categoryKey in collapsedCategories)
                                                        R.string.dashboard_expand_category else R.string.dashboard_collapse_category)
                                                )
                                            }
                                        }
                                        if (categoryKey !in collapsedCategories) {
                                            HorizontalDivider()
                                            statistics.sort.order(group.children, locale, { it.label ?: unassigned }, { it.amount }).forEach { child ->
                                                val childTitle = child.label ?: stringResource(R.string.unmapped)
                                                StatisticsLine(
                                                    childTitle,
                                                    child.amount,
                                                    ::format,
                                                    Modifier.clickable {
                                                        val title = if (child.path != group.label && group.label != null)
                                                            "$childTitle (${group.label})" else childTitle
                                                        selectedCategory = DashboardCategorySelection(child.path, title, false)
                                                    },
                                                    muted = statisticsAmounts.futureOnly(visibleByPath[child.path].orEmpty())
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        TextButton(onClick = { command(MenuItem.Distribution) }) {
                            Text(stringResource(R.string.menu_distribution))
                        }
                    }

                    DashboardTab.Diagram -> DashboardPanel(R.string.dashboard_diagram) {
                        CashFlowPie(totals)
                        DailyChart(month, month.lengthOfMonth(), inMonth)
                    }

                    DashboardTab.Budgets -> DashboardBudgets(month, selectedAccountIds)

                    DashboardTab.Savings -> DashboardPanel(R.string.dashboard_savings) {
                        if (goals.isEmpty()) Text(stringResource(R.string.dashboard_empty))
                        goals.forEach { goal ->
                            Text(goal.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (amountsVisible) {
                                    formatter.convAmount(goal.effectiveBalance, goal.currencyUnit) + " / " +
                                        formatter.convAmount(goal.criterion ?: 0L, goal.currencyUnit)
                                } else "•••"
                            )
                            LinearProgressIndicator(
                                progress = { (goal.effectiveBalance.toDouble() / (goal.criterion ?: 1L))
                                    .toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        TextButton(onClick = onAccounts) { Text(stringResource(R.string.accounts)) }
                    }

                    else -> Unit
                }
                    }
                }
            }
        }
    }

    if (showAccountPicker) {
        AlertDialog(
            onDismissRequest = { showAccountPicker = false },
            title = { Text(stringResource(R.string.accounts)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(onClick = {
                        viewModel.clearSelection()
                        viewModel.setDashboardAccounts(null)
                        selectedAccountIds = null
                        DashboardAccountSelection.save(sharedPreferences, null)
                        showAccountPicker = false
                    }) { Text(stringResource(R.string.dashboard_accounts)) }
                    TextButton(onClick = { pendingAccountIds = visibleAccounts.map { it.id } }) {
                        Text(stringResource(android.R.string.selectAll))
                    }
                    TextButton(onClick = { pendingAccountIds = emptyList() }) {
                        Text(stringResource(R.string.dashboard_deselect_all_accounts))
                    }
                    TextButton(onClick = {
                        pendingAccountIds = visibleAccounts.map { it.id }.filterNot { it in pendingAccountIds }
                    }) { Text(stringResource(R.string.dashboard_invert_account_selection)) }
                    visibleAccounts.forEach { item ->
                        val checked = item.id in pendingAccountIds
                        Row(Modifier.fillMaxWidth().alpha(if (item.sealed) 0.6f else 1f).clickable {
                            pendingAccountIds = if (checked) pendingAccountIds - item.id else pendingAccountIds + item.id
                        }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { selected ->
                                pendingAccountIds = if (selected) pendingAccountIds + item.id else pendingAccountIds - item.id
                            })
                            Column(Modifier.weight(1f)) {
                                Text(item.label)
                                Text(
                                    if (amountsVisible) formatter.convAmount(item.effectiveBalance, item.currencyUnit) else "•••",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = pendingAccountIds.isNotEmpty(), onClick = {
                    val chosen = pendingAccountIds.distinct().sorted()
                    viewModel.clearSelection()
                    viewModel.setDashboardAccounts(chosen.takeIf { tab == DashboardTab.Transactions && it.size > 1 })
                    selectedAccountIds = chosen
                    DashboardAccountSelection.save(sharedPreferences, chosen)
                    showAccountPicker = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showAccountPicker = false }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }
    if (showPeriodPicker) {
        PeriodPicker(month, locale, onDismiss = { showPeriodPicker = false }) {
            monthKey = it.toString()
            showPeriodPicker = false
        }
    }
    if (showCardPicker) {
        AlertDialog(
            onDismissRequest = { showCardPicker = false },
            title = { Text(stringResource(R.string.dashboard_configure)) },
            text = {
                Column {
                    orderedCards.forEachIndexed { index, card ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = card.name in enabledCardNames,
                                onCheckedChange = { viewModel.setDashboardCardVisible(card.name, it) }
                            )
                            Text(stringResource(card.label), Modifier.weight(1f))
                            IconButton(
                                onClick = { viewModel.moveDashboardCard(card.name, -1) },
                                enabled = index > 0
                            ) { Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.dashboard_move_up)) }
                            IconButton(
                                onClick = { viewModel.moveDashboardCard(card.name, 1) },
                                enabled = index < orderedCards.lastIndex
                            ) { Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.dashboard_move_down)) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCardPicker = false }) { Text(stringResource(android.R.string.ok)) }
            }
        )
    }
    if (showViewOptions) {
        var showOptionsHelp by rememberSaveable { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showViewOptions = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.dashboard_view_options), Modifier.weight(1f))
                    if ((tab == DashboardTab.Transactions || tab == DashboardTab.Statistics)) {
                        IconButton(onClick = { showOptionsHelp = !showOptionsHelp }) {
                            Icon(Icons.Default.HelpOutline, stringResource(R.string.menu_help))
                        }
                    }
                }
            },
            text = {
                if ((tab == DashboardTab.Transactions || tab == DashboardTab.Statistics)) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (showOptionsHelp) {
                            Text(stringResource(if (tab == DashboardTab.Statistics) R.string.statistics_options_help
                                else R.string.dashboard_view_options_help),
                                modifier = Modifier.padding(bottom = 8.dp))
                        }
                        DashboardViewOption.entries.forEach { option ->
                            val checked = if (tab == DashboardTab.Statistics) statistics[option] else displayOptions.getValue(option)
                            Row(
                                Modifier.fillMaxWidth()
                                    .toggleable(checked, role = Role.Checkbox, onValueChange = { enabled ->
                                        if (tab == DashboardTab.Statistics) {
                                            updateStatistics(statistics.copy(options = statistics.options + (option to enabled)))
                                        } else {
                                            displayOptions = displayOptions + (option to enabled)
                                            sharedPreferences.edit().putBoolean(option.key, enabled).apply()
                                        }
                                    })
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Column(Modifier.padding(start = 14.dp)) {
                                    Text(stringResource(option.title), fontWeight = FontWeight.Bold)
                                    Text(
                                        stringResource(if (tab == DashboardTab.Statistics) when (option) {
                                            DashboardViewOption.DailyBalance -> R.string.statistics_daily_description
                                            DashboardViewOption.HideFuture -> R.string.statistics_hide_future_description
                                            DashboardViewOption.ExhaustBudgets -> R.string.statistics_exhaust_description
                                            DashboardViewOption.IncludeBudgets -> R.string.statistics_budget_description
                                            else -> option.description
                                        } else option.description),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().toggleable(amountsVisible, role = Role.Checkbox) {
                            amountsVisible = it
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = amountsVisible, onCheckedChange = null)
                        Text(stringResource(R.string.dashboard_show_amounts), Modifier.padding(start = 14.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showViewOptions = false }) { Text(stringResource(android.R.string.ok)) }
            }
        )
    }

    if (tab == DashboardTab.Statistics && showStatisticsGrouping) {
        StatisticsChoiceSheet(R.string.statistics_group_by, StatisticsGroup.entries, statistics.group,
            { it.label }, { showStatisticsGrouping = false }) {
            updateStatistics(statistics.copy(group = it))
            showStatisticsGrouping = false
        }
    }
    if (tab == DashboardTab.Statistics && showStatisticsSort) {
        StatisticsChoiceSheet(R.string.statistics_sort_by, StatisticsSort.entries, statistics.sort,
            { it.label }, { showStatisticsSort = false }) {
            updateStatistics(statistics.copy(sort = it))
            showStatisticsSort = false
        }
    }
    if (showSortOptions && currentPageAccount != null) {
        AlertDialog(
            onDismissRequest = { showSortOptions = false },
            title = { Text(stringResource(R.string.display_options_sort_list_by)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MonthSort.entries.forEach { sort ->
                        val selected = (dashboardSort ?: when {
                            currentPageAccount.sortBy == KEY_DATE && currentPageAccount.sortDirection == com.maxaseel.mybudgetpro.model.sort.SortDirection.ASC -> MonthSort.DateOldest
                            currentPageAccount.sortBy == KEY_DATE -> MonthSort.DateNewest
                            currentPageAccount.sortDirection == com.maxaseel.mybudgetpro.model.sort.SortDirection.ASC -> MonthSort.AmountSmallest
                            else -> MonthSort.AmountLargest
                        }) == sort
                        Row(Modifier.fillMaxWidth().clickable {
                            dashboardSortName = sort.name
                            sharedPreferences.edit().putString("dashboard_transaction_sort_$selectedAccountId", sort.name).apply()
                            showSortOptions = false
                        }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selected, onClick = null)
                            Text(stringResource(sort.title), Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSortOptions = false }) { Text(stringResource(android.R.string.cancel)) } }
        )
    }
}

@Composable
private fun DashboardBudgetFooter(month: LocalDate, accountIds: List<Long>?, currencyCode: String, amountsVisible: Boolean) {
    val context = LocalContext.current
    val budgetViewModel: BudgetListViewModel = viewModel()
    remember(budgetViewModel) { context.injector.inject(budgetViewModel) }
    val (_, groups) = budgetViewModel.dataGrouped.collectAsStateWithLifecycle().value
    val budgets = groups.flatMap { it.second }.filter { budget ->
        (accountIds == null || budget.accountId in accountIds) &&
            (budget.start == null || budget.start <= month.plusMonths(1).minusDays(1)) &&
            (budget.end == null || budget.end >= month)
    }
    val amounts = budgets.map { budget ->
        key(budget.id) {
            remember(budget) { budgetViewModel.budgetAmounts(budget) }
                .collectAsStateWithLifecycle(initialValue = 0L to 0L).value
        }
    }
    val canSum = budgets.all { it.currency == currencyCode } &&
        (budgets.isEmpty() || month == LocalDate.now().withDayOfMonth(1))
    val currency = context.injector.currencyContext()[currencyCode]
    val formatter = context.injector.currencyFormatter()
    fun format(value: Long) = if (!amountsVisible) "•••" else formatter.convAmount(value, currency)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            if (canSum) "${format(amounts.sumOf { it.first })} / ${format(amounts.sumOf { it.second })}" else "—",
            modifier = Modifier.fillMaxWidth().padding(end = DashboardAddButtonDiameter + 24.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DashboardBudgets(month: LocalDate, accountIds: List<Long>?) {
    val context = LocalContext.current
    val budgetViewModel: BudgetListViewModel = viewModel()
    remember(budgetViewModel) { context.injector.inject(budgetViewModel) }
    val (_, groups) = budgetViewModel.dataGrouped.collectAsStateWithLifecycle().value
    val budgets = groups.flatMap { it.second }.filter { budget ->
        (accountIds == null || budget.accountId in accountIds) &&
            (budget.start == null || budget.start <= month.plusMonths(1).minusDays(1)) &&
            (budget.end == null || budget.end >= month)
    }
    DashboardPanel(R.string.menu_budget) {
        if (budgets.isEmpty()) Text(stringResource(R.string.no_budgets))
        budgets.forEach { budget ->
            val amounts by remember(budget) { budgetViewModel.budgetAmounts(budget) }
                .collectAsStateWithLifecycle(initialValue = 0L to 0L)
            val unit = context.injector.currencyContext()[budget.currency]
            val formatter = context.injector.currencyFormatter()
            Card(Modifier.fillMaxWidth().clickable {
                context.startActivity(Intent(context, BudgetActivity::class.java).putExtra(KEY_ROWID, budget.id))
            }) {
                Column(Modifier.padding(12.dp)) {
                    Text(budget.title, style = MaterialTheme.typography.titleMedium)
                    if (month == LocalDate.now().withDayOfMonth(1)) {
                        Text(formatter.convAmount(amounts.first, unit) + " / " + formatter.convAmount(amounts.second, unit))
                    }
                }
            }
        }
        TextButton(onClick = { context.startActivity(Intent(context, ManageBudgets::class.java)) }) {
            Text(stringResource(R.string.dashboard_budget_management))
        }
    }
}

@Composable
private fun DrawerSection(@StringRes label: Int) {
    Text(
        stringResource(label),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        style = MaterialTheme.typography.titleSmall
    )
}

@Composable
private fun DashboardDrawerItem(
    @StringRes label: Int,
    icon: ImageVector,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(stringResource(label)) },
        icon = { Icon(icon, null) },
        selected = false,
        onClick = onClick
    )
}

@Composable
private fun DashboardFooterValue(
    modifier: Modifier,
    choice: DashboardFooterAmount,
    cashFlow: Long,
    balance: Long,
    amountsVisible: Boolean,
    format: (Long) -> String
) {
    val amount = when (choice) {
        DashboardFooterAmount.Empty -> {
            Spacer(modifier)
            return
        }
        DashboardFooterAmount.CashFlow -> cashFlow
        DashboardFooterAmount.Balance -> balance
    }
    val colors = LocalColors.current
    val color = when (dashboardFooterTone(amount, amountsVisible)) {
        DashboardFooterTone.Income -> colors.income
        DashboardFooterTone.Expense -> colors.expense
        DashboardFooterTone.Neutral -> MaterialTheme.colorScheme.onSurface
    }
    BalanceLabel(modifier, format(amount), choice.label, color)
}

@Composable
private fun BalanceLabel(
    modifier: Modifier,
    value: String,
    @StringRes label: Int,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = valueColor, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DashboardPanel(@StringRes title: Int, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun CashFlowPie(totals: DashboardTotals) {
    val combined = totals.income.toDouble() - totals.expenses
    val income = LocalColors.current.income
    val expense = LocalColors.current.expense
    if (combined == 0.0) {
        Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.dashboard_empty))
        }
    } else {
        Canvas(Modifier.fillMaxWidth().height(148.dp)) {
            val diameter = size.minDimension
            val origin = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
            val angle = (totals.income / combined * 360).toFloat()
            val bounds = androidx.compose.ui.geometry.Size(diameter, diameter)
            drawArc(income, -90f, angle, true, origin, bounds)
            drawArc(expense, -90f + angle, 360f - angle, true, origin, bounds)
        }
    }
}

@Composable
private fun DailyChart(first: LocalDate, days: Int, entries: List<DashboardEntry>) {
    val byDate = remember(first, days, entries) {
        val sums = entries.groupBy { it.date }.mapValues { (_, values) -> values.sumOf { it.amount } }
        List(days) { sums[first.plusDays(it.toLong())]?.toDouble() ?: 0.0 }
    }
    val plotColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val min = minOf(byDate.minOrNull() ?: 0.0, 0.0)
    val max = maxOf(byDate.maxOrNull() ?: 0.0, 0.0)
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val range = max - min
        fun height(value: Double) = if (range == 0.0) size.height / 2 else {
            (size.height * (1 - (value - min) / range)).toFloat()
        }
        val step = size.width / (byDate.size - 1).coerceAtLeast(1)
        repeat(5) { i ->
            val y = i * size.height / 4
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y))
        }
        byDate.zipWithNext().forEachIndexed { index, pair ->
            drawLine(
                color = plotColor,
                start = Offset(index * step, height(pair.first)),
                end = Offset((index + 1) * step, height(pair.second)),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
private fun IncomeSummary(
    totals: DashboardTotals,
    format: (Long) -> String,
    average: Boolean = false
) {
    val income = if (average) totals.income / totals.incomeCount.coerceAtLeast(1) else totals.income
    val expenses = if (average) totals.expenses / totals.expenseCount.coerceAtLeast(1) else totals.expenses
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(format(income), color = LocalColors.current.income)
            Text(stringResource(R.string.income))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(format(expenses), color = LocalColors.current.expense)
            Text(stringResource(R.string.expense))
        }
    }
    Text(stringResource(R.string.dashboard_activity_count, totals.incomeCount, totals.expenseCount))
}

@Composable
private fun StatisticsLine(
    title: String,
    amount: Long,
    format: (Long) -> String,
    modifier: Modifier = Modifier,
    heading: Boolean = false,
    muted: Boolean = false
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, Modifier.weight(1f), fontWeight = if (heading) FontWeight.Bold else FontWeight.Normal,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else androidx.compose.material3.LocalContentColor.current)
        Text(
            format(amount),
            fontWeight = if (heading) FontWeight.Bold else FontWeight.Normal,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant
                else if (amount < 0) LocalColors.current.expense else LocalColors.current.income
        )
    }
}

@Composable
private fun PeriodPicker(
    month: LocalDate,
    locale: Locale,
    onDismiss: () -> Unit,
    onSelected: (LocalDate) -> Unit
) {
    var year by remember(month) { mutableStateOf(month.year) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { year-- }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.dashboard_previous_year))
                }
                Text(year.toString())
                IconButton(onClick = { year++ }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.dashboard_next_year))
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                repeat(12) { index ->
                    val date = LocalDate.of(year, index + 1, 1)
                    TextButton(onClick = { onSelected(date) }) {
                        Text(date.format(DateTimeFormatter.ofPattern("LLLL", locale)))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelected(LocalDate.now().withDayOfMonth(1)) }) {
                Text(stringResource(R.string.dashboard_today))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        }
    )
}
