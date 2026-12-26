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
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import java.time.LocalDate
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardCategoryTransactionsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun filtersTransactionsByCategoryAndTypeAndOpensTheSelectedRow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val month = LocalDate.of(2026, 12, 1)
        val entries = listOf(
            DashboardEntry(month, -100, "Root > Child", "Lunch", false, false, 1, 10),
            DashboardEntry(month.plusDays(1), -50, "Root > Child", "Ticket", false, false, 2, 10),
            DashboardEntry(month, 400, "Root > Child", "Salary", false, false, 3, 11),
            DashboardEntry(month, -999, "Other > Child", "Outside", false, false, 4, 10),
            DashboardEntry(month.plusMonths(1), -999, "Root > Child", "Later", false, false, 5, 10)
        )
        val accounts = listOf(
            FullAccount(id = 10, label = "Cash", currencyUnit = CurrencyUnit.DebugInstance, type = AccountType.CASH),
            FullAccount(id = 11, label = "Bank", currencyUnit = CurrencyUnit.DebugInstance, type = AccountType.BANK)
        )
        var selected = 0L
        var closed = false
        compose.setContent {
            MaterialTheme {
                DashboardCategoryTransactions(
                    DashboardCategorySelection("Root > Child", "Child (Root)", false), month, entries,
                    accounts, "Selected accounts", Locale.US, { it.toString() },
                    onClose = { closed = true }, onTransaction = { selected = it.transactionId }
                )
            }
        }
        compose.onNodeWithText("Lunch").assertIsDisplayed()
        compose.onNodeWithText("Outside").assertDoesNotExist()
        compose.onNodeWithText("Later").assertDoesNotExist()
        compose.onNodeWithTag("category_transaction_total").assertTextEquals("250")

        compose.onNodeWithText(context.getString(R.string.dashboard_category_expenses)).performClick()
        compose.onNodeWithText("Salary").assertDoesNotExist()
        compose.onNodeWithTag("category_transaction_total").assertTextEquals("-150")
        compose.onNodeWithContentDescription(context.getString(R.string.sort_order)).performClick()
        compose.onNodeWithText(context.getString(R.string.export_date_newest)).performClick()
        compose.onNodeWithText("Lunch").performClick()
        compose.runOnIdle { assertThat(selected).isEqualTo(1L) }

        compose.onNodeWithText(context.getString(R.string.dashboard_category_income)).performClick()
        compose.onNodeWithText("Lunch").assertDoesNotExist()
        compose.onNodeWithText("Salary").assertIsDisplayed()
        compose.onNodeWithTag("category_transaction_total").assertTextEquals("400")
        compose.onNodeWithContentDescription(context.getString(R.string.menu_close)).performClick()
        compose.runOnIdle { assertThat(closed).isTrue() }
    }
}
