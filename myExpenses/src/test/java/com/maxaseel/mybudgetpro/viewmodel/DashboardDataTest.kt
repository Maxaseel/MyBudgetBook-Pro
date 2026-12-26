package com.maxaseel.mybudgetpro.viewmodel

import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.insertTransfer
import com.maxaseel.mybudgetpro.db2.createAccount
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_CASH
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.AmountCriterion
import com.maxaseel.mybudgetpro.provider.filter.Operation
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class DashboardDataTest : BaseTestWithRepository() {
    @Test
    fun calendarUpdatesWhenTransactionsChange() = runBlocking {
        val date = LocalDate.of(2026, 12, 1)
        val account = insertAccount("Live updates")
        val model = MyExpensesV2ViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val ready = CompletableDeferred<Unit>()
        val updated = CompletableDeferred<List<CalendarGroup>>()
        val collector = launch {
            model.dashboardCalendarGroups(account).collect { result ->
                val groups = result.getOrThrow()
                ready.complete(Unit)
                if (groups.any { it.date == date && it.income == 1234L }) updated.complete(groups)
            }
        }
        suspend fun waitFor(result: CompletableDeferred<*>) = withTimeout(5_000) {
            while (!result.isCompleted) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(10)
            }
        }
        try {
            waitFor(ready)
            repository.insertTransaction(account, 1234, date = date.atStartOfDay())
            application.contentResolver.notifyChange(TransactionProvider.TRANSACTIONS_URI, null)
            waitFor(updated)
            assertThat(updated.await().single { it.date == date }.income).isEqualTo(1234L)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun queriesSelectedPeriodAndAccountWithoutCountingTransfersOrVoidEntries() = runTest {
        val month = LocalDate.of(2026, 2, 1)
        val cash = insertAccount("Cash")
        val bank = insertAccount("Bank")
        val excluded = repository.createAccount(
            Account(
                label = "Excluded",
                type = repository.findAccountType(PREDEFINED_NAME_CASH)!!,
                currency = currencyContext.homeCurrencyString,
                parentId = cash,
                excludeFromTotals = true
            )
        ).id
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
        repository.insertTransfer(cash, excluded, -200, date = month.atStartOfDay())
        repository.insertTransaction(excluded, -300, date = month.atStartOfDay())
        val model = MyExpensesV2ViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)

        val cashOnly = model.dashboardEntries(cash, month, month.plusMonths(1)).first()
        assertThat(cashOnly.dashboardTotals()).isEqualTo(DashboardTotals(2500, -700, 1, 1))

        val allAccounts = model.dashboardEntries(null, month, month.plusMonths(1)).first()
        assertThat(allAccounts.dashboardTotals()).isEqualTo(DashboardTotals(2500, -1050, 1, 2))

        val selected = listOf(cash, excluded)
        val selectedEntries = model.dashboardEntries(null, month, month.plusMonths(1), selected).first()
        assertThat(selectedEntries.dashboardTotals()).isEqualTo(DashboardTotals(2500, -1000, 1, 2))
        val selectedCalendar = model.dashboardCalendarGroups(null, selected).first().getOrThrow()
        assertThat(selectedCalendar.single { it.date == month }).isEqualTo(
            CalendarGroup(month, income = 2500, expenses = -1000, transfers = -100)
        )
        val onlyExpense = AmountCriterion(Operation.EQ, listOf(-300L), currencyContext.homeCurrencyString, false)
        val filteredCalendar = model.dashboardCalendarGroups(null, selected, onlyExpense).first().getOrThrow()
        assertThat(filteredCalendar.single { it.date == month }).isEqualTo(
            CalendarGroup(month, income = 0, expenses = -300, transfers = 0)
        )
        val overview = overviewMonths(month, 0, selectedCalendar, filteredCalendar)[3]
        assertThat(overview.expenses).isEqualTo(-300)
        assertThat(overview.balance).isEqualTo(1400)

        val cashCalendar = model.dashboardCalendarGroups(cash).first().getOrThrow()
        assertThat(cashCalendar.single { it.date == month }).isEqualTo(
            CalendarGroup(month, income = 2500, expenses = -700, transfers = -300)
        )
        val allCalendar = model.dashboardCalendarGroups(null).first().getOrThrow()
        assertThat(allCalendar.single { it.date == month }).isEqualTo(
            CalendarGroup(month, income = 2500, expenses = -1050, transfers = -200)
        )
    }
    @Test
    fun statisticsGroupEverySubcategoryInsteadOfEachTransactionTitle() = runTest {
        val month = LocalDate.of(2026, 12, 1)
        val account = insertAccount("Statistics")
        val root = writeCategory("النقل")
        val first = writeCategory("العمليات", root)
        val second = writeCategory("المعلومات", root)
        val otherRoot = writeCategory("Other")
        val otherChild = writeCategory("العمليات", otherRoot)
        repository.insertTransaction(account, 1000, categoryId = root, date = month.atStartOfDay())
        repository.insertTransaction(account, -200, categoryId = first, comment = "First name", date = month.atStartOfDay())
        repository.insertTransaction(account, -300, categoryId = first, comment = "Second name", date = month.atStartOfDay())
        repository.insertTransaction(account, -100, categoryId = second, date = month.atStartOfDay())
        repository.insertTransaction(account, -50, categoryId = otherChild, date = month.atStartOfDay())
        repository.insertTransaction(account, -999, categoryId = first, date = month.plusMonths(1).atStartOfDay())
        val model = MyExpensesV2ViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val groups = model.dashboardEntries(account, month, month.plusMonths(1)).first().dashboardCategoryGroups(month)
        val transport = groups.single { it.label == "النقل" }
        assertThat(transport.amount).isEqualTo(400)
        assertThat(transport.children).containsExactly(
            DashboardCategoryAmount("النقل", 1000),
            DashboardCategoryAmount("العمليات", -500),
            DashboardCategoryAmount("المعلومات", -100)
        )
        assertThat(groups.single { it.label == "Other" }.children)
            .containsExactly(DashboardCategoryAmount("العمليات", -50))
        Unit
    }

    @Test
    fun statisticsCountSplitPartsOnceAndIncludeUnassigned() {
        val month = LocalDate.of(2026, 12, 1)
        val entries = listOf(
            DashboardEntry(month, -1000, null, null, false, true),
            DashboardEntry(month, -400, "Root > Child", "One", true, false),
            DashboardEntry(month, -600, null, "Two", true, false),
            DashboardEntry(month.minusDays(1), -500, "Root > Child", null, false, false),
            DashboardEntry(month.plusMonths(1), -500, "Root > Child", null, false, false)
        )
        val groups = entries.dashboardCategoryGroups(month)
        assertThat(groups.sumOf { it.amount }).isEqualTo(-1000)
        assertThat(groups.single { it.label == "Root" }.children)
            .containsExactly(DashboardCategoryAmount("Child", -400))
        assertThat(groups.single { it.label == null }.amount).isEqualTo(-600)
    }

}
