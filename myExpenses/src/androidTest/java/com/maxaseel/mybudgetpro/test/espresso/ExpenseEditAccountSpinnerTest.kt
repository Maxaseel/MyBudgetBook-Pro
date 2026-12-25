package com.maxaseel.mybudgetpro.test.espresso

import android.widget.Spinner
import com.google.common.truth.Truth.assertThat
import java.util.Currency
import org.junit.After
import org.junit.Before
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.adapter.SpinnerItem
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.findAccountFlag
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.db2.setAccountProperty
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_BANK
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_FAVORITE
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_INACTIVE
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.KEY_FLAG
import com.maxaseel.mybudgetpro.testutils.ACCOUNT_LABEL_1
import com.maxaseel.mybudgetpro.testutils.BaseExpenseEditTest
import com.maxaseel.mybudgetpro.testutils.TestShard2
import com.maxaseel.mybudgetpro.testutils.cleanup

@TestShard2
class ExpenseEditAccountSpinnerTest : BaseExpenseEditTest() {
    private lateinit var favoriteAccount: Account
    private lateinit var hiddenAccount: Account
    private lateinit var currency1: CurrencyUnit
    private lateinit var currency2: CurrencyUnit

    @Before
    fun fixture() {
        val inactive = repository.findAccountFlag(PREDEFINED_NAME_INACTIVE)!!.id
        val favorite = repository.findAccountFlag(PREDEFINED_NAME_FAVORITE)!!.id
        currency1 = CurrencyUnit(Currency.getInstance("USD"))
        currency2 = CurrencyUnit(Currency.getInstance("EUR"))
        val type = repository.findAccountType(PREDEFINED_NAME_BANK)!!
        account1 =
            Account(label = ACCOUNT_LABEL_1, currency = currency1.code, type = type).createIn(
                repository
            )
        favoriteAccount =
            Account(label = "ZZZ", currency = currency2.code, type = type)
                .createIn(repository)
        repository.setAccountProperty(favoriteAccount.id, KEY_FLAG, favorite)
        hiddenAccount =
            Account(label = "AAA", currency = "JPY", type = type).createIn(repository)
        repository.setAccountProperty(hiddenAccount.id, KEY_FLAG, inactive)
    }

    @After
    fun clearDb() {
        cleanup {
            repository.deleteAccount(account1.id)
            repository.deleteAccount(favoriteAccount.id)
            repository.deleteAccount(hiddenAccount.id)
        }
    }

    @Test
    fun hiddenAccountIsSortedLast() {
        launch()
        testScenario.onActivity {
            val expectedOrder = listOf(favoriteAccount.id, account1.id, hiddenAccount.id)
            val actualOrder = buildList {
                with(it.findViewById<Spinner>(R.id.Account).adapter) {
                    for (index in 0 until count) {
                        val item = getItem(index)
                        if (item is SpinnerItem.Item<*>) {
                            add(item.data.id)
                        }
                    }
                }
            }
            assertThat(actualOrder).containsExactlyElementsIn(expectedOrder).inOrder()
        }
    }

    // https://github.com/mtotschnig/MyExpenses/issues/1775
    @Test
    fun transferAccountSelectionIsValid() {
        launch(getBaseIntent(Transactions.TYPE_TRANSFER)).use {
            checkAccount("ZZZ", R.id.TransferAccount)
        }
    }
}
