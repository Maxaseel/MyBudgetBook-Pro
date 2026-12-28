package com.maxaseel.mybudgetpro.viewmodel

import java.time.LocalDate
import java.time.YearMonth
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import com.maxaseel.mybudgetpro.db2.DEFAULT_CATEGORY_PATH_SEPARATOR
import com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE
import com.maxaseel.mybudgetpro.model.Grouping
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

/** A dashboard month uses the same inclusive boundaries as the transaction grouping. */
internal fun dashboardMonthRange(month: LocalDate, startDay: Int): Pair<LocalDate, LocalDate> =
    Grouping.getMonthRange(month.year, month.monthValue - 1, startDay.coerceIn(1, 31))

internal fun dashboardMonthFor(date: LocalDate, startDay: Int): YearMonth {
    val month = YearMonth.from(date)
    return if (date < dashboardMonthRange(date, startDay).first) month.minusMonths(1) else month
}

data class DashboardEntry(
    val date: LocalDate,
    val amount: Long,
    val category: String?,
    val title: String?,
    val isPart: Boolean,
    val isSplit: Boolean,
    val transactionId: Long = 0,
    val accountId: Long = 0,
    val parentId: Long? = null,
    val status: Int = 0,
    val isTransfer: Boolean = false,
    val comment: String? = null,
    val transferPeerId: Long? = null,
    val crStatus: com.maxaseel.mybudgetpro.model.CrStatus = com.maxaseel.mybudgetpro.model.CrStatus.UNRECONCILED,
    val comment2: String? = null,
    val comment3: String? = null
) {
    val detailTransactionId: Long get() = if (isPart) parentId ?: transactionId else transactionId
}

data class DashboardTotals(
    val income: Long = 0,
    val expenses: Long = 0,
    val incomeCount: Int = 0,
    val expenseCount: Int = 0
) {
    val balance: Long get() = income + expenses

    fun plus(amount: Long) = when {
        amount > 0 -> copy(income = income + amount, incomeCount = incomeCount + 1)
        amount < 0 -> copy(expenses = expenses + amount, expenseCount = expenseCount + 1)
        else -> this
    }
}

fun Iterable<DashboardEntry>.dashboardTotals() =
    fold(DashboardTotals()) { totals, entry ->
        if (entry.isPart || entry.status == STATUS_ARCHIVE) totals else totals.plus(entry.amount)
    }

internal fun Iterable<DashboardEntry>.dashboardCashFlow(through: LocalDate?, ignoreTransfers: Boolean): Long =
    asSequence().filter {
        !it.isPart && it.status != STATUS_ARCHIVE && (through == null || it.date <= through) &&
            (!ignoreTransfers || !it.isTransfer)
    }.sumOf { it.amount }

internal fun dashboardBudgetAdjustment(remainders: List<Long>, exhaust: Boolean): Long =
    if (exhaust) remainders.sumOf { it.coerceAtLeast(0) } else remainders.sum().coerceAtLeast(0)

data class DashboardCategoryAmount(val label: String?, val amount: Long, val path: String? = label)

data class DashboardCategoryGroup(
    val label: String?,
    val amount: Long,
    val children: List<DashboardCategoryAmount>
)

/** Split parents are excluded because their parts already carry the category amounts. */
fun Iterable<DashboardEntry>.dashboardCategoryGroups(month: LocalDate, endExclusive: LocalDate = month.plusMonths(1)): List<DashboardCategoryGroup> =
    asSequence()
        .filter { it.date >= month && it.date < endExclusive && !it.isSplit && it.status != STATUS_ARCHIVE }
        .groupBy { it.category?.substringBefore(DEFAULT_CATEGORY_PATH_SEPARATOR) }
        .map { (root, entries) ->
            val children = entries.groupBy { it.category }.map { (path, rows) ->
                DashboardCategoryAmount(
                    path?.substringAfter(DEFAULT_CATEGORY_PATH_SEPARATOR, path), rows.sumOf { it.amount }, path
                )
            }
                .sortedByDescending { kotlin.math.abs(it.amount.toDouble()) }
            DashboardCategoryGroup(root, entries.sumOf { it.amount }, children)
        }
        .sortedByDescending { kotlin.math.abs(it.amount.toDouble()) }

fun Iterable<DashboardEntry>.dashboardCategoryEntries(
    month: LocalDate, path: String?, includeDescendants: Boolean, endExclusive: LocalDate = month.plusMonths(1)
): List<DashboardEntry> = filter { entry ->
    entry.date >= month && entry.date < endExclusive && !entry.isSplit &&
        entry.status != STATUS_ARCHIVE &&
        (entry.category == path || (path != null && includeDescendants &&
            entry.category?.startsWith(path + DEFAULT_CATEGORY_PATH_SEPARATOR) == true))
}

fun List<FullAccount>.dashboardCombinedBalance(avoidDoubleCountingChildren: Boolean): Long {
    val selectedIds = map { it.id }.toSet()
    return filter { !avoidDoubleCountingChildren || it.parentId !in selectedIds }
        .sumOf { it.equivalentEffectiveBalance }
}

data class CalendarGroup(
    val date: LocalDate,
    val income: Long,
    val expenses: Long,
    val transfers: Long
)

data class OverviewMonth(
    val month: YearMonth,
    val income: Long,
    val expenses: Long,
    val balance: Long
) {
    val cashFlow: Long get() = income + expenses
}

/** Cash flow may be filtered, while the running balance uses the complete account history. */
fun overviewMonths(
    month: LocalDate,
    openingBalance: Long,
    balanceGroups: List<CalendarGroup>,
    displayedGroups: List<CalendarGroup> = balanceGroups,
    monthStart: Int = 1
): List<OverviewMonth> {
    val first = YearMonth.from(month).minusMonths(3)
    val balancesByMonth = balanceGroups.groupBy { dashboardMonthFor(it.date, monthStart) }
    val displayedByMonth = displayedGroups.groupBy { dashboardMonthFor(it.date, monthStart) }
    var balance = openingBalance + balancesByMonth.entries.asSequence()
        .filter { it.key < first }.flatMap { it.value.asSequence() }
        .sumOf { it.income + it.expenses + it.transfers }
    return List(12) { offset ->
        val current = first.plusMonths(offset.toLong())
        balance += balancesByMonth[current].orEmpty().sumOf { it.income + it.expenses + it.transfers }
        val displayed = displayedByMonth[current].orEmpty()
        OverviewMonth(current, displayed.sumOf { it.income }, displayed.sumOf { it.expenses }, balance)
    }
}

data class CalendarDay(
    val date: LocalDate,
    val income: Long,
    val expenses: Long,
    val balance: Long
) {
    val cashFlow: Long get() = income + expenses
}

/** Calculate a day's totals even when it is outside the current calendar grid. */
fun calendarDay(date: LocalDate, openingBalance: Long, groups: List<CalendarGroup>): CalendarDay {
    val current = groups.filter { it.date == date }
    return CalendarDay(
        date,
        current.sumOf { it.income },
        current.sumOf { it.expenses },
        openingBalance + groups.asSequence().filter { it.date <= date }
            .sumOf { it.income + it.expenses + it.transfers }
    )
}

fun calendarDays(month: LocalDate, openingBalance: Long, groups: List<CalendarGroup>): List<CalendarDay> {
    val start = month.withDayOfMonth(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val byDay = groups.groupBy { it.date }
    var balance = openingBalance + groups.asSequence().filter { it.date < start }
        .sumOf { it.income + it.expenses + it.transfers }
    return List(42) { offset ->
        val date = start.plusDays(offset.toLong())
        val entries = byDay[date].orEmpty()
        val income = entries.sumOf { it.income }
        val expenses = entries.sumOf { it.expenses }
        balance += income + expenses + entries.sumOf { it.transfers }
        CalendarDay(date, income, expenses, balance)
    }
}
