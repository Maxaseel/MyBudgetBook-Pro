package com.maxaseel.mybudgetpro.viewmodel

import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.insertTransfer
import com.maxaseel.mybudgetpro.db2.createAccount
import com.maxaseel.mybudgetpro.db2.archive
import com.maxaseel.mybudgetpro.db2.createSplitTransaction
import com.maxaseel.mybudgetpro.db2.entities.Transaction
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.generateUuid
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_CASH
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.provider.filter.AmountCriterion
import com.maxaseel.mybudgetpro.provider.filter.Operation
import com.maxaseel.mybudgetpro.util.toEpoch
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
    fun cashFlowKeepsPostedTransfersOnlyWhenRequested() {
        val today = LocalDate.of(2026, 12, 20)
        val payment = DashboardEntry(today, -50, null, null, false, false)
        val rows = listOf(
            payment,
            payment.copy(amount = 35, isTransfer = true),
            payment.copy(date = today.plusDays(1), amount = 100),
            payment.copy(amount = -30, isPart = true),
            payment.copy(amount = -75, status = com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE)
        )
        assertThat(rows.dashboardCashFlow(today, ignoreTransfers = false)).isEqualTo(-15L)
        assertThat(rows.dashboardCashFlow(today, ignoreTransfers = true)).isEqualTo(-50L)
        assertThat(rows.dashboardCashFlow(null, ignoreTransfers = false)).isEqualTo(85L)
    }

    @Test
    fun exhaustingBudgetsReservesTheFullRemainderEvenWithOverspending() {
        val remainders = listOf(100L, -70L, 25L)
        assertThat(dashboardBudgetAdjustment(remainders, exhaust = true)).isEqualTo(125L)
        assertThat(dashboardBudgetAdjustment(remainders, exhaust = false)).isEqualTo(55L)
        assertThat(dashboardBudgetAdjustment(listOf(-10L), exhaust = false)).isEqualTo(0L)
    }

    @Test
    fun dayQueryRefreshesWhenATransactionIsAdded() = runBlocking {
        val day = LocalDate.of(2026, 12, 3)
        val account = insertAccount("Live day")
        val model = MyExpensesV2ViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val ready = CompletableDeferred<Unit>()
        val updated = CompletableDeferred<List<DashboardEntry>>()
        val collector = launch {
            model.dashboardEntries(account, day, day.plusDays(1), includeTransfers = true).collect { rows ->
                ready.complete(Unit)
                if (rows.any { it.amount == -1234L }) updated.complete(rows)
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
            repository.insertTransaction(account, -1234, date = day.atStartOfDay())
            application.contentResolver.notifyChange(TransactionProvider.TRANSACTIONS_URI, null)
            waitFor(updated)
            assertThat(updated.await().single().amount).isEqualTo(-1234L)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun dayQueryHonorsDateAndSelectedAccountsAndRetainsTransferAndComment() = runTest {
        val day = LocalDate.of(2026, 12, 31)
        val cash = insertAccount("Day cash")
        val bank = insertAccount("Day bank")
        val other = insertAccount("Day other")
        val expense = repository.insertTransaction(cash, -100, comment = "Day note", date = day.atTime(23, 59))
        repository.insertTransaction(cash, -200, date = day.plusDays(1).atStartOfDay())
        repository.insertTransaction(other, -300, date = day.atStartOfDay())
        repository.insertTransfer(cash, bank, -40, date = day.atStartOfDay())
        val model = MyExpensesV2ViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val selected = model.dashboardEntries(null, day, day.plusDays(1), listOf(cash, bank),
            includeTransfers = true).first()
        assertThat(selected.map { it.accountId }.toSet()).containsExactly(cash, bank)
        assertThat(selected.single { it.transactionId == expense.data.id }.comment).isEqualTo("Day note")
        val transfers = selected.filter { it.isTransfer }
        assertThat(transfers).hasSize(2)
        assertThat(transfers.map { it.transferPeerId }).containsExactlyElementsIn(transfers.map { it.transactionId })
        assertThat(selected).hasSize(3)
    }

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
        val monthDetails = model.dashboardEntries(null, month, month.plusMonths(1), selected,
            includeTransfers = true).first()
        assertThat(monthDetails.filter { it.isTransfer }).isNotEmpty()
        assertThat(monthDetails.filterNot { it.isTransfer }.dashboardTotals())
            .isEqualTo(DashboardTotals(2500, -1000, 1, 2))
        val selectedCalendar = model.dashboardCalendarGroups(null, selected).first().getOrThrow()
        assertThat(selectedCalendar.single { it.date == month }).isEqualTo(
            CalendarGroup(month, income = 2500, expenses = -1000, transfers = -100)
        )
        val onlyExpense = AmountCriterion(Operation.EQ, listOf(-300L), currencyContext.homeCurrencyString, false)
        val filteredCalendar = model.dashboardCalendarGroups(null, selected, onlyExpense).first().getOrThrow()
        val filteredRows = model.dashboardEntries(null, month, month.plusMonths(1), selected, onlyExpense).first()
        assertThat(filteredRows.filterNot { it.isSplit || it.status == com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE }
            .sumOf { it.amount }).isEqualTo(-300)
        assertThat(filteredRows.map { it.accountId }).containsExactly(excluded)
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
        val anotherAccount = insertAccount("Statistics extra")
        val outsideAccount = insertAccount("Statistics excluded")
        repository.insertTransaction(account, 1000, categoryId = root, date = month.atStartOfDay())
        val firstRow = repository.insertTransaction(account, -200, categoryId = first, comment = "First name", date = month.atStartOfDay())
        val secondRow = repository.insertTransaction(account, -300, categoryId = first, comment = "Second name", date = month.atStartOfDay())
        repository.insertTransaction(account, -100, categoryId = second, date = month.atStartOfDay())
        repository.insertTransaction(account, -50, categoryId = otherChild, date = month.atStartOfDay())
        val anotherRow = repository.insertTransaction(anotherAccount, -75, categoryId = first, date = month.atStartOfDay())
        repository.insertTransaction(outsideAccount, -900, categoryId = first, date = month.atStartOfDay())
        repository.insertTransaction(account, -999, categoryId = first, date = month.plusMonths(1).atStartOfDay())
        val model = MyExpensesV2ViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val entries = model.dashboardEntries(account, month, month.plusMonths(1)).first()
        val groups = entries.dashboardCategoryGroups(month)
        val transport = groups.single { it.label == "النقل" }
        assertThat(transport.amount).isEqualTo(400)
        assertThat(transport.children).containsExactly(
            DashboardCategoryAmount("النقل", 1000),
            DashboardCategoryAmount("العمليات", -500, "النقل > العمليات"),
            DashboardCategoryAmount("المعلومات", -100, "النقل > المعلومات")
        )
        assertThat(groups.single { it.label == "Other" }.children)
            .containsExactly(DashboardCategoryAmount("العمليات", -50, "Other > العمليات"))
        val categoryRows = entries.dashboardCategoryEntries(month, "النقل > العمليات", false)
        assertThat(categoryRows.map { it.transactionId }).containsExactly(firstRow.id, secondRow.id)
        assertThat(categoryRows.map { it.accountId }).containsExactly(account, account)
        assertThat(entries.dashboardCategoryEntries(month, "النقل", true).sumOf { it.amount }).isEqualTo(400)
        val selectedEntries = model.dashboardEntries(null, month, month.plusMonths(1),
            listOf(account, anotherAccount)).first()
        assertThat(selectedEntries.dashboardCategoryEntries(month, "النقل > العمليات", false)
            .map { it.transactionId }).containsExactly(firstRow.id, secondRow.id, anotherRow.id)
        repository.archive(account, month to month.plusMonths(1).minusDays(1))
        val archivedEntries = model.dashboardEntries(account, month, month.plusMonths(1)).first()
        assertThat(archivedEntries.dashboardCategoryEntries(month, "النقل > العمليات", false)
            .map { it.detailTransactionId }).containsExactly(firstRow.id, secondRow.id)
        assertThat(archivedEntries.dashboardCategoryGroups(month).single { it.label == "النقل" }.amount)
            .isEqualTo(400)
        assertThat(archivedEntries.dashboardTotals()).isEqualTo(DashboardTotals(1000, -650, 1, 4))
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
            .containsExactly(DashboardCategoryAmount("Child", -400, "Root > Child"))
        assertThat(groups.single { it.label == null }.amount).isEqualTo(-600)
        assertThat(entries.dashboardCategoryEntries(month, "Root", true).map { it.amount }).containsExactly(-400L)
        assertThat(entries.dashboardCategoryEntries(month, null, false).map { it.amount }).containsExactly(-600L)
    }

    @Test
    fun categoryDetailsDistinguishDirectRowsFromSameNamedSubcategory() {
        val month = LocalDate.of(2026, 12, 1)
        val entries = listOf(
            DashboardEntry(month, -100, "Root", "Direct", false, false, transactionId = 1),
            DashboardEntry(month, -200, "Root > Root", "Child", false, false, transactionId = 2),
            DashboardEntry(month, -300, "Other > Root", "Other", false, false, transactionId = 3),
            DashboardEntry(month.plusMonths(1), -400, "Root", "Later", false, false, transactionId = 4)
        )
        val group = entries.dashboardCategoryGroups(month).single { it.label == "Root" }
        assertThat(group.children.map { it.path }).containsExactly("Root", "Root > Root")
        assertThat(entries.dashboardCategoryEntries(month, "Root", false).map { it.transactionId }).containsExactly(1L)
        assertThat(entries.dashboardCategoryEntries(month, "Root > Root", false).map { it.transactionId }).containsExactly(2L)
        assertThat(entries.dashboardCategoryEntries(month, "Root", true).map { it.transactionId }).containsExactly(1L, 2L)
    }

    @Test
    fun categoryDetailsOpenSplitParentBeforeAndAfterArchiving() = runTest {
        val month = LocalDate.of(2026, 12, 1)
        val account = insertAccount("Split details")
        val root = writeCategory("Root")
        val child = writeCategory("Child", root)
        val epoch = month.atStartOfDay().toEpoch()
        val split = repository.createSplitTransaction(
            Transaction(accountId = account, amount = -1000, date = epoch, categoryId = SPLIT_CATID, uuid = generateUuid()),
            listOf(
                Transaction(accountId = account, amount = -400, date = epoch, categoryId = child, uuid = generateUuid()),
                Transaction(accountId = account, amount = -600, date = epoch, categoryId = root, uuid = generateUuid())
            )
        )
        val model = MyExpensesV2ViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        suspend fun childRow() = model.dashboardEntries(account, month, month.plusMonths(1)).first()
            .dashboardCategoryEntries(month, "Root > Child", false).single()
        assertThat(childRow().detailTransactionId).isEqualTo(split.id)
        repository.archive(account, month to month)
        assertThat(childRow().detailTransactionId).isEqualTo(split.id)
        val groups = model.dashboardEntries(account, month, month.plusMonths(1)).first().dashboardCategoryGroups(month)
        assertThat(groups.single { it.label == "Root" }.amount).isEqualTo(-1000)
    }

}
