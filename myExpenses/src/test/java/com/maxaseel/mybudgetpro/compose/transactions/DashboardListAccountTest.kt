package com.maxaseel.mybudgetpro.compose.transactions

import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.viewmodel.data.PageAccount
import org.junit.Test

class DashboardListAccountTest {
    @Test fun defaultsToDailyGroupingWithoutChangingTheStoredAccount() {
        val account = PageAccount(label = "Test", currencyUnit = CurrencyUnit.DebugInstance, grouping = Grouping.NONE)
        assertThat(dashboardListAccount(account, true).grouping).isEqualTo(Grouping.DAY)
        assertThat(account.grouping).isEqualTo(Grouping.NONE)
        assertThat(dashboardListAccount(account, false)).isEqualTo(account)
        assertThat(dashboardListAccount(account, true, defaultDaily = false)).isEqualTo(account)
        val monthly = account.copy(grouping = Grouping.MONTH)
        assertThat(dashboardListAccount(monthly, true)).isEqualTo(monthly)
        val sortedByAmount = account.copy(sortBy = KEY_AMOUNT)
        assertThat(dashboardListAccount(sortedByAmount, true)).isEqualTo(sortedByAmount)
        val portfolio = account.copy(isPortfolio = true)
        assertThat(dashboardListAccount(portfolio, true)).isEqualTo(portfolio)
    }
}
