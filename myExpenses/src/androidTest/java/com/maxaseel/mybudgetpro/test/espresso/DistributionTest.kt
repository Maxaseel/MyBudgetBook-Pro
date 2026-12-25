package com.maxaseel.mybudgetpro.test.espresso

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import com.google.common.truth.Truth.assertThat
import java.time.LocalDateTime
import org.hamcrest.CoreMatchers.allOf
import org.hamcrest.CoreMatchers.containsString
import org.junit.After
import org.junit.Rule
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.DistributionActivity
import com.maxaseel.mybudgetpro.activity.ProtectedFragmentActivity
import com.maxaseel.mybudgetpro.db2.FLAG_INCOME
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.deleteCategory
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_GROUPING
import com.maxaseel.mybudgetpro.testutils.BaseUiTest
import com.maxaseel.mybudgetpro.testutils.TestShard1
import com.maxaseel.mybudgetpro.testutils.cleanup
import com.maxaseel.mybudgetpro.viewmodel.DistributionViewModel

@TestShard1
class DistributionTest : BaseUiTest<DistributionActivity>() {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private lateinit var account: Account

    private var categoryExpenseId = 0L
    private var categoryExpenseId2 = 0L
    private var categoryIncomeId = 0L

    private fun baseFixture(
        showIncome: Boolean = false,
        showExpense: Boolean = true,
        grouping: Grouping = Grouping.NONE,
        additionalFixture: () -> Unit = {}
    ) {
        account = buildAccount("Test account 1")
        additionalFixture()
        testScenario =
            ActivityScenario.launch(
                Intent(targetContext, DistributionActivity::class.java).apply {
                    putExtra(KEY_ACCOUNTID, account.id)
                    putExtra(DistributionViewModel.SHOW_INCOME_KEY, showIncome)
                    putExtra(DistributionViewModel.SHOW_EXPENSE_KEY, showExpense)
                    putExtra(KEY_GROUPING, grouping)
                }
            )
    }

    private fun fixtureWithExpenseAndIncome(
        showIncome: Boolean = false,
        showExpense: Boolean = true
    ) {
        baseFixture(showIncome, showExpense) {
            categoryExpenseId = writeCategory("Expense")
            categoryIncomeId = writeCategory("Income", type = FLAG_INCOME)
            repository.insertTransaction(
                accountId = account.id,
                amount = -1200L,
                categoryId = categoryExpenseId
            )
            repository.insertTransaction(
                accountId = account.id,
                amount = 3400L,
                categoryId = categoryIncomeId
            )
        }
    }

    private fun fixtureWithMultipleMonths(
        showIncome: Boolean = false,
        showExpense: Boolean = true
    ) {
        baseFixture(showIncome, showExpense, Grouping.MONTH) {
            categoryExpenseId = writeCategory("Expense 1")
            categoryExpenseId2 = writeCategory("Expense 2")
            repository.insertTransaction(
                accountId = account.id,
                amount = -1200L,
                categoryId = categoryExpenseId
            )
            repository.insertTransaction(
                accountId = account.id,
                amount = -3400L,
                categoryId = categoryExpenseId2
            )
            val date = LocalDateTime.now().minusMonths(1)
            repository.insertTransaction(
                accountId = account.id,
                amount = -3400L,
                categoryId = categoryExpenseId,
                date = date
            )
            repository.insertTransaction(
                accountId = account.id,
                amount = -1200L,
                categoryId = categoryExpenseId2,
                date = date
            )
        }
    }

    @After
    fun clearDb() {
        cleanup {
            repository.deleteAccount(account.id)
            if (categoryExpenseId != 0L) {
                repository.deleteCategory(categoryExpenseId)
            }
            if (categoryIncomeId != 0L) {
                repository.deleteCategory(categoryIncomeId)
            }
        }
    }

    private fun assertIncome() {
        onView(allOf(withText(containsString("Income")), withText(containsString("34"))))
            .inRoot(isDialog())
            .check(matches(isDisplayed()))
    }

    private fun assertExpense() {
        onView(allOf(withText(containsString("Expense")), withText(containsString("12"))))
            .inRoot(isDialog())
            .check(matches(isDisplayed()))
    }

    @Test
    fun testSelectCommandExpense() {
        launchWithContextCommand(
            R.string.menu_show_transactions,
            assertIncome = null,
            assertExpense = ::assertExpense
        )
    }

    @Test
    fun testSelectCommandIncome() {
        launchWithContextCommand(
            R.string.menu_show_transactions,
            assertIncome = ::assertIncome,
            assertExpense = null
        )
    }

    @Test
    fun testSelectBoth() {
        launchWithContextCommand(
            R.string.menu_show_transactions,
            assertIncome = ::assertIncome,
            assertExpense = ::assertExpense
        )
    }

    @Test
    fun testColorCommand() {
        launchWithContextCommand(R.string.color, null) {
            testScenario.onActivity {
                assertThat(
                    it.supportFragmentManager.findFragmentByTag(
                        ProtectedFragmentActivity.EDIT_COLOR_DIALOG
                    )
                ).isNotNull()
            }
        }
    }

    @Test
    fun shouldKeepSelectedCategory() {
        fixtureWithMultipleMonths()
        composeTestRule.onNodeWithText("Expense 2").assertIsSelected()
        clickMenuItem(R.id.BACK_COMMAND)
        composeTestRule.onNodeWithText("Expense 2").assertIsSelected()
        doWithRotation {
            composeTestRule.onNodeWithText("Expense 2").assertIsSelected()
        }
    }

    private fun launchWithContextCommand(
        @StringRes menuLabel: Int,
        assertIncome: (() -> Unit)?,
        assertExpense: (() -> Unit)?
    ) {
        fixtureWithExpenseAndIncome(assertIncome != null, assertExpense != null)
        if (assertIncome != null) {
            composeTestRule
                .onNodeWithText("Income").performTouchInput {
                    longClick()
                }
            onContextMenu(menuLabel)
            assertIncome()
            pressBack()
        }
        if (assertExpense != null) {
            composeTestRule
                .onNodeWithText("Expense").performTouchInput {
                    longClick()
                }
            onContextMenu(menuLabel)
            assertExpense()
        }
    }

    private fun onContextMenu(@StringRes menuItemId: Int) =
        composeTestRule.onNodeWithText(getString(menuItemId)).performClick()
}
