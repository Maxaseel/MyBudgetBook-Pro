package com.maxaseel.mybudgetpro.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.paging.PagingSource
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.provider.filter.AndCriterion
import com.maxaseel.mybudgetpro.provider.filter.CommentCriterion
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

}
