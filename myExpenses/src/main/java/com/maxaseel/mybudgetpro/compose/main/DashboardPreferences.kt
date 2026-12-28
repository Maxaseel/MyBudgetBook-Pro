package com.maxaseel.mybudgetpro.compose.main

import androidx.annotation.StringRes
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey

internal enum class DashboardFooterAmount(@param:StringRes val label: Int) {
    Empty(R.string.general_amount_empty),
    CashFlow(R.string.dashboard_cash_flow),
    Balance(R.string.dashboard_current_balance)
}

internal enum class DashboardFooterTone { Income, Expense, Neutral }

internal fun dashboardFooterTone(amount: Long, visible: Boolean): DashboardFooterTone =
    when {
        !visible || amount == 0L -> DashboardFooterTone.Neutral
        amount < 0L -> DashboardFooterTone.Expense
        else -> DashboardFooterTone.Income
    }

internal data class DashboardTabChoice(val tab: DashboardTab, val visible: Boolean)

internal fun dashboardTabChoices(setting: String?): List<DashboardTabChoice> {
    val saved = setting.orEmpty().split(',').mapNotNull { token ->
        DashboardTab.entries.find { it.name == token.removePrefix("!") }?.let {
            DashboardTabChoice(it, it == DashboardTab.Transactions || !token.startsWith("!"))
        }
    }.distinctBy { it.tab }
    return saved + DashboardTab.entries.filter { tab -> saved.none { it.tab == tab } }
        .map { DashboardTabChoice(it, true) }
}

internal data class DashboardPreferences(
    val tabs: List<DashboardTab>,
    val start: DashboardTab,
    val icons: Boolean,
    val scrollToolbar: Boolean,
    val left: DashboardFooterAmount,
    val right: DashboardFooterAmount,
    val confirmExit: Boolean,
    val monthStart: Int,
    val watchEnabled: Boolean,
    val clearedBalanceOnly: Boolean
) {
    companion object {
        fun read(prefs: PrefHandler): DashboardPreferences {
            val tabs = dashboardTabChoices(prefs.getString(PrefKey.DASHBOARD_TABS))
                .filter { it.visible }.map { it.tab }
            val startName = prefs.getString(PrefKey.DASHBOARD_START_TAB)
            fun amount(key: PrefKey, fallback: DashboardFooterAmount): DashboardFooterAmount =
                DashboardFooterAmount.entries.find { it.name == prefs.getString(key) } ?: fallback
            return DashboardPreferences(
                tabs, tabs.find { it.name == startName } ?: if (startName == null && DashboardTab.Home in tabs)
                    DashboardTab.Home else DashboardTab.Transactions,
                prefs.getBoolean(PrefKey.DASHBOARD_TAB_ICONS, true),
                prefs.getBoolean(PrefKey.DASHBOARD_SCROLL_TOOLBAR, false),
                amount(PrefKey.DASHBOARD_FOOTER_LEFT, DashboardFooterAmount.CashFlow),
                amount(PrefKey.DASHBOARD_FOOTER_RIGHT, DashboardFooterAmount.Balance),
                prefs.getBoolean(PrefKey.DASHBOARD_CONFIRM_EXIT, false),
                prefs.monthStart.coerceIn(1, 31),
                prefs.getBoolean(PrefKey.INPUT_WATCH, false),
                prefs.getBoolean(PrefKey.INPUT_CLEARING, true) &&
                    prefs.getBoolean(PrefKey.INPUT_CLEARED_BALANCE, false)
            )
        }
    }
}
