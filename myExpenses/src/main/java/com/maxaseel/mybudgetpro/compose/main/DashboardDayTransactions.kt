package com.maxaseel.mybudgetpro.compose.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.LocalColors
import com.maxaseel.mybudgetpro.compose.transactions.SelectionAction
import com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE
import com.maxaseel.mybudgetpro.viewmodel.CalendarDay
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.MyExpensesViewModel
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale

/** Show split parents once and merge the two sides of internal transfers in aggregate views. */
internal fun dayTransactionRows(entries: List<DashboardEntry>, date: LocalDate, aggregate: Boolean): List<DashboardEntry> {
    val rows = entries.filter { it.date == date && !it.isPart && it.status != STATUS_ARCHIVE }
    if (!aggregate) return rows
    val byId = rows.associateBy { it.transactionId }
    val seen = mutableSetOf<Long>()
    return rows.mapNotNull { entry ->
        if (!seen.add(entry.transactionId)) return@mapNotNull null
        val peer = entry.transferPeerId?.let(byId::get)
        if (peer != null && peer.transferPeerId == entry.transactionId && peer.transactionId != entry.transactionId) {
            seen.add(peer.transactionId)
            entry.copy(amount = entry.amount + peer.amount)
        } else entry
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardDayTransactions(
    day: CalendarDay,
    result: Result<List<DashboardEntry>>?,
    accounts: List<FullAccount>,
    aggregate: Boolean,
    locale: Locale,
    format: (Long) -> String,
    onDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onTransaction: (DashboardEntry) -> Unit,
    onAdd: (LocalDate) -> Unit,
    viewModel: MyExpensesViewModel? = null,
    onSelectionAction: (SelectionAction) -> Unit = {}
) {
    val colors = LocalColors.current
    val accountNames = remember(accounts) { accounts.associate { it.id to it.label } }
    val rows = remember(result, day.date, aggregate) {
        result?.getOrNull()?.let { dayTransactionRows(it, day.date, aggregate) }
    }
    val actions = rememberDashboardTransactionActions(viewModel, rows.orEmpty(), accounts)
    val dateFormat = remember(locale) {
        DateTimeFormatter.ofPattern("EEEE, uuuu/M/d", locale).withDecimalStyle(DecimalStyle.of(locale))
    }
    var showDatePicker by remember { mutableStateOf(false) }
    val unassigned = stringResource(R.string.unmapped)


    val dismissOrClear = if (actions.isActive) actions.clear else onDismiss
    Dialog(onDismissRequest = dismissOrClear, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Spacer(Modifier.fillMaxWidth().fillMaxHeight(.1f).align(Alignment.TopCenter).clickable(onClick = dismissOrClear))
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(.9f).testTag("calendar_day_detail"),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                        if (actions.selected.isNotEmpty()) {
                            DashboardSelectionBar(actions, format, onSelectionAction)
                        } else Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onDate(day.date.minusDays(1)) }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.dashboard_previous_day))
                            }
                            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
                                Text(day.date.format(dateFormat), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onDate(day.date.plusDays(1)) }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.dashboard_next_day))
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                DaySummary(R.string.income, format(day.income), colors.income, "day_income")
                                DaySummary(R.string.expense, format(day.expenses), colors.expense, "day_expenses")
                            }
                            Column(Modifier.weight(1f)) {
                                DaySummary(R.string.dashboard_cash_flow, format(day.cashFlow),
                                    if (day.cashFlow < 0) colors.expense else colors.income, "day_cash_flow")
                                DaySummary(R.string.dashboard_current_balance, format(day.balance),
                                    if (day.balance < 0) colors.expense else colors.income, "day_balance")
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when {
                                result == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                                result.isFailure -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(stringResource(R.string.dashboard_day_error))
                                    TextButton(onClick = onRetry) { Text(stringResource(R.string.dashboard_calendar_retry)) }
                                }
                                rows.isNullOrEmpty() -> Text(stringResource(R.string.dashboard_empty), Modifier.padding(16.dp))
                                else -> Surface(Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                                    LazyColumn(Modifier.testTag("calendar_day_transactions"), contentPadding = PaddingValues(vertical = 4.dp)) {
                                        items(rows, key = { it.transactionId }) { entry ->
                                            val row = with(actions) {
                                                Modifier.fillMaxWidth()
                                                    .transactionSelection(entry) { onTransaction(entry) }
                                            }
                                            Row(row.then(
                                                if (actions.isSelected(entry)) {
                                                    Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                                } else Modifier
                                            ).padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(entry.title ?: entry.category ?: unassigned, fontWeight = FontWeight.Bold,
                                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    val account = accountNames[entry.accountId]
                                                    val description = listOfNotNull(
                                                        entry.category?.let { if (account != null) "$it ($account)" else it } ?: account,
                                                        entry.comment?.takeIf { it != entry.title && it.isNotBlank() },
                                                        entry.comment2?.takeIf { it.isNotBlank() },
                                                        entry.comment3?.takeIf { it.isNotBlank() }
                                                    ).joinToString(", ")
                                                    if (description.isNotEmpty()) Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(entry.date.format(dateFormat), color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
                                                    Text(format(entry.amount), color = if (entry.isTransfer) colors.transfer
                                                        else if (entry.amount < 0) colors.expense else colors.income, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.End) {
                            FloatingActionButton(onClick = { onAdd(day.date) }) {
                                Icon(Icons.Default.Add, stringResource(R.string.menu_create_transaction))
                            }
                        }
                    }
                }
            }
            SnackbarHost(actions.messages, Modifier.align(Alignment.BottomCenter))
        }
    }
    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = day.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    showDatePicker = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(stringResource(android.R.string.cancel)) } }
        ) { DatePicker(state) }
    }

}

@Composable
private fun DaySummary(label: Int, value: String, color: androidx.compose.ui.graphics.Color, tag: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Text(value, Modifier.testTag(tag), color = color, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
    }
}
