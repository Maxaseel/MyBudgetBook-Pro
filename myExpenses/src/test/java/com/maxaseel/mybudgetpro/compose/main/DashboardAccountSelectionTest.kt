package com.maxaseel.mybudgetpro.compose.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DashboardAccountSelectionTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun reopeningRestoresTheConfirmedAccountSelection() {
        assertThat(DashboardAccountSelection.read(preferences())).isNull()

        DashboardAccountSelection.save(preferences(), listOf(42L))
        assertThat(DashboardAccountSelection.read(preferences())).containsExactly(42L)

        DashboardAccountSelection.save(preferences(), listOf(42L, 7L))
        assertThat(DashboardAccountSelection.read(preferences())).containsExactly(7L, 42L).inOrder()
    }

    @Test
    fun choosingAllAccountsClearsTheSavedSelection() {
        DashboardAccountSelection.save(preferences(), listOf(42L))

        DashboardAccountSelection.save(preferences(), null)

        assertThat(DashboardAccountSelection.read(preferences())).isNull()
    }

    private fun preferences() =
        context.getSharedPreferences("dashboard_account_selection_test", Context.MODE_PRIVATE)
}
