package com.maxaseel.mybudgetpro.compose.main

import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class DashboardPreferencesTest {
    @Test
    fun savedOrderAndVisibilityApplyWhileTransactionsRemainAvailable() {
        val prefs = mock<PrefHandler>()
        whenever(prefs.getString(PrefKey.DASHBOARD_TABS)).thenReturn("Overview,!Transactions,!Calendar,Home,Overview")
        whenever(prefs.getString(PrefKey.DASHBOARD_START_TAB)).thenReturn("Calendar")
        whenever(prefs.getString(PrefKey.DASHBOARD_FOOTER_RIGHT)).thenReturn("Empty")
        val preferences = DashboardPreferences.read(prefs)
        assertThat(preferences.tabs.take(3)).containsExactly(
            DashboardTab.Overview, DashboardTab.Transactions, DashboardTab.Home
        ).inOrder()
        assertThat(preferences.tabs).doesNotContain(DashboardTab.Calendar)
        assertThat(preferences.start).isEqualTo(DashboardTab.Transactions)
        assertThat(preferences.right).isEqualTo(DashboardFooterAmount.Empty)
    }
}
