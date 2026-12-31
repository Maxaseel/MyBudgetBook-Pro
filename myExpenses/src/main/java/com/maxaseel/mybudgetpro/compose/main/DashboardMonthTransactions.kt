package com.maxaseel.mybudgetpro.compose.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.LocalColors
import com.maxaseel.mybudgetpro.compose.transactions.SelectionAction
import com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE
import com.maxaseel.mybudgetpro.viewmodel.CalendarGroup
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.MyExpensesViewModel
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import java.text.Collator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import kotlinx.coroutines.launch

internal enum class MonthSort(val title: Int) {
    DateBalanceFlowNewest(R.string.month_sort_date_balance_flow_new),
    DateBalanceFlowOldest(R.string.month_sort_date_balance_flow_old),
    DateFlowNewest(R.string.month_sort_date_flow_new),
    DateFlowOldest(R.string.month_sort_date_flow_old),
    DateBalanceNewest(R.string.month_sort_date_balance_new),
    DateBalanceOldest(R.string.month_sort_date_balance_old),
    DateNewest(R.string.export_date_newest),
    DateOldest(R.string.export_date_oldest),
    AmountLargest(R.string.month_sort_amount_large),
    AmountSmallest(R.string.month_sort_amount_small),
    NameAscending(R.string.month_sort_name_asc),
    NameDescending(R.string.month_sort_name_desc),
    CategoryAscending(R.string.month_sort_category_asc),
    CategoryDescending(R.string.month_sort_category_desc),
    AccountAscending(R.string.month_sort_account_asc),
    AccountDescending(R.string.month_sort_account_desc);

    val byDate get() = ordinal <= DateOldest.ordinal
    val descending get() = this in setOf(DateBalanceFlowNewest, DateFlowNewest, DateBalanceNewest,
        DateNewest, AmountLargest, NameDescending, CategoryDescending, AccountDescending)
    val showBalance get() = this in setOf(DateBalanceFlowNewest, DateBalanceFlowOldest,
        DateBalanceNewest, DateBalanceOldest)
    val showFlow get() = this in setOf(DateBalanceFlowNewest, DateBalanceFlowOldest, DateFlowNewest, DateFlowOldest)
}

internal fun monthDetailRows(entries: List<DashboardEntry>, start: LocalDate, endExclusive: LocalDate, kind: Int) =
    entries.filter { it.date >= start && it.date < endExclusive && !it.isSplit && it.status != STATUS_ARCHIVE &&
        (kind == 0 || (!it.isTransfer && ((kind == 1 && it.amount < 0) || (kind == 2 && it.amount > 0)))) }

internal fun monthSortedRows(rows: List<DashboardEntry>, sort: MonthSort, accounts: Map<Long, String>, locale: Locale): List<DashboardEntry> {
    val collator = Collator.getInstance(locale)
    val comparison = Comparator<DashboardEntry> { a, b ->
        val value = when {
            sort.byDate -> a.date.compareTo(b.date)
            sort == MonthSort.AmountLargest || sort == MonthSort.AmountSmallest -> a.amount.compareTo(b.amount)
            sort == MonthSort.NameAscending || sort == MonthSort.NameDescending ->
                collator.compare(a.title.orEmpty(), b.title.orEmpty())
            sort == MonthSort.CategoryAscending || sort == MonthSort.CategoryDescending ->
                collator.compare(a.category.orEmpty(), b.category.orEmpty())
            else -> collator.compare(accounts[a.accountId].orEmpty(), accounts[b.accountId].orEmpty())
                .takeIf { it != 0 } ?: a.accountId.compareTo(b.accountId)
        }
        (if (sort.descending) -value else value).takeIf { it != 0 }
            ?: a.date.compareTo(b.date).takeIf { it != 0 }
            ?: a.transactionId.compareTo(b.transactionId)
    }
    return rows.sortedWith(comparison)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardMonthTransactions(
    month: LocalDate,
    start: LocalDate,
    endExclusive: LocalDate,
    entries: List<DashboardEntry>,
    accounts: List<FullAccount>,
    accountTitle: String,
    balanceGroups: List<CalendarGroup>,
    openingBalance: Long,
    locale: Locale,
    format: (Long) -> String,
    onClose: () -> Unit,
    onTransaction: (DashboardEntry) -> Unit,
    onAdd: () -> Unit,
    viewModel: MyExpensesViewModel? = null,
    onSelectionAction: (SelectionAction) -> Unit = {}
) {
    val tabs = listOf(
        R.string.dashboard_category_all,
        R.string.dashboard_category_expenses,
        R.string.dashboard_category_income
    )
    val pager = key(month) { rememberPagerState(pageCount = { tabs.size }) }
    val scope = rememberCoroutineScope()
    val kind = pager.settledPage
    var sortName by rememberSaveable(month) { mutableStateOf(MonthSort.AccountAscending.name) }
    var showSort by remember { mutableStateOf(false) }
    val sort = MonthSort.entries.firstOrNull { it.name == sortName } ?: MonthSort.AccountAscending
    val names = remember(accounts) { accounts.associate { it.id to it.label } }
    val rowsByKind = remember(entries, start, endExclusive) {
        tabs.indices.map { monthDetailRows(entries, start, endExclusive, it) }
    }
    val actions = rememberDashboardTransactionActions(viewModel, rowsByKind[kind], accounts)
    var lastKind by remember(month) { mutableIntStateOf(kind) }
    LaunchedEffect(kind) {
        if (lastKind != kind) actions.clear()
        lastKind = kind
    }
    BackHandler(enabled = actions.isActive) { actions.clear() }
    val total = rowsByKind[kind].filterNot { it.isTransfer }.sumOf { it.amount }
    val balance = openingBalance + balanceGroups.filter { it.date < endExclusive }
        .sumOf { it.income + it.expenses + it.transfers }
    val unassigned = stringResource(R.string.unmapped)
    val dateFormat = remember(locale) {
        DateTimeFormatter.ofPattern("EEEE, uuuu/MM/dd", locale).withDecimalStyle(DecimalStyle.of(locale))
    }
    val monthLabel = remember(month, locale) {
        month.format(DateTimeFormatter.ofPattern("MM/uuuu", locale).withDecimalStyle(DecimalStyle.of(locale)))
    }
    val colors = LocalColors.current
    fun color(amount: Long) = if (amount < 0) colors.expense else colors.income
    if (showSort) {
        AlertDialog(onDismissRequest = { showSort = false },
            title = { Text(stringResource(R.string.sort_order)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MonthSort.entries.forEach { option ->
                        Row(Modifier.fillMaxWidth().clickable { sortName = option.name; showSort = false },
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = sort == option, onClick = { sortName = option.name; showSort = false })
                            Text(stringResource(option.title), Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSort = false }) { Text(stringResource(android.R.string.cancel)) } })
    }
    Scaffold(
        snackbarHost = { SnackbarHost(actions.messages) },
        topBar = {
            Column {
                if (actions.selected.isNotEmpty()) {
                    DashboardSelectionBar(actions, format, onSelectionAction)
                } else TopAppBar(
                    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.menu_close)) } },
                    title = { Column { Text(monthLabel); Text(stringResource(R.string.dashboard_overview), style = MaterialTheme.typography.labelMedium) } },
                    actions = { IconButton(onClick = { showSort = true }) { Icon(Icons.Default.Sort, stringResource(R.string.sort_order)) } }
                )
                TabRow(selectedTabIndex = kind) {
                    tabs.forEachIndexed { index, label ->
                        Tab(
                            selected = kind == index,
                            onClick = {
                                if (kind != index) {
                                    actions.clear()
                                    scope.launch { pager.animateScrollToPage(index) }
                                }
                            },
                            text = { Text(stringResource(label)) }
                        )
                    }
                }
            }
        },
        floatingActionButton = { FloatingActionButton(onClick = onAdd) { Icon(Icons.Default.Add, stringResource(R.string.menu_create_transaction)) } },
        floatingActionButtonPosition = if (kind == 0) FabPosition.Center else FabPosition.End,
        bottomBar = {
            Surface(Modifier.fillMaxWidth().navigationBarsPadding(), tonalElevation = 3.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (kind == 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(format(total), color = color(total), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("month_total"))
                                Text(stringResource(R.string.dashboard_cash_flow), style = MaterialTheme.typography.labelMedium)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(format(balance), color = color(balance), fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.dashboard_current_balance), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    } else Text(format(total), color = color(total), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("month_total"))
                    Text(accountTitle, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    ) { padding ->
        HorizontalPager(
            state = pager,
            modifier = Modifier.padding(padding).fillMaxSize().testTag("month_transaction_pager")
        ) { page ->
            val rows = remember(rowsByKind, page, sort, names, locale) {
                monthSortedRows(rowsByKind[page], sort, names, locale)
            }
            // Preserve the chosen sort order while combining consecutive rows into sections.
            val sections = remember(rows, sort, unassigned) {
                rows.fold(mutableListOf<Pair<String, MutableList<DashboardEntry>>>()) { result, entry ->
                    val key = when {
                        sort.byDate -> entry.date.toString()
                        sort == MonthSort.AccountAscending || sort == MonthSort.AccountDescending -> "account:${entry.accountId}"
                        sort == MonthSort.CategoryAscending || sort == MonthSort.CategoryDescending -> entry.category ?: unassigned
                        sort == MonthSort.NameAscending || sort == MonthSort.NameDescending -> entry.title ?: unassigned
                        else -> ""
                    }
                    if (result.lastOrNull()?.first != key) result.add(key to mutableListOf())
                    result.last().second.add(entry)
                    result
                }
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                LazyColumn(Modifier.fillMaxSize().testTag("month_transactions_$page"), contentPadding = PaddingValues(bottom = 80.dp)) {
                    if (sections.isEmpty()) item { Text(stringResource(R.string.dashboard_empty), Modifier.padding(16.dp)) }
                    sections.forEachIndexed { groupIndex, (key, group) ->
                        item(key = "header:$groupIndex") {
                            Surface(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp),
                                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                                Column(Modifier.padding(horizontal = 12.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        val label = when {
                                            sort.byDate -> LocalDate.parse(key).format(dateFormat)
                                            sort == MonthSort.AccountAscending || sort == MonthSort.AccountDescending -> names[group.first().accountId] ?: unassigned
                                            else -> key.ifBlank { stringResource(R.string.amount) }
                                        }
                                        Text(label, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                        val sum = group.filterNot { it.isTransfer }.sumOf { it.amount }
                                        Text(format(sum), color = color(sum), fontWeight = FontWeight.Bold)
                                    }
                                    if (sort.byDate && (sort.showBalance || sort.showFlow)) {
                                        val day = LocalDate.parse(key)
                                        val dayBalance = openingBalance + balanceGroups.filter { it.date <= day }
                                            .sumOf { it.income + it.expenses + it.transfers }
                                        val detail = listOfNotNull(
                                            if (sort.showFlow) stringResource(R.string.dashboard_cash_flow) + ": " + format(group.filterNot { it.isTransfer }.sumOf { it.amount }) else null,
                                            if (sort.showBalance) stringResource(R.string.dashboard_current_balance) + ": " + format(dayBalance) else null
                                        ).joinToString(" · ")
                                        Text(detail, style = MaterialTheme.typography.labelSmall)
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                        itemsIndexed(group, key = { index, entry -> "row:$groupIndex:${entry.transactionId}:$index" }) { index, entry ->
                            Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                shape = if (index == group.lastIndex) RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp) else RoundedCornerShape(0.dp),
                                color = if (actions.isSelected(entry)) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.surfaceContainer) {
                                Row(with(actions) {
                                    Modifier.fillMaxWidth().transactionSelection(entry) { onTransaction(entry) }
                                }.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.title ?: entry.category ?: unassigned, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(listOfNotNull(entry.category, names[entry.accountId]).joinToString(", "), style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(entry.date.format(dateFormat), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(format(entry.amount), color = color(entry.amount), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
