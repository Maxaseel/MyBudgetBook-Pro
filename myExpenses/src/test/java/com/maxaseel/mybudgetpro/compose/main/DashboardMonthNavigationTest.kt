package com.maxaseel.mybudgetpro.compose.main

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.R
import java.time.LocalDate
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardMonthNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun monthArrowsFollowTheirPhysicalDirectionsAcrossYears() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var month by mutableStateOf(LocalDate.of(2026, 12, 1))
        var direction by mutableStateOf(LayoutDirection.Rtl)
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MaterialTheme {
                    DashboardMonthNavigation(month, Locale.ENGLISH, { month = it }, {}, {})
                }
            }
        }
        val previous = compose.onNodeWithContentDescription(context.getString(R.string.dashboard_previous_month))
        val next = compose.onNodeWithContentDescription(context.getString(R.string.dashboard_next_month))
        fun checkArrows() {
            assertThat(previous.fetchSemanticsNode().boundsInRoot.center.x)
                .isLessThan(next.fetchSemanticsNode().boundsInRoot.center.x)
            next.performClick()
            compose.runOnIdle { assertThat(month).isEqualTo(LocalDate.of(2027, 1, 1)) }
            previous.performClick()
            compose.runOnIdle { assertThat(month).isEqualTo(LocalDate.of(2026, 12, 1)) }
            previous.performClick()
            compose.runOnIdle { assertThat(month).isEqualTo(LocalDate.of(2026, 11, 1)) }
            next.performClick()
            compose.runOnIdle { assertThat(month).isEqualTo(LocalDate.of(2026, 12, 1)) }
        }
        checkArrows()
        compose.runOnIdle { direction = LayoutDirection.Ltr }
        checkArrows()
    }

    @Test
    fun monthPickerAndFilterRemainUsable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var pickerClicks = 0
        var filterClicks = 0
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme {
                    DashboardMonthNavigation(
                        LocalDate.of(2026, 12, 1), Locale.ENGLISH, {},
                        { pickerClicks++ }, { filterClicks++ }
                    )
                }
            }
        }
        compose.onNodeWithText("December").performClick()
        compose.onNodeWithText("2026").performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.filter)).performClick()
        compose.runOnIdle { assertThat(pickerClicks).isEqualTo(2); assertThat(filterClicks).isEqualTo(1) }
    }
}
