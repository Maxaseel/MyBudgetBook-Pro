package com.maxaseel.mybudgetpro.test.espresso

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import java.util.Currency
import org.junit.After
import org.junit.Before
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.ExpenseEdit
import com.maxaseel.mybudgetpro.contract.TransactionsContract
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.entities.Template.Action
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.testutils.ACCOUNT_LABEL_1
import com.maxaseel.mybudgetpro.testutils.ACCOUNT_LABEL_2
import com.maxaseel.mybudgetpro.testutils.BaseExpenseEditTest
import com.maxaseel.mybudgetpro.testutils.TestShard2
import com.maxaseel.mybudgetpro.testutils.cleanup

@TestShard2
class ForeignTransferTemplateTest : BaseExpenseEditTest() {
    lateinit var account2: Account

    @Before
    fun fixture() {
        val currency1 = CurrencyUnit(Currency.getInstance("USD"))
        val currency2 = CurrencyUnit(Currency.getInstance("EUR"))
        account1 = buildAccount(
            ACCOUNT_LABEL_1,
            currency = currency1.code
        )
        account2 = buildAccount(
            ACCOUNT_LABEL_2,
            currency = currency2.code
        )
    }

    @After
    fun clearDb() {
        cleanup {
            repository.deleteAccount(account1.id)
            repository.deleteAccount(account2.id)
        }
    }

    private fun runTheTest(
        defaultAction: Action,
        amountField: Int? = R.id.Amount,
        templateAssertion: () -> Unit
    ) {
        launch(
            intent.apply {
                putExtra(
                    TransactionsContract.Transactions.OPERATION_TYPE,
                    TransactionsContract.Transactions.TYPE_TRANSFER
                )
                putExtra(ExpenseEdit.KEY_NEW_TEMPLATE, true)
            }
        ).use {
            setTitle()
            if (amountField != null) {
                setAmount(3000, amountField)
            }
            setDefaultAction(defaultAction)
            closeKeyboardAndSave()
            templateAssertion()
        }
    }

    @Test
    fun withAmountOnFirstAccountSave() {
        runTheTest(Action.SAVE) {
            assertTemplate(
                expectedAccount = account1,
                expectedAmount = -300000,
                expectedCategory = transferCategoryId
            )
        }
    }

    @Test
    fun withAmountOnFirstAccountEdit() {
        runTheTest(Action.EDIT) {
            assertTemplate(
                expectedAccount = account1,
                expectedAmount = -300000,
                expectedCategory = transferCategoryId
            )
        }
    }

    @Test
    fun withAmountOnSecondAccountSave() {
        runTheTest(Action.SAVE, R.id.TransferAmount) {
            assertTemplate(
                expectedAccount = account2,
                expectedAmount = 300000,
                expectedCategory = transferCategoryId
            )
        }
    }

    @Test
    fun withAmountOnSecondAccountEdit() {
        runTheTest(Action.EDIT, R.id.TransferAmount) {
            assertTemplate(
                expectedAccount = account2,
                expectedAmount = 300000,
                expectedCategory = transferCategoryId
            )
        }
    }

    @Test
    fun withoutAmountEdit() {
        runTheTest(Action.EDIT, null) {
            assertTemplate(
                expectedAccount = account1,
                expectedAmount = 0,
                expectedCategory = transferCategoryId
            )
        }
    }

    @Test
    fun withoutAmountSave() {
        runTheTest(Action.SAVE, null) {
            onView(withId(com.google.android.material.R.id.snackbar_text))
                .check(matches(withText(R.string.template_default_action_without_amount_hint)))
        }
    }
}
