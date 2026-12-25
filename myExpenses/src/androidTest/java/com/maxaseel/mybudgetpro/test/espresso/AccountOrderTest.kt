package com.maxaseel.mybudgetpro.test.espresso

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import kotlin.test.Test
import org.junit.After
import org.junit.Before
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.TestTags
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.findAccountFlag
import com.maxaseel.mybudgetpro.db2.updateAccount
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_INACTIVE
import com.maxaseel.mybudgetpro.model.sort.Sort
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.provider.KEY_FLAG
import com.maxaseel.mybudgetpro.provider.KEY_LAST_USED
import com.maxaseel.mybudgetpro.provider.KEY_SORT_KEY
import com.maxaseel.mybudgetpro.provider.KEY_USAGES
import com.maxaseel.mybudgetpro.testutils.BaseMyExpensesTest
import com.maxaseel.mybudgetpro.testutils.TestShard1
import com.maxaseel.mybudgetpro.testutils.cleanup

@TestShard1
class AccountOrderTest : BaseMyExpensesTest() {
    private lateinit var accounts: List<TestAccount>
    private lateinit var hiddenAccount: TestAccount

    data class TestAccount(
        val label: String,
        val lastUsed: Long,
        val usages: Int,
        val customSort: Int,
        val id: Long = 0,
        val visible: Boolean = true
    )

    @Before
    fun fixture() {
        accounts = listOf(
            TestAccount("Test account 1", 1L, 2, 3).buildAccount(),
            TestAccount("Test account 5", 3L, 1, 1).buildAccount(),
            TestAccount("Test account 10", 2L, 3, 2).buildAccount()
        )
        hiddenAccount = TestAccount("Test account 4", 0L, 0, 0, visible = false).buildAccount()
    }

    private fun TestAccount.buildAccount(): TestAccount {
        val dbAccount = buildAccount(label).also {
            repository.updateAccount(it.id) {
                put(KEY_LAST_USED, lastUsed)
                put(KEY_USAGES, usages)
                put(KEY_SORT_KEY, customSort)
                if (!visible) {
                    put(KEY_FLAG, repository.findAccountFlag(PREDEFINED_NAME_INACTIVE)!!.id)
                }
            }
        }
        return copy(id = dbAccount.id)
    }

    @After
    fun clearDb() {
        cleanup {
            accounts.forEach { repository.deleteAccount(it.id) }
            repository.deleteAccount(hiddenAccount.id)
            prefHandler.remove(PrefKey.SORT_ORDER_ACCOUNTS)
        }
    }

    @Test
    fun sortByLabel() {
        doTheTest(Sort.LABEL, accounts)
    }

    @Test
    fun sortByUsages() {
        doTheTest(Sort.USAGES, accounts.sortedByDescending { it.usages })
    }

    @Test
    fun sortByLastUsed() {
        doTheTest(Sort.LAST_USED, accounts.sortedByDescending { it.lastUsed })
    }

    @Test
    fun sortByCustom() {
        doTheTest(Sort.CUSTOM, accounts.sortedBy { it.customSort })
    }

    private fun doTheTest(sort: Sort, expectedOrder: List<TestAccount>) {
        prefHandler.putString(PrefKey.SORT_ORDER_ACCOUNTS, sort.name)
        launch()
        composeTestRule.waitUntilNodeCount(
            hasTestTag(TestTags.PAGER) and hasColumnCount(accounts.size + 1),
            count = 1,
            timeoutMillis = 5_000
        )
        expectedOrder.forEachIndexed { index, account ->
            composeTestRule.onNodeWithTag(TestTags.PAGER)
                .performScrollToIndex(index)
            composeTestRule.onNodeWithTag(TestTags.Accounts.LABEL, true)
                .assertTextEquals(account.label)
        }
        composeTestRule.onNodeWithTag(TestTags.PAGER)
            .performScrollToIndex(accounts.size)
        composeTestRule.onNodeWithTag(TestTags.Accounts.LABEL, true)
            .assertTextEquals(getString(R.string.grand_total))
    }
}
