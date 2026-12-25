package com.maxaseel.mybudgetpro.test.provider

import android.content.ContentValues
import com.maxaseel.mybudgetpro.provider.KEY_CODE
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_FRACTION_DIGITS
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_SYMBOL
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.TABLE_CURRENCIES
import com.maxaseel.mybudgetpro.provider.TransactionDatabase
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.insert
import com.maxaseel.mybudgetpro.provider.update
import com.maxaseel.mybudgetpro.testutils.BaseDbTest

class CurrencyMigrationTest : BaseDbTest() {
    fun testUpgradeTo189() {
        val currencyCode = "EUR"
        // 1. Setup: Ensure currency exists with NULL custom values
        val values = ContentValues().apply {
            putNull(KEY_SYMBOL)
            putNull(KEY_FRACTION_DIGITS)
        }
        mDb.update(TABLE_CURRENCIES, values, "$KEY_CODE = ?", arrayOf(currencyCode))

        // 2. Setup: Set legacy preferences
        prefHandler.putString(currencyCode + "CustomCurrencySymbol", "€€")
        prefHandler.putInt(currencyCode + "CustomFractionDigits", 3)

        // 3. Execution: Call upgradeTo189
        val transactionDatabase = TransactionDatabase(targetContext, prefHandler)
        with(transactionDatabase) {
            mDb.upgradeTo189()
        }

        // 4. Verification
        mDb.query(
            "SELECT $KEY_SYMBOL, $KEY_FRACTION_DIGITS FROM $TABLE_CURRENCIES WHERE $KEY_CODE = ?",
            arrayOf(currencyCode)
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("€€", cursor.getString(KEY_SYMBOL))
            assertEquals(3, cursor.getInt(KEY_FRACTION_DIGITS))
        }
    }

    fun testUpgradeTo189ShouldNotOverwrite() {
        val currencyCode = "USD"
        // 1. Setup: Ensure currency exists WITH custom values already in DB
        val values = ContentValues().apply {
            put(KEY_SYMBOL, "$")
            put(KEY_FRACTION_DIGITS, 2)
        }
        mDb.update(TABLE_CURRENCIES, values, "$KEY_CODE = ?", arrayOf(currencyCode))

        // 2. Setup: Set legacy preferences to DIFFERENT values
        prefHandler.putString(currencyCode + "CustomCurrencySymbol", "US$")
        prefHandler.putInt(currencyCode + "CustomFractionDigits", 4)

        // 3. Execution: Call upgradeTo189
        val transactionDatabase = TransactionDatabase(targetContext, prefHandler)
        with(transactionDatabase) {
            mDb.upgradeTo189()
        }

        // 4. Verification: Should still be old values
        mDb.query(
            "SELECT $KEY_SYMBOL, $KEY_FRACTION_DIGITS FROM $TABLE_CURRENCIES WHERE $KEY_CODE = ?",
            arrayOf(currencyCode)
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("$", cursor.getString(KEY_SYMBOL))
            assertEquals(2, cursor.getInt(KEY_FRACTION_DIGITS))
        }
    }

    fun testUpgradeTo191() {
        val currencyCode = "HUF"
        // 1. Setup: Ensure currency exists with NULL fraction digits
        val values = ContentValues().apply {
            putNull(KEY_FRACTION_DIGITS)
        }
        mDb.update(TABLE_CURRENCIES, values, "$KEY_CODE = ?", arrayOf(currencyCode))

        // 2. Setup: Create an account using this currency
        val accountValues = ContentValues().apply {
            put(KEY_LABEL, "HUF Account")
            put(KEY_CURRENCY, currencyCode)
            put(KEY_TYPE, 1)
        }
        mDb.insert("accounts", accountValues)

        // 3. Execution: Call upgradeTo191
        val transactionDatabase = TransactionDatabase(targetContext, prefHandler)
        with(transactionDatabase) {
            mDb.upgradeTo191()
        }

        // 4. Verification: KEY_FRACTION_DIGITS should be populated
        mDb.query(
            "SELECT $KEY_FRACTION_DIGITS FROM $TABLE_CURRENCIES WHERE $KEY_CODE = ?",
            arrayOf(currencyCode)
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertFalse(cursor.isNull(0))
            val expectedDigits =
                java.util.Currency.getInstance(currencyCode).defaultFractionDigits.let {
                    if (it == -1) 8 else it
                }
            assertEquals(expectedDigits, cursor.getInt(KEY_FRACTION_DIGITS))
        }
    }
}
