package com.maxaseel.mybudgetpro.compose.main

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardTransactionFooterTest {
    @get:Rule val compose = createComposeRule()

    @Test fun addButtonIsCenteredOverFooterAndItsEntireAreaIsClickable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var adds = 0
        var picks = 0
        compose.setContent {
            MaterialTheme {
                DashboardTransactionFooter(enabled = true, onAdd = { adds++ }) {
                    Box(Modifier.fillMaxWidth().height(72.dp).clickable { picks++ }.testTag("footer"))
                }
            }
        }
        val button = compose.onNodeWithContentDescription(context.getString(R.string.menu_create_transaction))
        val buttonBounds = button.fetchSemanticsNode().boundsInRoot
        val footerBounds = compose.onNodeWithTag("footer").fetchSemanticsNode().boundsInRoot
        val density = compose.density.density
        assertThat(buttonBounds.width / density).isWithin(0.5f).of(56f)
        assertThat(buttonBounds.height / density).isWithin(0.5f).of(56f)
        assertThat(buttonBounds.center.x).isWithin(1f).of(footerBounds.center.x)
        assertThat(buttonBounds.center.y).isWithin(2f * density).of(footerBounds.top)
        button.performTouchInput { click(Offset(center.x, height * 0.2f)) }
        button.performTouchInput { click(Offset(center.x, height * 0.8f)) }
        compose.runOnIdle { assertThat(adds).isEqualTo(2); assertThat(picks).isEqualTo(0) }
    }

    @Test fun budgetButtonMatchesReferencePositionInBothLayoutDirections() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var direction by mutableStateOf(LayoutDirection.Ltr)
        var additions = 0
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MaterialTheme {
                    DashboardTransactionFooter(
                        enabled = true,
                        onAdd = { additions++ },
                        addDescription = R.string.menu_create_budget,
                        alignRight = true
                    ) {
                        Box(Modifier.fillMaxWidth().height(72.dp).testTag("footer"))
                    }
                }
            }
        }
        val button = compose.onNodeWithContentDescription(context.getString(R.string.menu_create_budget))
        fun assertPosition() {
            val bounds = button.fetchSemanticsNode().boundsInRoot
            val footer = compose.onNodeWithTag("footer").fetchSemanticsNode().boundsInRoot
            val density = compose.density.density
            assertThat(bounds.width / density).isWithin(0.5f).of(56f)
            assertThat(bounds.height / density).isWithin(0.5f).of(56f)
            assertThat((footer.right - bounds.right) / density).isWithin(0.5f).of(16f)
            assertThat(bounds.center.y).isWithin(2f * density).of(footer.top)
        }
        assertPosition()
        button.performTouchInput { click() }
        compose.runOnIdle { direction = LayoutDirection.Rtl }
        assertPosition()
        button.performTouchInput { click() }
        compose.runOnIdle { assertThat(additions).isEqualTo(2) }
    }

    @Test fun overviewAndBudgetUseTheirOwnActionsAndExistingPortfolioRules() {
        assertThat(dashboardFooterAdd(DashboardTab.Overview, false))
            .isEqualTo(DashboardFooterAdd.Transaction)
        assertThat(dashboardFooterAdd(DashboardTab.Overview, true))
            .isEqualTo(DashboardFooterAdd.Transaction)
        assertThat(dashboardFooterAdd(DashboardTab.Budgets, true))
            .isEqualTo(DashboardFooterAdd.Budget)
        assertThat(dashboardFooterAdd(DashboardTab.Transactions, false))
            .isEqualTo(DashboardFooterAdd.Transaction)
        assertThat(dashboardFooterAdd(DashboardTab.Transactions, true)).isNull()
        assertThat(dashboardFooterAdd(DashboardTab.Statistics, true)).isNull()
        assertThat(dashboardFooterAdd(DashboardTab.Savings, false)).isNull()
    }

    @Test fun sealedAccountDisablesAdd() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent {
            MaterialTheme {
                DashboardTransactionFooter(enabled = false, onAdd = {}) {
                    Box(Modifier.fillMaxWidth().height(72.dp))
                }
            }
        }
        compose.onNodeWithContentDescription(context.getString(R.string.menu_create_transaction)).assertIsNotEnabled()
    }
}
