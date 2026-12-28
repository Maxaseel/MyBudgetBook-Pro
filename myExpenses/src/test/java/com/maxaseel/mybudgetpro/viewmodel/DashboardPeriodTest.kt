package com.maxaseel.mybudgetpro.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.maxaseel.mybudgetpro.compose.main.MonthSort
import com.maxaseel.mybudgetpro.compose.main.withDashboardSort
import com.maxaseel.mybudgetpro.db2.insertTransfer
import androidx.paging.PagingSource
import androidx.paging.PagingConfig
import androidx.paging.PagingState
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.writeTag
import com.maxaseel.mybudgetpro.provider.filter.TagCriterion
import com.maxaseel.mybudgetpro.db2.createAccount
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_CASH
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.provider.filter.AndCriterion
import com.maxaseel.mybudgetpro.provider.filter.CommentCriterion
import com.maxaseel.mybudgetpro.provider.filter.DateCriterion
import com.maxaseel.mybudgetpro.viewmodel.data.HeaderData
import com.maxaseel.mybudgetpro.viewmodel.data.PageAccount
import java.time.LocalDate
import java.time.LocalDateTime
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardPeriodTest : BaseViewModelTest() {
    private fun pumpUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10000
        while (!condition() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertThat(condition()).isTrue()
    }

    @Test fun futureLimitFiltersRowsAndPreservesTheSavedFilter() = runBlocking {
        val viewModel = MyExpensesViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle())
        application.appComponent.inject(viewModel)
        val id = insertAccount("Future limit")
        val day = LocalDate.of(2026, 12, 15)
        val past = repository.insertTransaction(accountId = id, amount = -100, comment = "keep",
            date = day.minusDays(1).atStartOfDay()).data.id
        val today = repository.insertTransaction(accountId = id, amount = -200, comment = "keep",
            date = day.atTime(23, 59)).data.id
        repository.insertTransaction(accountId = id, amount = -300, comment = "keep",
            date = day.plusDays(1).atStartOfDay())
        val saved = CommentCriterion("keep")
        viewModel.filterPersistence.getValue(id).persist(saved)
        val filter = viewModel.dashboardEffectiveFilter(id)
        pumpUntil { filter.value == saved }
        viewModel.setDashboardMonth(day)
        viewModel.setDashboardFutureLimit(day)
        val expected = AndCriterion(setOf(
            AndCriterion(setOf(saved, DateCriterion(day.withDayOfMonth(1), day.withDayOfMonth(31)))),
            DateCriterion(com.maxaseel.mybudgetpro.provider.filter.Operation.LTE, day)
        ))
        pumpUntil { filter.value == expected }
        val account = PageAccount(id = id, currencyUnit = currencyContext[currencyContext.homeCurrencyString],
            label = "Future limit", grouping = Grouping.DAY)
        val source = viewModel.buildTransactionPagingSource(account)
        val page = source.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
            as PagingSource.LoadResult.Page
        assertThat(page.data.map { it.id }).containsExactly(past, today)
        source.invalidate()
        viewModel.setDashboardFutureLimit(null)
        viewModel.setDashboardMonth(null)
        pumpUntil { filter.value == saved }
        assertThat(viewModel.filterPersistence.getValue(id).getValue()).isEqualTo(saved)
    }

    @Test fun configuredMonthStartSetsRangeAcrossTheCalendarBoundary() {
        val viewModel = MyExpensesViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle())
        application.appComponent.inject(viewModel)
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(application)
        val prefHandler = application.appComponent.prefHandler()
        val key = com.maxaseel.mybudgetpro.preference.PrefKey.GROUP_MONTH_STARTS
        val original = prefHandler.getString(key)
        prefHandler.putString(key, "15")
        try {
            val id = insertAccount("Custom period")
            val filter = viewModel.dashboardEffectiveFilter(id)
            viewModel.setDashboardMonth(LocalDate.of(2026, 12, 1))
            val expected = DateCriterion(LocalDate.of(2026, 12, 15), LocalDate.of(2027, 1, 14))
            pumpUntil { filter.value == expected }
        } finally {
            prefHandler.putString(key, original)
        }
    }

    @Test fun watchListLeavesRegularFilterIntact() {
        val viewModel = MyExpensesViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle())
        application.appComponent.inject(viewModel)
        val id = insertAccount("Watch list")
        val tag = TagCriterion("Watch list", repository.writeTag("Watch list"))
        val filter = viewModel.dashboardEffectiveFilter(id)
        val normal = DateCriterion(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
        viewModel.setDashboardMonth(LocalDate.of(2026, 12, 9))
        pumpUntil { filter.value == normal }
        viewModel.setDashboardWatch(tag)
        pumpUntil { filter.value == AndCriterion(setOf(normal, tag)) }
        viewModel.setDashboardWatch(null)
        pumpUntil { filter.value == normal }
    }

    @Test fun monthFiltersRowsAndHeadersWithoutChangingSavedFilter() = runBlocking {
        val viewModel = MyExpensesViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle())
        application.appComponent.inject(viewModel)
        val id = insertAccount(label = "Period test")
        val first = repository.insertTransaction(accountId = id, amount = -100, comment = "keep",
            date = LocalDateTime.of(2026, 12, 1, 0, 0)).data.id
        val last = repository.insertTransaction(accountId = id, amount = -200, comment = "keep",
            date = LocalDateTime.of(2026, 12, 31, 23, 59)).data.id
        repository.insertTransaction(accountId = id, amount = -300, comment = "omit",
            date = LocalDateTime.of(2026, 12, 15, 12, 0))
        repository.insertTransaction(accountId = id, amount = -400, comment = "keep",
            date = LocalDateTime.of(2027, 1, 1, 0, 0))
        val savedFilter = CommentCriterion("keep")
        viewModel.filterPersistence.getValue(id).persist(savedFilter)
        val effectiveFilter = viewModel.dashboardEffectiveFilter(id)
        pumpUntil { effectiveFilter.value == savedFilter }
        val account = PageAccount(id = id, currencyUnit = currencyContext[currencyContext.homeCurrencyString],
            label = "Period test", grouping = Grouping.DAY)
        val previousSource = viewModel.buildTransactionPagingSource(account)
        viewModel.setDashboardMonth(LocalDate.of(2026, 12, 12))
        pumpUntil { effectiveFilter.value is AndCriterion && previousSource.invalid }
        val source = viewModel.buildTransactionPagingSource(account)
        val page = source.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
            as PagingSource.LoadResult.Page
        assertThat(page.data.map { it.id }).containsExactly(first, last)
        val headerState = viewModel.headerData(account, true)
        val headerCollector = launch(Dispatchers.Default) { headerState.collect {} }
        pumpUntil { headerState.value is HeaderData }
        val header = headerState.value as HeaderData
        assertThat(header.groups).hasSize(2)
        assertThat(header.groups.values.sumOf { it.delta.amountMinor }).isEqualTo(-300)
        source.invalidate()
        headerCollector.cancelAndJoin()
        viewModel.setDashboardMonth(null)
        pumpUntil { effectiveFilter.value == savedFilter }
        assertThat(viewModel.filterPersistence.getValue(id).getValue()).isEqualTo(savedFilter)
        val unbounded = viewModel.buildTransactionPagingSource(account)
        val allMatching = unbounded.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
            as PagingSource.LoadResult.Page
        assertThat(allMatching.data).hasSize(3)
        unbounded.invalidate()
    }
    @Test fun selectAllIncludesUnloadedPagesAndRespectsMonthAndSavedFilter() = runBlocking {
        val viewModel = MyExpensesViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle())
        application.appComponent.inject(viewModel)
        val id = insertAccount(label = "Selection test")
        val expected = (0..PAGE_SIZE).map {
            repository.insertTransaction(accountId = id, amount = -100, comment = "keep",
                date = LocalDateTime.of(2026, 12, 15, 12, 0)).data.id
        }
        repository.insertTransaction(accountId = id, amount = -100, comment = "omit",
            date = LocalDateTime.of(2026, 12, 15, 12, 0))
        repository.insertTransaction(accountId = id, amount = -100, comment = "keep",
            date = LocalDateTime.of(2027, 1, 1, 12, 0))
        viewModel.filterPersistence.getValue(id).persist(CommentCriterion("keep"))
        viewModel.setDashboardMonth(LocalDate.of(2026, 12, 1))
        val effectiveFilter = viewModel.dashboardEffectiveFilter(id)
        pumpUntil { effectiveFilter.value is AndCriterion }
        val account = PageAccount(id = id, currencyUnit = currencyContext[currencyContext.homeCurrencyString],
            label = "Selection test", grouping = Grouping.DAY)
        assertThat(viewModel.selectAllTransactions(account)).isTrue()
        assertThat(viewModel.selectionState.value.map { it.id }).containsExactlyElementsIn(expected)
        Unit
    }

    @Test fun multipleAccountsRestrictTransactionsAndSelectAllWithoutChangingSavedFilter() = runBlocking {
        val viewModel = MyExpensesViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle())
        application.appComponent.inject(viewModel)
        val firstAccount = insertAccount("First selected")
        val otherAccount = insertAccount("Not selected")
        val secondAccount = repository.createAccount(Account(
            label = "Second selected",
            type = repository.findAccountType(PREDEFINED_NAME_CASH)!!,
            currency = currencyContext.homeCurrencyString,
            parentId = otherAccount,
            excludeFromTotals = true
        )).id
        val month = LocalDate.of(2026, 12, 1)
        val first = repository.insertTransaction(firstAccount, -100, comment = "keep", date = month.atStartOfDay()).id
        val second = repository.insertTransaction(secondAccount, -200, comment = "keep", date = month.atStartOfDay()).id
        val other = repository.insertTransaction(otherAccount, -300, comment = "keep", date = month.atStartOfDay()).id
        repository.insertTransaction(firstAccount, -400, comment = "omit", date = month.atStartOfDay())
        repository.insertTransaction(secondAccount, -500, comment = "keep", date = month.plusMonths(1).atStartOfDay())
        val saved = CommentCriterion("keep")
        viewModel.filterPersistence.getValue(0L).persist(saved)
        viewModel.setDashboardMonth(month)
        viewModel.setDashboardAccounts(listOf(firstAccount, secondAccount))
        val filter = viewModel.dashboardEffectiveFilter(0L)
        pumpUntil { filter.value is AndCriterion && filter.value.toString().contains("CommentCriterion") }
        val aggregate = PageAccount(id = 0, currencyUnit = currencyContext.homeCurrencyUnit,
            label = "Selected", grouping = Grouping.DAY, accountGrouping = AccountGrouping.NONE)
        val source = viewModel.buildTransactionPagingSource(aggregate)
        val page = source.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
            as PagingSource.LoadResult.Page
        assertThat(page.data.map { it.id }).containsExactly(first, second)
        viewModel.setDashboardAccounts(listOf(firstAccount, otherAccount))
        pumpUntil { source.invalid }
        val next = viewModel.buildTransactionPagingSource(aggregate)
        next.compareWithLast(source)
        val state = PagingState(pages = listOf(page), anchorPosition = 1,
            config = PagingConfig(pageSize = PAGE_SIZE), leadingPlaceholderCount = 0)
        assertThat(next.getRefreshKey(state)).isNull()
        val nextPage = next.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
            as PagingSource.LoadResult.Page
        assertThat(nextPage.data.map { it.id }).containsExactly(first, other)
        next.invalidate()
        viewModel.setDashboardAccounts(listOf(firstAccount, secondAccount))
        assertThat(viewModel.selectAllTransactions(aggregate)).isTrue()
        assertThat(viewModel.selectionState.value.map { it.id }).containsExactly(first, second)
        assertThat(viewModel.filterPersistence.getValue(0L).getValue()).isEqualTo(saved)
        viewModel.setDashboardAccounts(null)
        val all = viewModel.buildTransactionPagingSource(aggregate)
        val allPage = all.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
            as PagingSource.LoadResult.Page
        assertThat(allPage.data).hasSize(2)
        all.invalidate()
    }

    @Test fun dashboardSortOrdersThePagedQueryAndKeepsAggregateTransfersTogether() = runBlocking {
        val viewModel = MyExpensesViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle())
        application.appComponent.inject(viewModel)
        val firstAccount = insertAccount("Alpha")
        val secondAccount = insertAccount("Zeta")
        val day = LocalDate.of(2026, 12, 10)
        val categoryZ = writeCategory("Zulu category")
        val categoryA = writeCategory("Alpha category")
        val small = repository.insertTransaction(firstAccount, -30, categoryId = categoryZ, comment = "Zulu", date = day.atStartOfDay()).id
        val large = repository.insertTransaction(secondAccount, 50, categoryId = categoryA, comment = "Alpha", date = day.plusDays(1).atStartOfDay()).id
        val pageAccount = PageAccount(id = 0, currencyUnit = currencyContext.homeCurrencyUnit,
            label = "Selected", grouping = Grouping.NONE, accountGrouping = AccountGrouping.NONE)
        viewModel.setDashboardAccounts(listOf(firstAccount, secondAccount))
        suspend fun ids(sort: MonthSort): List<Long> {
            val source = viewModel.buildTransactionPagingSource(pageAccount.withDashboardSort(sort))
            try {
                val result = source.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
                assertThat(result).isInstanceOf(PagingSource.LoadResult.Page::class.java)
                return (result as PagingSource.LoadResult.Page).data.map { it.id }
            } finally { source.invalidate() }
        }
        for (sort in MonthSort.entries.filter { it.byDate }) {
            val expected = if (sort.descending) listOf(large, small) else listOf(small, large)
            assertThat(ids(sort)).containsExactlyElementsIn(expected).inOrder()
        }
        assertThat(ids(MonthSort.AmountLargest)).containsExactly(large, small).inOrder()
        assertThat(ids(MonthSort.AmountSmallest)).containsExactly(small, large).inOrder()
        assertThat(ids(MonthSort.NameAscending)).containsExactly(large, small).inOrder()
        assertThat(ids(MonthSort.NameDescending)).containsExactly(small, large).inOrder()
        assertThat(ids(MonthSort.AccountAscending)).containsExactly(small, large).inOrder()
        assertThat(ids(MonthSort.AccountDescending)).containsExactly(large, small).inOrder()
        assertThat(ids(MonthSort.CategoryAscending)).containsExactly(large, small).inOrder()
        assertThat(ids(MonthSort.CategoryDescending)).containsExactly(small, large).inOrder()
        val third = repository.insertTransaction(firstAccount, 200, comment = "Beta", date = day.atTime(6, 0)).id
        val single = PageAccount(id = firstAccount, currencyUnit = currencyContext.homeCurrencyUnit, label = "Alpha")
        val singleSource = viewModel.buildTransactionPagingSource(single.withDashboardSort(MonthSort.AmountSmallest))
        val singlePage = singleSource.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
        assertThat(singlePage).isInstanceOf(PagingSource.LoadResult.Page::class.java)
        assertThat((singlePage as PagingSource.LoadResult.Page).data.map { it.id }).containsExactly(small, third).inOrder()
        singleSource.invalidate()
        repository.insertTransfer(firstAccount, secondAccount, -100, date = day.atTime(12, 0))
        for (sort in MonthSort.entries.filterNot { it.byDate }) {
            val expected = ids(sort)
            assertThat(expected).hasSize(4)
            val paged = viewModel.buildTransactionPagingSource(pageAccount.withDashboardSort(sort))
            try {
                val firstPage = paged.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 2, placeholdersEnabled = false))
                assertThat(firstPage).isInstanceOf(PagingSource.LoadResult.Page::class.java)
                val firstResult = firstPage as PagingSource.LoadResult.Page
                val all = firstResult.data.map { it.id }.toMutableList()
                var nextKey = firstResult.nextKey
                while (nextKey != null) {
                    val nextPage = paged.load(PagingSource.LoadParams.Append(key = nextKey, loadSize = 2, placeholdersEnabled = false))
                    assertThat(nextPage).isInstanceOf(PagingSource.LoadResult.Page::class.java)
                    val result = nextPage as PagingSource.LoadResult.Page
                    all.addAll(result.data.map { it.id })
                    nextKey = result.nextKey
                }
                assertThat(all).containsExactlyElementsIn(expected).inOrder()
            } finally { paged.invalidate() }
        }
    }

}
