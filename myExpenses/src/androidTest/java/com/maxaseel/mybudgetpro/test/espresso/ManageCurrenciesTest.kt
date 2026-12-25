package com.maxaseel.mybudgetpro.test.espresso

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.ManageCurrencies
import com.maxaseel.mybudgetpro.compose.TestTags
import com.maxaseel.mybudgetpro.db2.createAccount
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.db2.getTransactionSum
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.db2.storeCustomFractionDigits
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_CASH
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.testutils.BaseComposeTest
import com.maxaseel.mybudgetpro.testutils.TestShard3
import com.maxaseel.mybudgetpro.testutils.cleanup

@TestShard3
class ManageCurrenciesTest : BaseComposeTest<ManageCurrencies>() {

    @get:Rule
    var scenarioRule = ActivityScenarioRule(ManageCurrencies::class.java)

    lateinit var account: Account

    @Before
    fun setup() {
        testScenario = scenarioRule.scenario
    }

    @After
    fun clearDb() {
        cleanup {
            if (::account.isInitialized) {
                repository.deleteAccount(account.id)
            }
            runBlocking {
                repository.storeCustomFractionDigits(CURRENCY_CODE, null)
            }
        }
    }

    @Test
    fun changeOfFractionDigitsWithUpdateShouldKeepTransactionSum() {
        testHelper(true)
    }

    @Test
    fun changeOfFractionDigitsWithoutUpdateShouldChangeTransactionSum() {
        testHelper(false)
    }

    private fun getTotalAccountBalance(account: Account) =
        repository.loadAccount(account.id)!!.openingBalance + repository.getTransactionSum(account)

    private fun testHelper(withUpdate: Boolean) {
        account = repository.createAccount(
            Account(
                label = "TEST ACCOUNT",
                openingBalance = 5000L,
                currency = CURRENCY_CODE,
                type = repository.findAccountType(PREDEFINED_NAME_CASH)!!
            )
        )
        repository.insertTransaction(
            accountId = account.id,
            amount = -1200L
        )
        val before = getTotalAccountBalance(account)
        assertThat(before).isEqualTo(3800)

        val expectedBefore = "${getString(R.string.number_of_fraction_digits)}: 2"
        val expectedAfter = "${getString(R.string.number_of_fraction_digits)}: 3"

        composeTestRule.waitUntilAtLeastOneExists(
            hasTestTag(TestTags.LIST),
            timeoutMillis = 5_000
        )
        listNode.performScrollToNode(
            hasText(CURRENCY_CODE) and hasText(expectedBefore)
        )
        composeTestRule.onNode(hasText(CURRENCY_CODE) and hasText(expectedBefore))
            .performClick()

        composeTestRule.onNodeWithText(getString(R.string.menu_edit)).performClick()

        composeTestRule.onNodeWithText("2").performTextReplacement("3")

        if (withUpdate) {
            composeTestRule.onNodeWithText(
                getString(R.string.warning_change_fraction_digits_checkbox_label)
            )
                .performClick()
        }

        composeTestRule.onNodeWithText(getString(android.R.string.ok)).performClick()

        composeTestRule.waitUntilAtLeastOneExists(
            hasText(CURRENCY_CODE) and hasText(expectedAfter),
            timeoutMillis = 5_000
        )
        listNode.performScrollToNode(
            hasText(CURRENCY_CODE) and hasText(expectedAfter)
        )

        composeTestRule.onNode(hasText(CURRENCY_CODE) and hasText(expectedAfter))
            .assertIsDisplayed()

        val after = getTotalAccountBalance(account)
        if (withUpdate) {
            assertThat(after).isEqualTo(before * 10)
        } else {
            assertThat(after).isEqualTo(before)
        }
    }

    companion object {
        private const val CURRENCY_CODE = "EUR"
    }
}
