package com.maxaseel.mybudgetpro.test.espresso

import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import kotlinx.coroutines.test.runTest
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.Before
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.ExpenseEdit
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.deleteAllTags
import com.maxaseel.mybudgetpro.db2.insertTemplate
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.loadTransactions
import com.maxaseel.mybudgetpro.db2.saveTagsForTemplate
import com.maxaseel.mybudgetpro.db2.saveTagsForTransaction
import com.maxaseel.mybudgetpro.db2.writeTag
import com.maxaseel.mybudgetpro.provider.KEY_TEMPLATEID
import com.maxaseel.mybudgetpro.testutils.ACCOUNT_LABEL_1
import com.maxaseel.mybudgetpro.testutils.ACCOUNT_LABEL_2
import com.maxaseel.mybudgetpro.testutils.BaseExpenseEditTest
import com.maxaseel.mybudgetpro.testutils.TAG_LABEL
import com.maxaseel.mybudgetpro.testutils.TEMPLATE_TITLE
import com.maxaseel.mybudgetpro.testutils.TestShard2
import com.maxaseel.mybudgetpro.testutils.cleanup
import org.totschnig.shared_test.TransactionData

private const val TAG_LABEL_2 = "Unwichtig"

@TestShard2
class ExpenseEditTagsTest : BaseExpenseEditTest() {

    var tagId1: Long = 0
    var tagId2: Long = 0

    @Before
    fun baseFixture() {
        account1 = buildAccount(ACCOUNT_LABEL_1)
        tagId1 = repository.writeTag(TAG_LABEL)
        tagId2 = repository.writeTag(TAG_LABEL_2)
    }

    @After
    fun clearDb() {
        cleanup {
            repository.deleteAccount(account1.id)
            repository.deleteAllTags()
        }
    }

    @Test
    fun shouldSaveTags() = runTest {
        launch()
        setAmount(101)
        onView(withId(R.id.TagSelection)).perform(click())
        onView(withText(TAG_LABEL)).perform(click())
        clickFab() // confirm tag selection
        clickFab() // save transaction
        assertTransaction(
            id = repository.loadTransactions(account1.id).first().id,
            TransactionData(
                accountId = account1.id,
                amount = -10100,
                tags = listOf(tagId1)
            )
        )
    }

    @Test
    fun shouldSaveTagsForBothSidesOfTransfer() = runTest {
        val account2 = buildAccount(
            ACCOUNT_LABEL_2
        )
        launch()
        setOperationType(Transactions.TYPE_TRANSFER)
        setAmount(101)
        onView(withId(R.id.TagSelection)).perform(click())
        onView(withText(TAG_LABEL)).perform(click())
        clickFab() // confirm tag selection
        clickFab() // save transaction
        val transfer = repository.loadTransactions(account1.id).first().id
        val peer = repository.loadTransactions(account2.id).first().id
        assertTransaction(
            id = transfer,
            TransactionData(
                accountId = account1.id,
                amount = -10100,
                tags = listOf(tagId1),
                category = transferCategoryId,
                transferAccount = account2.id,
                transferPeer = peer
            )
        )
        assertTransaction(
            id = peer,
            TransactionData(
                accountId = account2.id,
                amount = 10100,
                tags = listOf(tagId1),
                category = transferCategoryId,
                transferAccount = account1.id,
                transferPeer = transfer
            )
        )
        cleanup {
            repository.deleteAccount(account2.id)
        }
    }

    @Test
    fun shouldSaveTagsForTemplate() = runTest {
        launchNewTemplate()
        setAmount(101)
        setTitle()
        onView(withId(R.id.TagSelection)).perform(click())
        onView(withText(TAG_LABEL)).perform(click())
        clickFab() // confirm tag selection
        clickFab() // save transaction
        assertTemplate(
            expectedAccount = account1,
            expectedAmount = -10100,
            expectedTags = listOf(TAG_LABEL)
        )
    }

    @Test
    fun shouldLoadAndUpdateTags() = runTest {
        val transaction = repository.insertTransaction(
            accountId = account1.id,
            amount = 100
        )
        repository.saveTagsForTransaction(longArrayOf(tagId1), transaction.id)
        launch(getIntentForEditTransaction(transaction.id))
        onView(
            allOf(
                isDescendantOfA(withId(R.id.TagGroup)),
                withText(TAG_LABEL)
            )
        ).check(matches(isDisplayed()))
        closeSoftKeyboard()
        onView(withId(R.id.TagSelection)).perform(click())
        onView(withText(TAG_LABEL)).perform(click()) // unselect
        onView(withText(TAG_LABEL_2)).perform(click()) // select
        clickFab() // confirm tag selection
        clickFab() // save transaction
        assertTransaction(
            id = repository.loadTransactions(account1.id).first().id,
            TransactionData(
                accountId = account1.id,
                amount = 100,
                tags = listOf(tagId2)
            )
        )
    }

    @Test
    fun shouldLoadAndUpdateTagsForTemplate() = runTest {
        val template = repository.insertTemplate(
            title = TEMPLATE_TITLE,
            accountId = account1.id,
            amount = 100
        )
        repository.saveTagsForTemplate(listOf(tagId1), template.id)
        launch(getIntentForEditTemplate(template.id))
        onView(
            allOf(
                isDescendantOfA(withId(R.id.TagGroup)),
                withText(TAG_LABEL)
            )
        ).check(matches(isDisplayed()))
        closeSoftKeyboard()
        onView(withId(R.id.TagSelection)).perform(click())
        onView(withText(TAG_LABEL)).perform(click()) // unselect
        onView(withText(TAG_LABEL_2)).perform(click()) // select
        clickFab() // confirm tag selection
        clickFab() // save transaction
        assertTemplate(
            expectedAccount = account1,
            expectedAmount = 100,
            expectedTags = listOf(TAG_LABEL_2)
        )
    }

    @Test
    fun shouldLoadAndUpdateTagsForTransactionFromTemplate() = runTest {
        val template = repository.insertTemplate(
            title = TEMPLATE_TITLE,
            accountId = account1.id,
            amount = 100
        )
        repository.saveTagsForTemplate(listOf(tagId1), template.id)
        launch(
            intent.apply {
                action = ExpenseEdit.ACTION_CREATE_FROM_TEMPLATE
                putExtra(KEY_TEMPLATEID, template.id)
            }
        )
        onView(
            allOf(
                isDescendantOfA(withId(R.id.TagGroup)),
                withText(TAG_LABEL)
            )
        ).check(matches(isDisplayed()))
        closeSoftKeyboard()
        onView(withId(R.id.TagSelection)).perform(click())
        onView(withText(TAG_LABEL)).perform(click()) // unselect
        onView(withText(TAG_LABEL_2)).perform(click()) // select
        clickFab() // confirm tag selection
        clickFab() // save transaction
        assertTransaction(
            id = repository.loadTransactions(account1.id).first().id,
            TransactionData(
                accountId = account1.id,
                amount = 100,
                tags = listOf(tagId2)
            )
        )
    }
}
