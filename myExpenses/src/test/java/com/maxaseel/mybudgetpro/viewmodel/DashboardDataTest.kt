package com.maxaseel.mybudgetpro.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.insertTransfer
import com.maxaseel.mybudgetpro.model.CrStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardDataTest : BaseTestWithRepository() {
    @Test
    fun queriesSelectedPeriodAndAccountWithoutCountingTransfersOrVoidEntries() = runTest {
        val month = LocalDate.of(2026, 2, 1)
        val cash = insertAccount("Cash")
        val bank = insertAccount("Bank")
        repository.insertTransaction(cash, 2500, date = month.atStartOfDay())
        repository.insertTransaction(cash, -700, date = month.atStartOfDay())
        repository.insertTransaction(bank, -350, date = month.atStartOfDay())
        repository.insertTransaction(
            cash,
            -400,
            crStatus = CrStatus.VOID,
            date = month.atStartOfDay()
        )
        repository.insertTransaction(cash, -500, date = month.plusMonths(1).atStartOfDay())
        repository.insertTransfer(cash, bank, -100, date = month.atStartOfDay())
        val model = MyExpensesV2ViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)

        val cashOnly = model.dashboardEntries(cash, month, month.plusMonths(1)).first()
        assertThat(cashOnly.dashboardTotals()).isEqualTo(DashboardTotals(2500, -700, 1, 1))

        val allAccounts = model.dashboardEntries(null, month, month.plusMonths(1)).first()
        assertThat(allAccounts.dashboardTotals()).isEqualTo(DashboardTotals(2500, -1050, 1, 2))
    }
}
