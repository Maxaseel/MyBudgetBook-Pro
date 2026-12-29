package com.maxaseel.mybudgetpro.compose.main

import android.os.Parcelable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.LocalColors
import com.maxaseel.mybudgetpro.compose.transactions.SelectionAction
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.MyExpensesViewModel
import com.maxaseel.mybudgetpro.viewmodel.dashboardCategoryEntries
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize

@Parcelize
internal data class DashboardCategorySelection(
    val path: String?,
    val title: String,
    val includeDescendants: Boolean
) : Parcelable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardCategoryTransactions(
    selection: DashboardCategorySelection,
    month: LocalDate,
    entries: List<DashboardEntry>,
    accounts: List<FullAccount>,
    accountTitle: String,
    locale: Locale,
    format: (Long) -> String,
    onClose: () -> Unit,
    onTransaction: (DashboardEntry) -> Unit,
    rangeStart: LocalDate = month,
    rangeEndExclusive: LocalDate = month.plusMonths(1),
    futureAfter: LocalDate? = null,
    countThrough: LocalDate? = null,
    visibleThrough: LocalDate? = null,
    viewModel: MyExpensesViewModel? = null,
    onSelectionAction: (SelectionAction) -> Unit = {}
) {
    val pager = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val kind = pager.settledPage
    var lastKind by remember(selection) { mutableIntStateOf(kind) }
    var newestFirst by rememberSaveable(selection) { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    val matchingByKind = remember(entries, selection, rangeStart, rangeEndExclusive) {
        val categoryEntries = entries.dashboardCategoryEntries(
            rangeStart,
            selection.path,
            selection.includeDescendants,
            rangeEndExclusive
        )
        listOf(
            categoryEntries,
            categoryEntries.filter { it.amount < 0 },
            categoryEntries.filter { it.amount > 0 }
        )
    }
    val matching = matchingByKind[kind]
    val visible = remember(matching, visibleThrough) {
        matching.filter {
            visibleThrough == null ||
                it.date <= visibleThrough
        }
    }
    val accountNames = remember(accounts) { accounts.associate { it.id to it.label } }
    val dateFormat = remember(locale) {
        DateTimeFormatter.ofPattern(
            "EEEE, uuuu/MM/dd",
            locale
        ).withDecimalStyle(DecimalStyle.of(locale))
    }
    val monthLabel = remember(month, locale) {
        month.format(
            DateTimeFormatter.ofPattern(
                "LLLL uuuu",
                locale
            ).withDecimalStyle(DecimalStyle.of(locale))
        )
    }
    val colors = LocalColors.current
    val counted = remember(matching, countThrough) {
        matching.filter {
            countThrough == null ||
                it.date <= countThrough
        }
    }
    val total = counted.sumOf { it.amount }
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val unassigned = stringResource(R.string.unmapped)
    val actions = rememberCategoryActions(viewModel, visible, accounts)
    LaunchedEffect(kind) {
        if (lastKind != kind) actions.clear()
        lastKind = kind
    }
    BackHandler(enabled = actions.isActive) { actions.clear() }

    Scaffold(
        snackbarHost = { SnackbarHost(actions.messages) },
        topBar = {
            Column {
                if (actions.selected.isNotEmpty()) {
                    CategorySelectionBar(actions, format, onSelectionAction)
                } else {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = onClose) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    stringResource(R.string.menu_close)
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    "${selection.title} $monthLabel",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    stringResource(R.string.dashboard_statistics),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { showSort = true }) {
                                Icon(Icons.Default.Sort, stringResource(R.string.sort_order))
                            }
                            DropdownMenu(
                                expanded = showSort,
                                onDismissRequest = { showSort = false }
                            ) {
                                DropdownMenuItem(text = {
                                    Text(stringResource(R.string.export_date_oldest))
                                }, onClick = {
                                    newestFirst = false
                                    showSort = false
                                })
                                DropdownMenuItem(text = {
                                    Text(stringResource(R.string.export_date_newest))
                                }, onClick = {
                                    newestFirst = true
                                    showSort = false
                                })
                            }
                        }
                    )
                }
                TabRow(selectedTabIndex = kind) {
                    listOf(
                        R.string.dashboard_category_all,
                        R.string.dashboard_category_expenses,
                        R.string.dashboard_category_income
                    ).forEachIndexed { index, label ->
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
        bottomBar = {
            Surface(Modifier.fillMaxWidth().navigationBarsPadding(), tonalElevation = 3.dp) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        format(total),
                        Modifier.testTag("category_transaction_total"),
                        fontWeight = FontWeight.Bold,
                        color = if (total < 0) colors.expense else colors.income,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        accountTitle,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    ) { padding ->
        HorizontalPager(
            state = pager,
            modifier = Modifier.padding(padding).fillMaxSize().testTag("category_transaction_pager")
        ) { page ->
            val pageMatching = matchingByKind[page]
            val pageVisible = pageMatching.filter {
                visibleThrough == null ||
                    it.date <= visibleThrough
            }
            val pageCounted = pageMatching.filter {
                countThrough == null || it.date <= countThrough
            }
            val totalsByAccount = pageCounted.groupBy { it.accountId }
                .mapValues { (_, rows) -> rows.sumOf { it.amount } }
            val order = accounts.mapIndexed { index, account -> account.id to index }.toMap()
            val groups = pageVisible.groupBy { it.accountId }.entries.sortedBy {
                order[it.key]
                    ?: Int.MAX_VALUE
            }
                .map { (id, rows) ->
                    val sorted = rows.sortedWith(
                        compareBy<DashboardEntry> {
                            it.date
                        }.thenBy { it.transactionId }
                    )
                    id to if (newestFirst) sorted.reversed() else sorted
                }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                    if (groups.isEmpty()) {
                        item {
                            Text(stringResource(R.string.dashboard_empty), Modifier.padding(16.dp))
                        }
                    }
                    groups.forEach { (accountId, rows) ->
                        val name = accountNames[accountId] ?: unassigned
                        item(key = "account:$accountId") {
                            Surface(
                                Modifier.fillMaxWidth().padding(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp
                                ),
                                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                                color = surface
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            name,
                                            Modifier.weight(1f),
                                            fontWeight = FontWeight.Bold
                                        )
                                        val amount = totalsByAccount[accountId] ?: 0L
                                        Text(
                                            format(amount),
                                            color = if (amount <
                                                0
                                            ) {
                                                colors.expense
                                            } else {
                                                colors.income
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                        itemsIndexed(rows, key = { _, entry ->
                            "transaction:${entry.transactionId}"
                        }) { index, entry ->
                            val selected = actions.isSelected(entry)
                            Surface(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                shape = if (index == rows.lastIndex) {
                                    RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
                                } else {
                                    RoundedCornerShape(0.dp)
                                },
                                color = if (selected) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    surface
                                }
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().semantics { this.selected = selected }
                                        .combinedClickable(
                                            onClick = {
                                                if (actions.isActive) {
                                                    actions.toggle(entry)
                                                } else {
                                                    onTransaction(entry)
                                                }
                                            },
                                            onLongClick = viewModel?.let {
                                                { actions.toggle(entry) }
                                            }
                                        ).padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            entry.title ?: entry.category ?: unassigned,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            listOfNotNull(entry.category, name).joinToString(", "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            entry.date.format(dateFormat),
                                            textAlign = TextAlign.End,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            format(entry.amount),
                                            color = if (futureAfter != null &&
                                                entry.date > futureAfter
                                            ) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else if (entry.amount <
                                                0
                                            ) {
                                                colors.expense
                                            } else {
                                                colors.income
                                            },
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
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
