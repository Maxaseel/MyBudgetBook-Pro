package com.maxaseel.mybudgetpro.test.provider

import junit.framework.TestCase
import com.maxaseel.mybudgetpro.provider.AccountInfo
import com.maxaseel.mybudgetpro.provider.TABLE_ACCOUNTS
import com.maxaseel.mybudgetpro.provider.TABLE_CURRENCIES
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.insert
import com.maxaseel.mybudgetpro.testutils.BaseDbTest
import com.maxaseel.mybudgetpro.testutils.CurrencyInfo

class CurrencyTest : BaseDbTest() {
    private val testCurrency = CurrencyInfo("Bitcoin", "BTC")

    fun testShouldNotDeleteFrameworkCurrency() {
        try {
            getMockContentResolver().delete(
                TransactionProvider.CURRENCIES_URI.buildUpon().appendPath("EUR").build(),
                null,
                null
            )
            fail("Expected deletion of framework currency to fail")
        } catch (e: IllegalArgumentException) {
            e.printStackTrace()
        }
    }

    fun testShouldDeleteUnUsedCurrency() {
        mDb
            .insert(
                TABLE_CURRENCIES,
                testCurrency.contentValues
            )
        val result = getMockContentResolver().delete(
            TransactionProvider.CURRENCIES_URI.buildUpon().appendPath(testCurrency.code).build(),
            null,
            null
        )
        TestCase.assertEquals(1, result)
    }

    fun testShouldNotDeleteUsedCurrency() {
        val testAccount = AccountInfo("Account 0", cashAccount.id, 0, testCurrency.code)

        mDb
            .insert(
                TABLE_CURRENCIES,
                testCurrency.contentValues
            )
        mDb
            .insert(
                TABLE_ACCOUNTS,
                testAccount.contentValues
            )
        val result = getMockContentResolver().delete(
            TransactionProvider.CURRENCIES_URI.buildUpon().appendPath(testCurrency.code).build(),
            null,
            null
        )
        TestCase.assertEquals(0, result)
    }
}
