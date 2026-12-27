package com.maxaseel.mybudgetpro.compose.main

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.viewmodel.CalendarGroup
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import java.time.LocalDate
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardMonthTransactionsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tabsTotalsSortAndActionsUseSelectedPeriod() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val month = LocalDate.of(2026, 11, 1)
        val start = month.withDayOfMonth(15)
        val entries = listOf(
            DashboardEntry(start, -100, "Food", "Lunch", false, false, 1, 10),
            DashboardEntry(start.plusDays(1), 400, "Pay", "Salary", false, false, 2, 11),
            DashboardEntry(start.minusDays(1), -500, "Food", "Earlier", false, false, 3, 10),
            DashboardEntry(start.plusMonths(1), -900, "Food", "Later", false, false, 4, 10)
        )
        val accounts = listOf(
            FullAccount(id = 10, label = "Cash", currencyUnit = CurrencyUnit.DebugInstance, type = AccountType.CASH),
            FullAccount(id = 11, label = "Bank", currencyUnit = CurrencyUnit.DebugInstance, type = AccountType.BANK)
        )
        var opened = 0L
        var added = false
        var closed = false
        compose.setContent {
            MaterialTheme {
                DashboardMonthTransactions(month, start, start.plusMonths(1), entries, accounts, "Accounts",
                    listOf(CalendarGroup(start, 0, -100, 0), CalendarGroup(start.plusDays(1), 400, 0, 0)),
                    50, Locale.US, { it.toString() }, { closed = true }, { opened = it.transactionId }, { added = true })
            }
        }
        compose.onNodeWithTag("month_transactions").performScrollToNode(hasText("Lunch"))
        compose.onNodeWithText("Lunch").assertIsDisplayed()
        compose.onNodeWithText("Earlier").assertDoesNotExist()
        compose.onNodeWithText("Later").assertDoesNotExist()
        compose.onNodeWithTag("month_total").assertTextEquals("300")
        compose.onNodeWithText("350").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.dashboard_category_expenses)).performClick()
        compose.onNodeWithText("Salary").assertDoesNotExist()
        compose.onNodeWithTag("month_total").assertTextEquals("-100")
        compose.onNodeWithText("Lunch").performClick()
        compose.runOnIdle { assertThat(opened).isEqualTo(1L) }
        compose.onNodeWithText(context.getString(R.string.dashboard_category_income)).performClick()
        compose.onNodeWithText("Salary").assertIsDisplayed()
        compose.onNodeWithTag("month_total").assertTextEquals("400")
        compose.onNodeWithContentDescription(context.getString(R.string.sort_order)).performClick()
        compose.onNodeWithText(context.getString(R.string.month_sort_date_flow_new)).performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.menu_create_transaction)).performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.menu_close)).performClick()
        compose.runOnIdle { assertThat(added).isTrue(); assertThat(closed).isTrue() }
    }

    @Test fun amountAndNameSortApplyAcrossAccounts() {
        val day = LocalDate.of(2026, 11, 1)
        val rows = listOf(
            DashboardEntry(day, -20, "Z", "Zaid", false, false, 1, 1),
            DashboardEntry(day, 10, "A", "Ali", false, false, 2, 2)
        )
        assertThat(monthSortedRows(rows, MonthSort.AmountLargest, emptyMap(), Locale.US).map { it.amount })
            .containsExactly(10L, -20L).inOrder()
        assertThat(monthSortedRows(rows, MonthSort.NameAscending, emptyMap(), Locale.US).map { it.title })
            .containsExactly("Ali", "Zaid").inOrder()
        val transfer = DashboardEntry(day, -5, null, "Transfer", false, false, 3, 1, isTransfer = true)
        assertThat(monthDetailRows(rows + transfer, day, day.plusMonths(1), 0)).contains(transfer)
        assertThat(monthDetailRows(rows + transfer, day, day.plusMonths(1), 1)).doesNotContain(transfer)
        assertThat(monthDetailRows(rows + transfer, day, day.plusMonths(1), 2)).doesNotContain(transfer)
    }
}
