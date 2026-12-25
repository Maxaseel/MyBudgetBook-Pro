package com.maxaseel.mybudgetpro.test.espresso

import android.content.Intent
import android.provider.CalendarContract
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.pressImeActionButton
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasData
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.rule.GrantPermissionRule
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.hamcrest.CoreMatchers.allOf
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.ExpenseEdit.Companion.ACTION_CREATE_FROM_TEMPLATE
import com.maxaseel.mybudgetpro.db2.createPaymentMethod
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.deleteAllTags
import com.maxaseel.mybudgetpro.db2.deleteMethod
import com.maxaseel.mybudgetpro.db2.deletePlan
import com.maxaseel.mybudgetpro.db2.deleteTemplate
import com.maxaseel.mybudgetpro.db2.entities.Recurrence
import com.maxaseel.mybudgetpro.db2.entities.Template
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.db2.insertTemplate
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.loadPrice
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_CASH
import com.maxaseel.mybudgetpro.model2.PAYMENT_METHOD_EXPENSE
import com.maxaseel.mybudgetpro.model2.PaymentMethod
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_TEMPLATEID
import com.maxaseel.mybudgetpro.retrofit.ExchangeRateSource
import com.maxaseel.mybudgetpro.testutils.ACCOUNT_LABEL_1
import com.maxaseel.mybudgetpro.testutils.ACCOUNT_LABEL_2
import com.maxaseel.mybudgetpro.testutils.BaseExpenseEditTest
import com.maxaseel.mybudgetpro.testutils.TestShard2
import com.maxaseel.mybudgetpro.testutils.cleanup
import com.maxaseel.mybudgetpro.testutils.uriStartsWith
import com.maxaseel.mybudgetpro.testutils.withIdAndParent

@TestShard2
class ExpenseEditFlowTest : BaseExpenseEditTest() {
    var templateId: Long = 0
    var methodId: Long = 0

    @get:Rule
    var grantPermissionRule: GrantPermissionRule = buildGrantPermissionRule()

    @Before
    fun fixture() {
        account1 = buildAccount(ACCOUNT_LABEL_1)

        val accountType = repository.findAccountType(PREDEFINED_NAME_CASH)!!
        methodId = repository.createPaymentMethod(
            targetContext,
            PaymentMethod(
                0,
                "TEST",
                null,
                PAYMENT_METHOD_EXPENSE,
                true,
                null,
                listOf(accountType.id)
            )
        ).id

        templateId = repository.insertTemplate(
            accountId = account1.id,
            title = "Template",
            amount = 500L,
            defaultAction = Template.Action.EDIT
        ).id
    }

    @After
    fun clearDb() {
        cleanup {
            repository.deleteAccount(account1.id)
            repository.deleteMethod(methodId)
        }
    }

    /**
     * If user toggles from expense (where we have at least one payment method) to income (where there is none)
     * and then selects category, or opens calculator, and comes back, saving failed. We test here
     * the fix for this bug.
     */
    @Test
    fun testScenarioForBug5b11072e6007d59fcd92c40b() {
        launchForResult()
        setAmount(10)
        toggleType()
        closeSoftKeyboard()
        onView(withId(R.id.Category)).perform(click())
        pressBack()
        clickFab()
        assertFinishing()
    }

    @Test
    fun calculatorMaintainsType() {
        launchForResult()
        setAmount(123)
        closeSoftKeyboard()
        onView(
            withIdAndParent(
                R.id.Calculator,
                R.id.Amount
            )
        ).perform(click())
        onView(withId(R.id.bOK))
            .perform(click())
        checkType(false)
    }

    @Test
    fun categorySelectionMaintainsAccount() {
        val account2 = buildAccount(ACCOUNT_LABEL_2)
        launchForResult(
            intent.apply {
                putExtra(KEY_ACCOUNTID, account2.id)
            }
        )
        checkAccount(ACCOUNT_LABEL_2)
        closeSoftKeyboard()
        onView(withId(R.id.Category)).perform(click())
        pressBack()
        checkAccount(ACCOUNT_LABEL_2)
        cleanup {
            repository.deleteAccount(account2.id)
        }
    }

    @Test
    fun templateMenuShouldLoadTemplateForNewTransaction() {
        launchForResult()
        clickMenuItem(R.id.MANAGE_TEMPLATES_COMMAND)
        onView(withText("Template")).perform(click())
        checkToolbarTitle(R.string.menu_create_transaction)
        checkAmount(5)
    }

    // Bug https://github.com/mtotschnig/MyExpenses/issues/1408
    @Test
    fun saveAsTemplateCreatesTemplateWithTags() {
        launchForResult()
        clickMenuItem(R.id.CREATE_TEMPLATE_COMMAND)
        setTitle()
        linkWithTag()
        setAmount(5)
        clickFab()
        val template = assertTemplate(account1, -500, expectedTags = listOf("Tag"))
        cleanup {
            repository.deleteAllTags()
            repository.deleteTemplate(template.id)
        }
    }

    @Test
    fun saveAsPlanCreatesPlanInstanceLink() {
        launchForResult()
        clickMenuItem(R.id.CREATE_TEMPLATE_COMMAND)
        setTitle()
        selectRecurrenceFromSpinner(Recurrence.DAILY)
        setAmount(5)
        clickFab()
        val template = assertTemplate(
            expectedAccount = account1,
            expectedAmount = -500,
            expectedPlanRecurrence = Recurrence.DAILY,
            checkPlanInstance = true
        )
        repository.deletePlan(template.data.planId!!)
        cleanup {
            repository.deleteTemplate(template.id)
        }
    }

    @Test
    fun saveAsPlanCustomRecurrenceOpensCalendar() {
        Intents.init()
        launchForResult()
        clickMenuItem(R.id.CREATE_TEMPLATE_COMMAND)
        setTitle()
        selectRecurrenceFromSpinner(Recurrence.CUSTOM)
        setAmount(5)
        clickFab()
        val template = assertTemplate(
            expectedAccount = account1,
            expectedAmount = -500,
            expectedPlanRecurrence = Recurrence.CUSTOM,
            checkPlanInstance = true
        )
        intended(
            allOf(
                hasAction(Intent.ACTION_VIEW),
                hasData(uriStartsWith(CalendarContract.Events.CONTENT_URI.toString()))
            )
        )
        repository.deletePlan(template.data.planId!!)
        Intents.release()
        cleanup {
            repository.deleteTemplate(template.id)
        }
    }

    @Test
    fun templateWithCustomRecurrenceOpensCalendar() {
        Intents.init()
        launchNewTemplate()
        setTitle()
        selectRecurrenceFromSpinner(Recurrence.CUSTOM)
        setAmount(5)
        clickFab()
        val template = assertTemplate(
            expectedAccount = account1,
            expectedAmount = -500,
            expectedPlanRecurrence = Recurrence.CUSTOM
        )
        intended(
            allOf(
                hasAction(Intent.ACTION_VIEW),
                hasData(uriStartsWith(CalendarContract.Events.CONTENT_URI.toString()))
            )
        )
        repository.deletePlan(template.data.planId!!)
        Intents.release()
        cleanup {
            repository.deleteTemplate(template.id)
        }
    }

    private fun linkWithTag() {
        onView(withId(R.id.TagSelection)).perform(click())
        onView(withId(R.id.tag_edit)).perform(replaceText("Tag"), pressImeActionButton())
        clickFab()
    }

    // Bug https://github.com/mtotschnig/MyExpenses/issues/1426
    @Test
    fun instantiateTemplateForEditDoesNotAffectTemplate() {
        launchForResult(
            getIntentForNewTransaction().apply {
                action = ACTION_CREATE_FROM_TEMPLATE
                putExtra(KEY_TEMPLATEID, templateId)
            }
        )
        setAmount(5)
        linkWithTag()
        clickFab()
        // asserts that template is still without tags
        val template = assertTemplate(account1, 500, templateTitle = "Template")
        cleanup {
            repository.deleteAllTags()
            repository.deleteTemplate(template.id)
        }
    }

    // https://github.com/mtotschnig/MyExpenses/issues/1793
    @Test
    fun calculatePriceCorrectlyWhenFractionDigitsAreDifferent() {
        val account2 = buildAccount(
            ACCOUNT_LABEL_2,
            currency = "PYG",
            dynamicExchangeRates = true
        )
        launchForResult(getIntentForNewTransaction(account2.id))
        setAmount(10000)
        setAmount(1, R.id.EquivalentAmount)
        clickFab()
        val price = repository.loadPrice(
            homeCurrency,
            currencyContext["PYG"],
            LocalDate.now(),
            ExchangeRateSource.User
        )
        assertThat(price).isEqualToIgnoringScale("0.0001")
        cleanup {
            repository.deleteAccount(account2.id)
        }
    }

    // https://github.com/mtotschnig/MyExpenses/issues/1793
    @Test
    fun doNotStorePriceWhenTransactionIsEditedButAmountIsUntouched() {
        val foreignCurrency = if (homeCurrency.code == "DKK") "GBP" else "DKK"
        val account2 = buildAccount(
            ACCOUNT_LABEL_2,
            currency = foreignCurrency,
            dynamicExchangeRates = true
        )
        val transaction = repository.insertTransaction(
            accountId = account2.id,
            amount = 100,
            equivalentAmount = 13
        )
        launch(getIntentForEditTransaction(transaction.id))
        onView(withId(R.id.Comment))
            .perform(
                scrollTo(),
                replaceText("New comment")
            )
        closeSoftKeyboard()
        clickFab()
        val price = repository.loadPrice(
            homeCurrency,
            currencyContext[foreignCurrency],
            LocalDate.now(),
            ExchangeRateSource.User
        )
        assertThat(price).isNull()
        cleanup {
            repository.deleteAccount(account2.id)
        }
    }
}
