package com.maxaseel.mybudgetpro.viewmodel

import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Test

class DashboardCalendarTest {
    @Test
    fun overviewCarriesPreviousHistoryAndTransfersIntoFutureMonths() {
        val december = LocalDate.of(2026, 12, 1)
        val groups = listOf(
            CalendarGroup(LocalDate.of(2026, 8, 31), 500, -100, 25),
            CalendarGroup(LocalDate.of(2026, 11, 29), 200, -50, -25),
            CalendarGroup(december, 300, -450, 75),
            CalendarGroup(december.plusDays(2), 50, -25, 0),
            CalendarGroup(LocalDate.of(2027, 2, 1), 0, 0, -100)
        )
        val rows = overviewMonths(december, 1000, groups)
        assertThat(rows).hasSize(12)
        assertThat(rows.first()).isEqualTo(OverviewMonth(YearMonth.of(2026, 9), 0, 0, 1425))
        assertThat(rows[2]).isEqualTo(OverviewMonth(YearMonth.of(2026, 11), 200, -50, 1550))
        assertThat(rows[3]).isEqualTo(OverviewMonth(YearMonth.of(2026, 12), 350, -475, 1500))
        assertThat(rows[3].cashFlow).isEqualTo(-125)
        assertThat(rows[4]).isEqualTo(OverviewMonth(YearMonth.of(2027, 1), 0, 0, 1500))
        assertThat(rows[5].balance).isEqualTo(1400)
        assertThat(rows.last().month).isEqualTo(YearMonth.of(2027, 8))
        assertThat(rows.last().balance).isEqualTo(1400)
    }

    @Test
    fun overviewShowsFilteredCashFlowWithoutChangingActualBalance() {
        val month = LocalDate.of(2026, 12, 1)
        val all = listOf(CalendarGroup(month, 500, -300, -50))
        val filtered = listOf(CalendarGroup(month, 0, -300, 0))
        val december = overviewMonths(month, 1000, all, filtered)[3]
        assertThat(december).isEqualTo(OverviewMonth(YearMonth.of(2026, 12), 0, -300, 1150))
        assertThat(december.cashFlow).isEqualTo(-300)
    }

    @Test
    fun calendarCarriesBalancesAcrossMonthBoundariesAndTransfers() {
        val month = LocalDate.of(2026, 12, 1)
        val groups = listOf(
            CalendarGroup(LocalDate.of(2026, 11, 29), 500, -100, 0),
            CalendarGroup(LocalDate.of(2026, 12, 1), 250, -80, -20),
            CalendarGroup(LocalDate.of(2026, 12, 3), 0, 0, 100),
            CalendarGroup(LocalDate.of(2027, 1, 1), 0, -75, 0),
            CalendarGroup(LocalDate.of(2027, 1, 11), 900, 0, 0)
        )
        val days = calendarDays(month, 1000, groups)

        assertThat(days).hasSize(42)
        assertThat(days.first()).isEqualTo(CalendarDay(LocalDate.of(2026, 11, 30), 0, 0, 1400))
        assertThat(days[1]).isEqualTo(CalendarDay(month, 250, -80, 1550))
        assertThat(days[1].cashFlow).isEqualTo(170)
        assertThat(days[3]).isEqualTo(CalendarDay(month.plusDays(2), 0, 0, 1650))
        assertThat(days.single { it.date == LocalDate.of(2027, 1, 1) }.balance).isEqualTo(1575)
        assertThat(days.last().date).isEqualTo(LocalDate.of(2027, 1, 10))
        assertThat(days.last().balance).isEqualTo(1575)
    }

    @Test
    fun calendarIncludesLeapDayAndUsesMondayAsFirstColumn() {
        val days = calendarDays(LocalDate.of(2024, 2, 1), 0, emptyList())
        assertThat(days.first().date).isEqualTo(LocalDate.of(2024, 1, 29))
        assertThat(days.map { it.date }).contains(LocalDate.of(2024, 2, 29))
        assertThat(days.last().date).isEqualTo(LocalDate.of(2024, 3, 10))
    }
    @Test
    fun selectedPortfolioAndChildDoNotDoubleCountBalance() {
        val parent = FullAccount(id = 1, label = "Portfolio", currencyUnit = CurrencyUnit.DebugInstance,
            type = AccountType.BANK, equivalentCurrentBalance = 1000, equivalentChildrenValuation = 500)
        val child = FullAccount(id = 2, label = "Cash", currencyUnit = CurrencyUnit.DebugInstance,
            type = AccountType.CASH, parentId = 1, equivalentCurrentBalance = 500)
        val other = FullAccount(id = 3, label = "Other", currencyUnit = CurrencyUnit.DebugInstance,
            type = AccountType.BANK, equivalentCurrentBalance = 300)
        assertThat(listOf(parent, child, other).dashboardCombinedBalance(true)).isEqualTo(1800)
        assertThat(listOf(child, other).dashboardCombinedBalance(true)).isEqualTo(800)
    }

}
