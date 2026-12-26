package com.maxaseel.mybudgetpro.test.espresso

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isChecked
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.Before
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.ExpenseEdit
import com.maxaseel.mybudgetpro.compose.TestTags
import com.maxaseel.mybudgetpro.compose.transactions.Action.Income
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.preference.EnumPreferenceAccessor
import com.maxaseel.mybudgetpro.testutils.BaseMyExpensesTest
import com.maxaseel.mybudgetpro.testutils.TestShard4
import com.maxaseel.mybudgetpro.testutils.cleanup

@TestShard4
class FloatingActionButtonTest : BaseMyExpensesTest() {
    private lateinit var account1: Account
    private lateinit var account2: Account

    @Before
    fun fixture() {
        account1 = buildAccount("Test account 1")
        account2 = buildAccount("Test account 2")
        kotlinx.coroutines.runBlocking {
            EnumPreferenceAccessor(
                dataStore,
                stringPreferencesKey("lastAction"),
                Income
            ).set(Income)
        }
        launch(account2.id)
        composeTestRule.waitUntilAtLeastOneExists(
            hasTestTag(TestTags.Transactions.FAB),
            timeoutMillis = 5_000
        )
        Intents.init()
    }

    @After
    fun clearDb() {
        Intents.release()
        cleanup {
            repository.deleteAccount(account1.id)
            repository.deleteAccount(account2.id)
        }
    }

    @Test
    fun floatingActionButtonOpensForm() {
        composeTestRule.onNodeWithTag(TestTags.Transactions.FAB).performClick()
        intended(
            allOf(
                hasComponent(ExpenseEdit::class.java.name),
                hasExtra(Transactions.OPERATION_TYPE, Transactions.TYPE_TRANSACTION),
                hasExtra(ExpenseEdit.KEY_INCOME, false)
            )
        )
    }

    @Test
    fun expenseIsInitiallySelectedAndIncomeCanBeSelected() {
        composeTestRule.onNodeWithTag(TestTags.Transactions.FAB).performClick()
        onView(withId(R.id.typeExpense)).check(matches(isChecked()))
        onView(withId(R.id.typeIncome)).perform(click()).check(matches(isChecked()))
    }

    @Test
    fun transferCanBeSelectedInTheTransactionForm() {
        composeTestRule.onNodeWithTag(TestTags.Transactions.FAB).performClick()
        onView(withId(R.id.typeTransfer)).perform(click())
        intended(
            allOf(
                hasComponent(ExpenseEdit::class.java.name),
                hasExtra(Transactions.OPERATION_TYPE, Transactions.TYPE_TRANSFER)
            )
        )
    }

    @Test
    fun splitCanBeStartedFromTheCategorySelector() {
        composeTestRule.onNodeWithTag(TestTags.Transactions.FAB).performClick()
        onView(withId(R.id.Category)).perform(click())
        composeTestRule.onNodeWithText(getString(R.string.category_add_split)).performClick()
        intended(
            allOf(
                hasComponent(ExpenseEdit::class.java.name),
                hasExtra(Transactions.OPERATION_TYPE, Transactions.TYPE_SPLIT)
            )
        )
    }
}
