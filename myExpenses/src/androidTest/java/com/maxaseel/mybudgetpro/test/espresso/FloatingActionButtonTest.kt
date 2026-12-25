package com.maxaseel.mybudgetpro.test.espresso

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.stringPreferencesKey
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
import com.maxaseel.mybudgetpro.compose.transactions.Action.Expense
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.model.ContribFeature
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
                Expense
            ).set(Expense)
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
    fun extendedMenuExpenseActionOpensForm() {
        expandMenu()
        composeTestRule.onNodeWithText(getString(R.string.expense)).performClick()
        intended(
            allOf(
                hasComponent(ExpenseEdit::class.java.name),
                hasExtra(Transactions.OPERATION_TYPE, Transactions.TYPE_TRANSACTION),
                hasExtra(ExpenseEdit.KEY_INCOME, false)
            )
        )
    }

    @Test
    fun extendedMenuIncomeActionOpensForm() {
        expandMenu()
        composeTestRule.onNodeWithText(getString(R.string.income)).performClick()
        intended(
            allOf(
                hasComponent(ExpenseEdit::class.java.name),
                hasExtra(Transactions.OPERATION_TYPE, Transactions.TYPE_TRANSACTION),
                hasExtra(ExpenseEdit.KEY_INCOME, true)
            )
        )
    }

    @Test
    fun extendedMenuTransferActionOpensForm() {
        expandMenu()
        composeTestRule.onNodeWithText(getString(R.string.transfer)).performClick()
        intended(
            allOf(
                hasComponent(ExpenseEdit::class.java.name),
                hasExtra(Transactions.OPERATION_TYPE, Transactions.TYPE_TRANSFER),
                hasExtra(ExpenseEdit.KEY_INCOME, false)
            )
        )
    }

    @Test
    fun extendedMenuSplitActionOpensForm() {
        expandMenu()
        composeTestRule.onNodeWithText(getString(R.string.split_transaction)).performClick()
        handleContribDialog(ContribFeature.SPLIT_TRANSACTION)
        intended(
            allOf(
                hasComponent(ExpenseEdit::class.java.name),
                hasExtra(Transactions.OPERATION_TYPE, Transactions.TYPE_SPLIT),
                hasExtra(ExpenseEdit.KEY_INCOME, false)
            )
        )
    }

    private fun expandMenu() {
        composeTestRule.onNode(
            hasContentDescription(
                getString(androidx.appcompat.R.string.abc_action_menu_overflow_description)
            ) and hasAnyAncestor(
                hasTestTag(TestTags.Transactions.FAB)
            )
        ).performClick()
    }
}
