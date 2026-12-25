package com.maxaseel.mybudgetpro.repository

import android.content.ContentUris
import android.content.ContentValues
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.markAsExported
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.KEY_STATUS
import com.maxaseel.mybudgetpro.provider.STATUS_EXPORTED
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.AmountCriterion
import com.maxaseel.mybudgetpro.provider.filter.Operation

@RunWith(RobolectricTestRunner::class)
class MarkExportedTest : BaseTestWithRepository() {

    @Test
    fun allowExportOnSealedAccount() {
        val currency = CurrencyUnit.DebugInstance
        val resolver = ApplicationProvider.getApplicationContext<MyApplication>().contentResolver
        val sealedAccount = insertAccount(label = "EUR-Account", currency = currency.code)
        repository.insertTransaction(
            accountId = sealedAccount,
            amount = 500L
        )

        val openAccount = insertAccount(label = "EUR-Account", currency = currency.code)
        repository.insertTransaction(
            accountId = openAccount,
            amount = 500L
        )

        val values = ContentValues(1)
        values.put(KEY_SEALED, true)
        resolver.update(
            ContentUris.withAppendedId(TransactionProvider.ACCOUNTS_URI, sealedAccount),
            values,
            null,
            null
        )
        repository.markAsExported(sealedAccount, null)
        val cursor = resolver.query(
            TransactionProvider.TRANSACTIONS_URI,
            arrayOf("count(*)"),
            "$KEY_STATUS = $STATUS_EXPORTED",
            null,
            null
        )!!
        cursor.moveToFirst()
        assertThat(cursor.getInt(0)).isEqualTo(1)
        cursor.close()
    }

    @Test
    fun markAsExportedWithAmountCriterionFilter() {
        val currency = CurrencyUnit.DebugInstance
        val resolver = ApplicationProvider.getApplicationContext<MyApplication>().contentResolver
        val account = insertAccount(label = "EUR-Account", currency = currency.code)
        repository.insertTransaction(
            accountId = account,
            amount = -500L
        )
        repository.insertTransaction(
            accountId = account,
            amount = -1000L
        )

        val filter = AmountCriterion(Operation.EQ, listOf(-500L), currency.code, false)
        repository.markAsExported(account, filter)

        val cursor = resolver.query(
            TransactionProvider.TRANSACTIONS_URI,
            arrayOf("count(*)"),
            "$KEY_STATUS = $STATUS_EXPORTED",
            null,
            null
        )!!
        cursor.moveToFirst()
        assertThat(cursor.getInt(0)).isEqualTo(1)
        cursor.close()
    }
}
