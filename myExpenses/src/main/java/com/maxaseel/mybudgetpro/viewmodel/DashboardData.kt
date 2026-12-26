package com.maxaseel.mybudgetpro.viewmodel

import java.time.LocalDate
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

data class DashboardEntry(
    val date: LocalDate,
    val amount: Long,
    val category: String?,
    val title: String?,
    val isPart: Boolean,
    val isSplit: Boolean
)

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
        if (entry.isPart) totals else totals.plus(entry.amount)
    }

data class CalendarGroup(
    val date: LocalDate,
    val income: Long,
    val expenses: Long,
    val transfers: Long
)

data class CalendarDay(
    val date: LocalDate,
    val income: Long,
    val expenses: Long,
    val balance: Long
) {
    val cashFlow: Long get() = income + expenses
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
