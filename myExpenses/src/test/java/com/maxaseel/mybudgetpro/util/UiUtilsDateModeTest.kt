package com.maxaseel.mybudgetpro.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.prefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.ui.UiUtils.DateMode
import com.maxaseel.mybudgetpro.util.ui.getDateMode

@RunWith(RobolectricTestRunner::class)
class UiUtilsDateModeTest {

    private fun mockPref(prefKey: PrefKey, value: Boolean) {
       whenever(prefHandler.getBoolean(eq(prefKey), any())).thenReturn(value)
    }

    @Test
    fun withTimeAndWithValueDate() {
        mockPref(PrefKey.TRANSACTION_WITH_TIME, true)
        mockPref(PrefKey.TRANSACTION_WITH_VALUE_DATE, true)
        assertThat(dateMode(AccountType.CASH)).isEqualTo(DateMode.DATE_TIME)
        assertThat(dateMode(AccountType.BANK)).isEqualTo(DateMode.BOOKING_VALUE)
    }

    @Test
    fun withTimeAndWithoutValueDate() {
        mockPref(PrefKey.TRANSACTION_WITH_TIME, true)
        mockPref(PrefKey.TRANSACTION_WITH_VALUE_DATE, false)
        assertThat(dateMode(AccountType.CASH)).isEqualTo(DateMode.DATE_TIME)
        assertThat(dateMode(AccountType.BANK)).isEqualTo(DateMode.DATE_TIME)
    }

    @Test
    fun withoutTimeAndWithValueDate() {
        mockPref(PrefKey.TRANSACTION_WITH_TIME, false)
        mockPref(PrefKey.TRANSACTION_WITH_VALUE_DATE, true)
        assertThat(dateMode(AccountType.CASH)).isEqualTo(DateMode.DATE)
        assertThat(dateMode(AccountType.BANK)).isEqualTo(DateMode.BOOKING_VALUE)
    }

    @Test
    fun withoutTimeAndWithoutValueDate() {
        mockPref(PrefKey.TRANSACTION_WITH_TIME, false)
        mockPref(PrefKey.TRANSACTION_WITH_VALUE_DATE, false)
        assertThat(dateMode(AccountType.CASH)).isEqualTo(DateMode.DATE)
        assertThat(dateMode(AccountType.BANK)).isEqualTo(DateMode.DATE)
    }

    private fun dateMode(accountType: AccountType): DateMode {
        return getDateMode(accountType, prefHandler)
    }
}