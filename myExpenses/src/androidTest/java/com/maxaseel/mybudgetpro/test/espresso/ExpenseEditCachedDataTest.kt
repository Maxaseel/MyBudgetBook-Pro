package com.maxaseel.mybudgetpro.test.espresso

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import org.junit.After
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.contract.TransactionsContract
import com.maxaseel.mybudgetpro.db2.createParty
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.deleteParty
import com.maxaseel.mybudgetpro.model2.Party
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.testutils.ACCOUNT_LABEL_1
import com.maxaseel.mybudgetpro.testutils.BaseExpenseEditTest
import com.maxaseel.mybudgetpro.testutils.TestShard2
import com.maxaseel.mybudgetpro.testutils.cleanup

@TestShard2
class ExpenseEditCachedDataTest : BaseExpenseEditTest() {

    private lateinit var party: Party

    // BUG: https://github.com/mtotschnig/MyExpenses/issues/1293
    // TODO: test all fields
    // fails on Tablet portrait
    @Test
    fun shouldRestoreCachedData() {
        account1 = buildAccount(ACCOUNT_LABEL_1)
        party = repository.createParty(Party.create(name = "John")!!)!!
        launch()
        unlock()
        setAmount(200)
        setStoredPayee("John")
        typeToAndCloseKeyBoard(R.id.Comment, "Kommentar")
        setOperationType(TransactionsContract.Transactions.TYPE_SPLIT)
        onView(withId(R.id.selected_item_chip)).check(matches(withText("John")))
        checkAmount(200)
        onView(withId(R.id.Comment)).check(matches(withText("Kommentar")))
    }

    @After
    fun clearDb() {
        cleanup {
            repository.deleteAccount(account1.id)
            repository.deleteParty(party.id)
            prefHandler.remove(PrefKey.AUTO_FILL_SWITCH)
            prefHandler.remove(PrefKey.AUTO_FILL_HINT_SHOWN)
        }
    }
}
