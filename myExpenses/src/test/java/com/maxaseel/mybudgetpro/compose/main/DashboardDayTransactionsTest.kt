package com.maxaseel.mybudgetpro.compose.main

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.SavedStateHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.TestTags
import com.maxaseel.mybudgetpro.compose.transactions.SelectionAction
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE
import com.maxaseel.mybudgetpro.viewmodel.CalendarGroup
import com.maxaseel.mybudgetpro.viewmodel.CalendarDay
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.MyExpensesViewModel
import com.maxaseel.mybudgetpro.viewmodel.calendarDay
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import java.time.LocalDate
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardDayTransactionsTest : BaseTestWithRepository() {
    @get:Rule val compose = createComposeRule()

    @Test fun calendarTapSelectsTheActualDay() {
        var selected: LocalDate? = null
        compose.setContent {
            MaterialTheme {
                DashboardCalendar(LocalDate.of(2026, 12, 1), emptyList(), 0, Locale.US, { it.toString() }) {
                    selected = it
                }
            }
        }
        compose.onNodeWithText("23").performClick()
        compose.runOnIdle { assertThat(selected).isEqualTo(LocalDate.of(2026, 12, 23)) }
    }

    @Test fun detailsNavigateDaysAndOpenOrAddOnTheSelectedDate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val day = LocalDate.of(2026, 12, 31)
        val viewModel = MyExpensesViewModel(application, SavedStateHandle())
        application.appComponent.inject(viewModel)
        val accountId = insertAccount("Cash", currency = CurrencyUnit.DebugInstance.code)
        val lunchId = repository.insertTransaction(accountId = accountId, amount = -100).id
        val salaryId = repository.insertTransaction(accountId = accountId, amount = 250).id
        val entries = listOf(
            DashboardEntry(day, -100, "Food", "Lunch", false, false, lunchId, accountId, comment = "Note"),
            DashboardEntry(day.plusDays(1), 250, "Pay", "Salary", false, false, salaryId, accountId)
        )
        val groups = listOf(CalendarGroup(day.minusDays(1), 300, 0, 20),
            CalendarGroup(day, 0, -100, 0), CalendarGroup(day.plusDays(1), 250, 0, 0))
        val accounts = listOf(FullAccount(id = accountId, label = "Cash", currencyUnit = CurrencyUnit.DebugInstance, type = AccountType.CASH))
        var selected by mutableStateOf(day)
        var opened = 0L
        var deleted = 0L
        var added: LocalDate? = null
        compose.setContent {
            MaterialTheme {
                DashboardDayTransactions(calendarDay(selected, 50, groups), Result.success(entries), accounts,
                    false, Locale.US, { it.toString() }, { selected = it }, {}, {},
                    { opened = it.transactionId }, { added = it }, viewModel,
                    onSelectionAction = { action ->
                        if (action == SelectionAction.Delete) {
                            deleted = viewModel.selectionState.value.single().id
                            viewModel.clearSelection()
                        }
                    })
            }
        }
        compose.onNodeWithText("Lunch").assertIsDisplayed().performClick()
        compose.onNodeWithText("Lunch").performTouchInput { longClick() }
        compose.waitUntil(5_000) { viewModel.selectionState.value.size == 1 }
        compose.onNodeWithTag(TestTags.OVERFLOW_MENU).performClick()
        compose.onNodeWithText(context.getString(R.string.menu_delete)).performClick()
        compose.onNodeWithText("Food (Cash), Note").assertIsDisplayed()
        compose.onNodeWithText("Salary").assertDoesNotExist()
        compose.onNodeWithTag("day_expenses").assertTextEquals("-100")
        compose.onNodeWithTag("day_balance").assertTextEquals("270")
        compose.onNodeWithContentDescription(context.getString(R.string.dashboard_next_day)).performClick()
        compose.onNodeWithText("Salary").assertIsDisplayed()
        compose.onNodeWithText("Lunch").assertDoesNotExist()
        compose.onNodeWithTag("day_balance").assertTextEquals("520")
        compose.onNodeWithContentDescription(context.getString(R.string.menu_create_transaction)).performClick()
        compose.runOnIdle { assertThat(opened).isEqualTo(lunchId); assertThat(deleted).isEqualTo(lunchId); assertThat(added).isEqualTo(day.plusDays(1)) }
        compose.onNodeWithContentDescription(context.getString(R.string.dashboard_previous_day)).performClick()
        compose.onNodeWithText("Lunch").assertIsDisplayed()
    }

    @Test fun splitParentsAndTransfersAreShownOnceWithoutLosingExternalTransfers() {
        val day = LocalDate.of(2026, 12, 3)
        val split = DashboardEntry(day, -100, null, "Split", false, true, 1, 10)
        val part = DashboardEntry(day, -100, "Food", null, true, false, 2, 10, parentId = 1)
        val outgoing = DashboardEntry(day, -40, null, "Transfer", false, false, 3, 10,
            isTransfer = true, transferPeerId = 4)
        val incoming = DashboardEntry(day, 40, null, "Transfer", false, false, 4, 11,
            isTransfer = true, transferPeerId = 3)
        val external = DashboardEntry(day, -25, null, "External", false, false, 5, 10,
            isTransfer = true, transferPeerId = 6)
        val archived = DashboardEntry(day, -2, null, "Archive", false, false, 7, 10, status = STATUS_ARCHIVE)
        val rows = dayTransactionRows(listOf(split, part, outgoing, incoming, external, archived), day, true)
        assertThat(rows.map { it.transactionId }).containsExactly(1L, 3L, 5L).inOrder()
        assertThat(rows[1].amount).isEqualTo(0)
        assertThat(rows[2].amount).isEqualTo(-25)
        assertThat(dayTransactionRows(listOf(outgoing), day, false).single().amount).isEqualTo(-40)
    }

    @Test fun loadingErrorCanBeRetriedAndEmptyDayIsVisible() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var result by mutableStateOf<Result<List<DashboardEntry>>?>(null)
        var retries = 0
        compose.setContent {
            MaterialTheme {
                DashboardDayTransactions(CalendarDay(LocalDate.of(2026, 12, 1), 0, 0, 0), result,
                    emptyList(), false, Locale.US, { it.toString() }, {}, {}, { retries++ }, {}, {})
            }
        }
        compose.onNodeWithTag("calendar_day_detail").assertIsDisplayed()
        compose.runOnIdle { result = Result.failure(IllegalStateException("offline")) }
        compose.onNodeWithText(context.getString(R.string.dashboard_day_error)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.dashboard_calendar_retry)).performClick()
        compose.runOnIdle { assertThat(retries).isEqualTo(1); result = Result.success(emptyList()) }
        compose.onNodeWithText(context.getString(R.string.dashboard_empty)).assertIsDisplayed()
    }
}
