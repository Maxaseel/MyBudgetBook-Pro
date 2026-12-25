package com.maxaseel.mybudgetpro.test.espresso

import android.content.Intent
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onData
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBackUnconditionally
import androidx.test.espresso.action.ViewActions
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withSpinnerText
import com.adevinta.android.barista.interaction.BaristaClickInteractions
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.hamcrest.CoreMatchers.allOf
import org.hamcrest.CoreMatchers.instanceOf
import org.hamcrest.Matchers.greaterThan
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.AccountEdit
import com.maxaseel.mybudgetpro.db2.findAnyOpenByLabel
import com.maxaseel.mybudgetpro.db2.getUuidForAccount
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.preference.dynamicExchangeRatesDefaultKey
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.testutils.BaseUiTest
import com.maxaseel.mybudgetpro.testutils.Espresso.wait
import com.maxaseel.mybudgetpro.testutils.TestShard1
import com.maxaseel.mybudgetpro.testutils.cleanup
import com.maxaseel.mybudgetpro.testutils.withAccountType
import com.maxaseel.mybudgetpro.testutils.withCurrency
import com.maxaseel.mybudgetpro.testutils.withListSize
import com.maxaseel.mybudgetpro.viewmodel.data.Currency

@TestShard1
class AccountEditTest : BaseUiTest<AccountEdit>() {

    private fun launch(id: Long? = null) {
        val i = Intent(targetContext, AccountEdit::class.java).apply {
            if (id != null) {
                putExtra(KEY_ROWID, id)
            }
        }
        testScenario = ActivityScenario.launchActivityForResult(i)
    }

    @Test
    fun saveAccount() {
        launch()
        onView(withId(R.id.Currency)).check(matches(isDisplayed()))
        onView(withId(R.id.Currency)).perform(wait(withListSize(greaterThan(0)), 1000))
        onView(withId(R.id.Label)).perform(ViewActions.typeText(LABEL), closeSoftKeyboard())
        clickFab()
        assertFinishing()
        assertThat(repository.findAnyOpenByLabel(LABEL)).isNotNull()
        cleanup {
            deleteAccount(LABEL)
        }
    }

    @Test
    fun shouldSetExcludeFromTotals() {
        launch()
        assertOverflowItemChecked(R.id.EXCLUDE_FROM_TOTALS_COMMAND, false)
        clickMenuItem(R.id.EXCLUDE_FROM_TOTALS_COMMAND)
        assertOverflowItemChecked(R.id.EXCLUDE_FROM_TOTALS_COMMAND, true)
    }

    @Test
    fun shouldSetDynamicExchangeRate() {
        launch()
        setCurrency("VND")
        assertOverflowItemChecked(R.id.DYNAMIC_EXCHANGE_RATE_COMMAND, false)
        clickMenuItem(R.id.DYNAMIC_EXCHANGE_RATE_COMMAND)
        assertOverflowItemChecked(R.id.DYNAMIC_EXCHANGE_RATE_COMMAND, true)
    }

    @Test
    fun shouldNotHaveDynamicExchangeRateMenuItemIfGloballySet() {
        runBlocking {
            dataStore.edit {
                it[dynamicExchangeRatesDefaultKey] = "DYNAMIC"
            }
        }
        launch()
        setCurrency("VND")
        assertMenuItemHidden(R.id.DYNAMIC_EXCHANGE_RATE_COMMAND)
    }

    @Test
    fun shouldKeepUuidAfterSave() {
        val (id, uuid) = with(buildAccount(LABEL)) {
            id to uuid
        }
        launch(id)
        clickFab()
        assertThat(repository.getUuidForAccount(id)).isEqualTo(uuid)
        cleanup {
            deleteAccount(LABEL)
        }
    }

    @Test
    fun shouldNotShowDiscardDialogWithoutChanges() {
        launch()
        pressBackUnconditionally()
        assertCanceled()
    }

    @Test
    fun shouldKeepStateAfterRotation() {
        launch()
        setCurrency("VND")
        setAccountType(AccountType.INVESTMENT.name)
        doWithRotation {
            onView(withId(R.id.Currency)).check(
                matches(
                    withSpinnerText(
                        java.util.Currency.getInstance(
                            "VND"
                        ).displayName
                    )
                )
            )
            onView(
                withId(R.id.AccountType)
            ).check(matches(withSpinnerText(AccountType.INVESTMENT.name)))
        }
    }

    private fun setCurrency(currency: String) {
        BaristaClickInteractions.clickOn(R.id.Currency)
        onData(
            allOf(
                instanceOf(Currency::class.java),
                withCurrency(currency)
            )
        ).perform(click())
    }

    private fun setAccountType(accountType: String) {
        BaristaClickInteractions.clickOn(R.id.AccountType)
        onData(
            withAccountType(accountType)
        ).perform(click())
    }

    companion object {
        private const val LABEL = "Test account"
    }
}
