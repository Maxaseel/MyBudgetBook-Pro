package com.maxaseel.mybudgetpro.compose.main

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.dashboardTotals
import java.text.Collator
import java.time.LocalDate
import java.util.Locale

internal enum class StatisticsGroup(val label: Int) {
    Categories(R.string.dashboard_category_breakdown),
    CashFlow(R.string.statistics_accounts_cash_flow),
    Balance(R.string.statistics_accounts_balance)
}

internal enum class StatisticsSort(val label: Int) {
    Amount(R.string.amount), Name(R.string.statistics_sort_name);

    fun <T> order(items: List<T>, locale: Locale, title: (T) -> String, amount: (T) -> Long): List<T> {
        val names = compareBy<T, String>(Collator.getInstance(locale), title)
        return items.sortedWith(if (this == Name) names
        else compareByDescending<T> { kotlin.math.abs(amount(it).toDouble()) }.then(names))
    }
}

internal data class StatisticsState(
    val options: Map<DashboardViewOption, Boolean>,
    val group: StatisticsGroup,
    val sort: StatisticsSort
) {
    operator fun get(option: DashboardViewOption) = options.getValue(option)

    fun save(prefs: SharedPreferences) {
        val edit = prefs.edit().putString("statistics_group", group.name).putString("statistics_sort", sort.name)
        options.forEach { (option, value) -> edit.putBoolean("statistics_${option.key}", value) }
        edit.apply()
    }

    companion object {
        fun read(prefs: SharedPreferences) = StatisticsState(
            DashboardViewOption.entries.associateWith { prefs.getBoolean("statistics_${it.key}", it.default) },
            StatisticsGroup.entries.find { it.name == prefs.getString("statistics_group", null) }
                ?: StatisticsGroup.Categories,
            StatisticsSort.entries.find { it.name == prefs.getString("statistics_sort", null) }
                ?: StatisticsSort.Amount
        )
    }
}

internal fun statisticsBudgetAdjustment(remainders: List<Long>, exhaust: Boolean): Long =
    remainders.sumOf { if (exhaust) it else it.coerceAtLeast(0) }

internal class StatisticsAmounts(
    entries: List<DashboardEntry>,
    start: LocalDate,
    val end: LocalDate,
    val today: LocalDate,
    val settings: StatisticsState
) {
    private val includeFuture = settings[DashboardViewOption.DailyBalance]
    private val ignoreTransfers = settings[DashboardViewOption.IgnoreTransfers]
    private val cutoff = if (includeFuture) end else minOf(today, end)
    private val parents = entries.filterNot { it.isPart || it.status == STATUS_ARCHIVE }
    private val period = parents.filter { it.date >= start && it.date <= cutoff }

    val totals = period.filterNot { it.isTransfer }.dashboardTotals()
    val cashFlow = period.filterNot { ignoreTransfers && it.isTransfer }.sumOf { it.amount }
    val categoryEntries = entries.filter { !it.isTransfer && it.date >= start && it.date <= end }
    val visibleCategories = categoryEntries.filter(::visible)
    val countedCategories = categoryEntries.filter { it.date <= cutoff }
    private val flowByAccount = period.filterNot { ignoreTransfers && it.isTransfer }.groupBy { it.accountId }
    private val movementsByAccount = parents.groupBy { it.accountId }

    fun visible(entry: DashboardEntry) = !settings[DashboardViewOption.HideFuture] || entry.date <= today

    fun futureOnly(rows: List<DashboardEntry>) = includeFuture && rows.isNotEmpty() &&
        rows.all { it.date > today }

    fun accountFlow(id: Long) = flowByAccount[id].orEmpty().sumOf { it.amount }
    fun accountFlowVisible(id: Long) = flowByAccount[id]?.any(::visible) == true
    fun accountFlowFuture(id: Long) = futureOnly(flowByAccount[id].orEmpty())
    fun balanceDelta(id: Long? = null): Long {
        val rows = id?.let { movementsByAccount[it].orEmpty() } ?: parents
        return if (cutoff >= today) rows.filter { it.date > today && it.date <= cutoff }.sumOf { it.amount }
        else -rows.filter { it.date > cutoff && it.date <= today }.sumOf { it.amount }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> StatisticsChoiceSheet(
    title: Int,
    options: List<T>,
    current: T,
    label: (T) -> Int,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 12.dp))
            options.forEach { option ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                        selected = option == current,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) }
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = option == current, onClick = null)
                    Text(stringResource(label(option)), Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}
