package com.maxaseel.mybudgetpro.compose.main

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DashboardFooterToneTest {
    @Test fun positiveNegativeAndZeroAmounts() {
        assertThat(dashboardFooterTone(1, true)).isEqualTo(DashboardFooterTone.Income)
        assertThat(dashboardFooterTone(-1, true)).isEqualTo(DashboardFooterTone.Expense)
        assertThat(dashboardFooterTone(0, true)).isEqualTo(DashboardFooterTone.Neutral)
    }

    @Test fun hiddenAmountsDoNotRevealTheirSign() {
        assertThat(dashboardFooterTone(1, false)).isEqualTo(DashboardFooterTone.Neutral)
        assertThat(dashboardFooterTone(-1, false)).isEqualTo(DashboardFooterTone.Neutral)
    }
}
