package com.maxaseel.mybudgetpro.compose.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import java.time.LocalDate
import java.util.Locale
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardStatisticsTest {
    private val today = LocalDate.of(2026, 12, 15)
    private val rows = listOf(
        entry(today, 100),
        entry(today, -30, transfer = true),
        entry(today.plusDays(1), -20),
        entry(today.plusDays(1), 30, transfer = true),
        entry(today.plusDays(1), -20, part = true)
    )

    private fun entry(date: LocalDate, value: Long, transfer: Boolean = false, part: Boolean = false) =
        DashboardEntry(date, value, "Category", null, part, false, accountId = 7L, isTransfer = transfer)

    private fun state(vararg values: Pair<DashboardViewOption, Boolean>) = StatisticsState(
        DashboardViewOption.entries.associateWith { it.default } + values,
        StatisticsGroup.Categories, StatisticsSort.Amount
    )

    @Test fun visibilityAndTransfersDoNotRemoveMovementsFromTheBalance() {
        val end = today.plusDays(4)
        val initial = StatisticsAmounts(rows, today, end, today, state())
        val filtered = StatisticsAmounts(rows, today, end, today, state(
            DashboardViewOption.HideFuture to true, DashboardViewOption.IgnoreTransfers to true
        ))
        assertThat(initial.totals.expenses).isEqualTo(-20L)
        assertThat(filtered.totals).isEqualTo(initial.totals)
        assertThat(filtered.visibleCategories.map { it.date }).containsExactly(today)
        assertThat(filtered.cashFlow).isEqualTo(80L)
        assertThat(filtered.balanceDelta()).isEqualTo(10L)
        assertThat(filtered.balanceDelta(7L)).isEqualTo(10L)
        val postedOnly = StatisticsAmounts(rows, today, end, today,
            state(DashboardViewOption.DailyBalance to false))
        assertThat(postedOnly.cashFlow).isEqualTo(70L)
        assertThat(postedOnly.balanceDelta()).isEqualTo(0L)
        val prior = StatisticsAmounts(rows, today.minusDays(2), today.minusDays(1), today, state())
        assertThat(prior.balanceDelta()).isEqualTo(-70L)
    }

    @Test fun budgetsOrderAndPreferencesKeepTheirSeparateMeanings() {
        assertThat(statisticsBudgetAdjustment(listOf(50L, -20L), true)).isEqualTo(30L)
        assertThat(statisticsBudgetAdjustment(listOf(50L, -20L), false)).isEqualTo(50L)
        val pairs = listOf("Zulu" to -100L, "Alpha" to 5L)
        assertThat(StatisticsSort.Amount.order(pairs, Locale.US, { it.first }, { it.second }))
            .containsExactlyElementsIn(pairs).inOrder()
        assertThat(StatisticsSort.Name.order(pairs, Locale.US, { it.first }, { it.second }))
            .containsExactlyElementsIn(pairs.reversed()).inOrder()
        val prefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("stats-test", Context.MODE_PRIVATE)
        val choice = state(DashboardViewOption.IgnoreTransfers to true)
            .copy(group = StatisticsGroup.Balance, sort = StatisticsSort.Name)
        choice.save(prefs)
        assertThat(StatisticsState.read(prefs)).isEqualTo(choice)
        assertThat(prefs.contains(DashboardViewOption.IgnoreTransfers.key)).isFalse()
    }
}
