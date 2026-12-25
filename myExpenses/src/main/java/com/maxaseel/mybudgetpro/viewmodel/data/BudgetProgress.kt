package com.maxaseel.mybudgetpro.viewmodel.data

import com.maxaseel.mybudgetpro.db2.BudgetPeriod

data class BudgetProgress(
    val title: String,
    val currency: String,
    val groupInfo: BudgetPeriod,
    val allocated: Long,
    val spent: Long,
    val totalDays: Long,
    /**
     *  currentDay is today related to start of period, i.e:
     *  it is < 0 for future periods and > totalDays for past periods
     */
    val currentDay: Long
) {
    val remainingBudget: Long = allocated - spent
    val remainingDays = totalDays - currentDay.coerceAtLeast(0)
}
