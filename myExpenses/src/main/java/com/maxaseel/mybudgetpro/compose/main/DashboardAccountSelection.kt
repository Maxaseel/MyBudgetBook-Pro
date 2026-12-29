package com.maxaseel.mybudgetpro.compose.main

import android.content.SharedPreferences
import androidx.core.content.edit

internal object DashboardAccountSelection {
    private const val KEY = "dashboard_selected_account_ids"

    fun read(preferences: SharedPreferences): List<Long>? =
        preferences
            .getStringSet(KEY, null)
            ?.mapNotNull(String::toLongOrNull)
            ?.sorted()
            ?.takeIf { it.isNotEmpty() }

    fun save(preferences: SharedPreferences, ids: List<Long>?) {
        preferences.edit {
            if (ids.isNullOrEmpty()) {
                remove(KEY)
            } else {
                putStringSet(KEY, ids.map(Long::toString).toSet())
            }
        }
    }
}
