package com.maxaseel.mybudgetpro.compose.main

import android.content.Context

/** Records explicit choices so the dashboard's daily default does not override them. */
internal object DashboardGroupingChoice {
    private const val PREFERENCES = "dashboard_grouping_preferences"
    private fun key(accountId: Long) = "explicit_grouping_$accountId"

    fun wasChosen(context: Context, accountId: Long): Boolean =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getBoolean(key(accountId), false)

    fun markChosen(context: Context, accountId: Long) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putBoolean(key(accountId), true).apply()
    }
}
