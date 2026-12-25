package com.maxaseel.mybudgetpro.test.espresso

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.typeText
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withId
import java.time.LocalDateTime
import org.junit.After
import org.junit.Before
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.TestTags
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.testutils.BaseMyExpensesTest
import com.maxaseel.mybudgetpro.testutils.TestShard3
import com.maxaseel.mybudgetpro.testutils.cleanup

@TestShard3
class MyExpensesAmountSearchFilterTest : BaseMyExpensesTest() {

    lateinit var account: Account

    @Before
    fun fixture() {
        account = buildAccount("Test account 1")
        repository.insertTransaction(
            accountId = account.id,
            amount = AMOUNT1
        )
        repository.insertTransaction(
            accountId = account.id,
            amount = AMOUNT2,
            date = LocalDateTime.now().minusMinutes(1)
        )
        launch(account.id)
    }

    @After
    fun clearDb() {
        cleanup {
            repository.deleteAccount(account.id)
        }
    }

    @Test
    fun amountFilterShouldHideTransaction() {
        assertListSize(2)
        amountIsDisplayed(AMOUNT1, 0)
        amountIsDisplayed(AMOUNT2, 1)
        selectFilter(R.string.amount) {
            onView(withId(R.id.amount1)).inRoot(isDialog()).perform(typeText("12"))
            closeSoftKeyboard()
            onView(withId(android.R.id.button1)).perform(click())
        }
        assertListSize(1)
        amountIsDisplayed(AMOUNT1, 0)
        clearFilters()
        assertListSize(2)
        amountIsDisplayed(AMOUNT2, 1)
    }

    private fun amountIsDisplayed(amount: Long, position: Int) {
        composeTestRule.onNodeWithTag(TestTags.LIST)
            .onChildren()[position].assert(hasAmount(amount))
    }

    companion object {
        private const val AMOUNT1 = -1200L
        private const val AMOUNT2 = -3400L
    }
}
