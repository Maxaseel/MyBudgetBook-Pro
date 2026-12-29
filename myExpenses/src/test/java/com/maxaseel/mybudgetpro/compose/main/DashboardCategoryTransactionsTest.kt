package com.maxaseel.mybudgetpro.compose.main

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.TestTags
import com.maxaseel.mybudgetpro.compose.transactions.SelectionAction
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.MyExpensesViewModel
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import java.time.LocalDate
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardCategoryTransactionsTest : BaseTestWithRepository() {
    @get:Rule val compose = createComposeRule()

    @Test
    fun longPressAndTapOfferContextActionsAndSelectAllOnlyInTheOpenTab() {
        val viewModel = MyExpensesViewModel(application, SavedStateHandle())
        application.appComponent.inject(viewModel)
        val accountId =
            insertAccount("Selection account", currency = CurrencyUnit.DebugInstance.code)
        val account = FullAccount(
            id = accountId,
            label = "Selection account",
            currencyUnit = CurrencyUnit.DebugInstance,
            type = AccountType.CASH
        )
        val month = LocalDate.of(2026, 12, 1)
        val first = entry(accountId, month, "Lunch", -100, "Food")
        val second = entry(accountId, month, "Dinner", -200, "Food")
        val third = entry(accountId, month, "Groceries", -300, "Food")
        val income = entry(accountId, month, "Refund", 80, "Food")
        val outside = entry(accountId, month, "Ticket", -45, "Transport")
        var action: SelectionAction? = null
        showCategory(viewModel, account, month, listOf(first, second, third, income, outside)) {
            action = it
        }
        compose.onNodeWithText(application.getString(R.string.dashboard_category_expenses))
            .performClick()
        compose.onNodeWithText("Lunch").performTouchInput { longClick() }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag(TestTags.CAB).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(application.getString(R.string.menu_clone_transaction))
            .performClick()
        compose.runOnIdle { assertThat(action).isEqualTo(SelectionAction.Clone) }
        compose.onNodeWithText("Dinner").performClick()
        compose.waitUntil(5_000) { viewModel.selectionState.value.size == 2 }
        compose.onNodeWithContentDescription(application.getString(R.string.selection_new_comment))
            .performClick()
        compose.runOnIdle { assertThat(action).isEqualTo(SelectionAction.EditComment) }
        compose.onNodeWithTag(TestTags.OVERFLOW_MENU).performClick()
        compose.onNodeWithText(application.getString(android.R.string.selectAll)).performClick()
        compose.waitUntil(5_000) { viewModel.selectionState.value.size == 3 }
        compose.runOnIdle {
            assertThat(viewModel.selectionState.value.map { it.id }).containsExactly(
                first.transactionId,
                second.transactionId,
                third.transactionId
            )
        }
        compose.onNodeWithTag("category_transaction_pager").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Refund").assertIsDisplayed()
        compose.onNodeWithTag(TestTags.CAB).assertDoesNotExist()
        compose.runOnIdle { assertThat(viewModel.selectionState.value).isEmpty() }
    }

    @Test
    fun swipesFollowTabsInBothLayoutDirections() {
        val day = LocalDate.of(2026, 12, 1)
        val entries = listOf(
            DashboardEntry(day, -100, "Food", "Lunch", false, false, 1, 10),
            DashboardEntry(day, 400, "Food", "Salary", false, false, 2, 10)
        )
        val account = FullAccount(
            id = 10,
            label = "Cash",
            currencyUnit = CurrencyUnit.DebugInstance,
            type = AccountType.CASH
        )
        var direction by mutableStateOf(LayoutDirection.Ltr)
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MaterialTheme {
                    DashboardCategoryTransactions(
                        DashboardCategorySelection("Food", "Food", false),
                        day,
                        entries,
                        listOf(account),
                        "Cash",
                        Locale.US,
                        Long::toString,
                        onClose = {},
                        onTransaction = {}
                    )
                }
            }
        }
        val pager = compose.onNodeWithTag("category_transaction_pager")
        val expenses = compose.onNodeWithText(
            application.getString(R.string.dashboard_category_expenses)
        )
        val income = compose.onNodeWithText(
            application.getString(R.string.dashboard_category_income)
        )
        pager.performTouchInput { swipeLeft() }
        expenses.assertIsSelected()
        compose.onNodeWithTag("category_transaction_total").assertTextEquals("-100")
        pager.performTouchInput { swipeLeft() }
        income.assertIsSelected()
        compose.onNodeWithTag("category_transaction_total").assertTextEquals("400")
        pager.performTouchInput { swipeRight() }
        expenses.assertIsSelected()
        compose.runOnIdle { direction = LayoutDirection.Rtl }
        pager.performTouchInput { swipeRight() }
        income.assertIsSelected()
        pager.performTouchInput { swipeLeft() }
        expenses.assertIsSelected()
    }

    private fun showCategory(
        viewModel: MyExpensesViewModel,
        account: FullAccount,
        month: LocalDate,
        entries: List<DashboardEntry>,
        onAction: (SelectionAction) -> Unit
    ) {
        compose.setContent {
            MaterialTheme {
                DashboardCategoryTransactions(
                    selection = DashboardCategorySelection("Food", "Food", false),
                    month = month,
                    entries = entries,
                    accounts = listOf(account),
                    accountTitle = account.label,
                    locale = Locale.US,
                    format = Long::toString,
                    onClose = {},
                    onTransaction = { error("A selection tap must not open details") },
                    viewModel = viewModel,
                    onSelectionAction = onAction
                )
            }
        }
    }

    private fun entry(
        accountId: Long,
        date: LocalDate,
        title: String,
        amount: Long,
        category: String
    ): DashboardEntry {
        val id = repository.insertTransaction(accountId = accountId, amount = amount).id
        return DashboardEntry(date, amount, category, title, false, false, id, accountId)
    }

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
