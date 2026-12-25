package com.maxaseel.mybudgetpro.viewmodel

import java.time.LocalDate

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
