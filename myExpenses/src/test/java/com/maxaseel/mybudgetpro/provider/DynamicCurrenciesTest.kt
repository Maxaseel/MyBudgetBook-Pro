package com.maxaseel.mybudgetpro.provider

import androidx.datastore.preferences.core.edit
import com.google.common.truth.Truth
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.preference.dynamicExchangeRatesDefaultKey

@RunWith(RobolectricTestRunner::class)
class DynamicCurrenciesTest: BaseTestWithRepository() {

    @Before
    fun setup() {
        insertAccount("Home")
        insertAccount("ForeignStatic", currency = "VND")
        insertAccount("ForeignDynamic", currency = "PLN", dynamic = true)
    }

    @Test
    fun testDynamicCurrenciesPerAccount() {
        val currencies = contentResolver.query(
            TransactionProvider.DYNAMIC_CURRENCIES_URI,
            null, null, null, null
        )!!.useAndMapToList {
            it.getString(0)
        }
        Truth.assertThat(currencies).containsExactly("PLN")
    }

    @Test
    fun testDynamicCurrenciesAllDynamic() {
        runBlocking {
            dataStore.edit {
                it[dynamicExchangeRatesDefaultKey] = "DYNAMIC"
            }
        }
        val currencies = contentResolver.query(
            TransactionProvider.DYNAMIC_CURRENCIES_URI,
            null, null, null, null
        )!!.useAndMapToList {
            it.getString(0)
        }
        Truth.assertThat(currencies).containsExactly("PLN", "VND")
    }
    @Test
    fun testDynamicCurrenciesAllStatic() {
        runBlocking {
            dataStore.edit {
                it[dynamicExchangeRatesDefaultKey] = "STATIC"
            }
        }
        val currencies = contentResolver.query(
            TransactionProvider.DYNAMIC_CURRENCIES_URI,
            null, null, null, null
        )!!.useAndMapToList {
            it.getString(0)
        }
        Truth.assertThat(currencies).isEmpty()
    }
}