package com.maxaseel.mybudgetpro.test.espresso

import androidx.compose.ui.test.hasText
import org.junit.After
import org.junit.Before
import org.junit.Test
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.deleteAllTags
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.saveTagsForTransaction
import com.maxaseel.mybudgetpro.db2.writeTag
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.testutils.BaseMyExpensesTest
import com.maxaseel.mybudgetpro.testutils.TestShard4
import com.maxaseel.mybudgetpro.testutils.cleanup

@TestShard4
class MyExpensesTagsTest : BaseMyExpensesTest() {

    private lateinit var account: Account

    @Before
    fun fixture() {
        account = buildAccount("Test account 1")
        val id = repository.insertTransaction(
            accountId = account.id,
            amount = -1200L
        ).id
        val tagId = repository.writeTag("Good Tag")
        repository.saveTagsForTransaction(
            longArrayOf(tagId),
            id
        )
        launch(account.id)
    }

    @After
    fun clearDb() {
        cleanup {
            repository.deleteAccount(account.id)
            repository.deleteAllTags()
        }
    }

    @Test
    fun tagIsDisplayed() {
        assertListSize(1)
        composeTestRule.waitUntilAtLeastOneExists(
            hasText("Good Tag", substring = true),
            timeoutMillis = 1_500
        )
        assertTextAtPosition("Good Tag", 0)
    }
}
