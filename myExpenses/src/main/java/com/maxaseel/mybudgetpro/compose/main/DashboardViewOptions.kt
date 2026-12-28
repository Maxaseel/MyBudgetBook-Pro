package com.maxaseel.mybudgetpro.compose.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.viewmodel.BudgetListViewModel
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.dashboardBudgetAdjustment
import java.time.LocalDate

internal enum class DashboardViewOption(
    val key: String,
    val title: Int,
    val description: Int,
    val default: Boolean = false
) {
    DailyBalance("dashboard_daily_balance", R.string.dashboard_daily_balance,
        R.string.dashboard_daily_balance_description, true),
    HideFuture("dashboard_hide_future", R.string.dashboard_hide_future,
        R.string.dashboard_hide_future_description),
    IncludeBudgets("dashboard_include_budgets", R.string.dashboard_include_budgets,
        R.string.dashboard_include_budgets_description),
    ExhaustBudgets("dashboard_exhaust_budgets", R.string.dashboard_exhaust_budgets,
        R.string.dashboard_exhaust_budgets_description, true),
    IgnoreTransfers("dashboard_ignore_transfers", R.string.dashboard_ignore_transfers,
        R.string.dashboard_ignore_transfers_description)
}

@Composable
internal fun DashboardBudgetAdjustment(
    start: LocalDate,
    end: LocalDate,
    today: LocalDate,
    accountIds: Set<Long>,
    allAccounts: Boolean,
    currency: String,
    exhaust: Boolean,
    entries: List<DashboardEntry>,
    retainOverspent: Boolean = false
): Long {
    val context = LocalContext.current
    val model: BudgetListViewModel = viewModel()
    remember(model) { context.injector.inject(model) }
    val (_, groups) = model.dataGrouped.collectAsStateWithLifecycle().value
    val budgets = remember(groups, accountIds, allAccounts, currency) {
        groups.flatMap { it.second }.filter { budget ->
            budget.currency == currency &&
                (budget.accountId in accountIds || (allAccounts && budget.accountId <= 0))
        }
    }
    val adjustment by produceState(0L, budgets, entries) {
        val remainders = model.projectedBudgetRemainders(budgets, start, end, today)
        value = if (retainOverspent) statisticsBudgetAdjustment(remainders, exhaust)
        else dashboardBudgetAdjustment(remainders, exhaust)
    }
    return adjustment
}
