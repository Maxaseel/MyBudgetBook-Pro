package com.maxaseel.mybudgetpro.repository

import android.database.sqlite.SQLiteConstraintException
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.insertTransfer
import com.maxaseel.mybudgetpro.db2.setAccountProperty
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.provider.KEY_SEALED

@RunWith(RobolectricTestRunner::class)
class AccountTest : BaseTestWithRepository() {

    @Test(expected = SQLiteConstraintException::class)
    fun deleteTransactionInSealedAccount() {
        val currencyUnit = CurrencyUnit.DebugInstance
        val account =
            insertAccount(label = "Account 1", currency = currencyUnit.code, openingBalance = 100L)
        val transaction = repository.insertTransaction(accountId = account, amount = 100L)
        closeAccount(account)
        repository.deleteTransaction(transaction.id)
    }

    @Test
    fun deleteAccountWithTransferLinkedToSealedAccount() {
        val currencyUnit = CurrencyUnit.DebugInstance
        val account1 =
            insertAccount(label = "Account 1", currency = currencyUnit.code, openingBalance = 100L)
        val account2 =
            insertAccount(label = "Account 2", currency = currencyUnit.code, openingBalance = 100L)
        repository.insertTransfer(account1, account2, 100L)
        closeAccount(account2)
        repository.deleteAccount(account1)
    }

    private fun closeAccount(accountId: Long) {
        repository.setAccountProperty(accountId, KEY_SEALED, true)
    }
}
