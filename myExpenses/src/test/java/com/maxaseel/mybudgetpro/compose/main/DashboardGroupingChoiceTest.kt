package com.maxaseel.mybudgetpro.compose.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DashboardGroupingChoiceTest {
    @Test fun explicitChoiceIsRememberedForTheSelectedAccount() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val selected = 81264L
        val other = 81265L
        assertThat(DashboardGroupingChoice.wasChosen(context, selected)).isFalse()
        DashboardGroupingChoice.markChosen(context, selected)
        assertThat(DashboardGroupingChoice.wasChosen(context, selected)).isTrue()
        assertThat(DashboardGroupingChoice.wasChosen(context, other)).isFalse()
    }
}
