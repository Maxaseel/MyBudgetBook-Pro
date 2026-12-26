package com.maxaseel.mybudgetpro.compose.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.LocalColors
import com.maxaseel.mybudgetpro.viewmodel.CalendarDay
import com.maxaseel.mybudgetpro.viewmodel.CalendarGroup
import com.maxaseel.mybudgetpro.viewmodel.calendarDays
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun DashboardCalendar(
    month: LocalDate,
    groups: List<CalendarGroup>,
    openingBalance: Long,
    locale: Locale,
    format: (Long) -> String
) {
    val days = remember(month, openingBalance, groups) { calendarDays(month, openingBalance, groups) }
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false } }
    val today = LocalDate.now()
    var selected by remember(month) { mutableStateOf<CalendarDay?>(null) }
    val incomeColor = LocalColors.current.income
    val expenseColor = LocalColors.current.expense
    val outline = MaterialTheme.colorScheme.outlineVariant

    Column(Modifier.fillMaxSize().padding(vertical = 4.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth()) {
                days.take(7).forEach { day ->
                    Text(
                        day.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale),
                        Modifier.weight(1f).padding(vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            days.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        val inMonth = day.date.month == month.month && day.date.year == month.year
                        val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = .45f)
                        val foreground = if (inMonth) MaterialTheme.colorScheme.onSurface else muted
                        Column(
                            Modifier.weight(1f).height(88.dp).border(.5.dp, outline)
                                .clickable { selected = day }.padding(horizontal = 2.dp, vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = if (day.date == today) Modifier.background(
                                    MaterialTheme.colorScheme.onSurface, CircleShape
                                ).padding(horizontal = 6.dp, vertical = 1.dp) else Modifier,
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    numbers.format(day.date.dayOfMonth),
                                    color = if (day.date == today) MaterialTheme.colorScheme.surface else foreground,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                                if (day.income != 0L) CalendarAmount(format(day.income), if (inMonth) incomeColor else muted)
                                if (day.expenses != 0L) CalendarAmount(format(day.expenses), if (inMonth) expenseColor else muted)
                                if (day.income != 0L && day.expenses != 0L) {
                                    CalendarAmount(format(day.cashFlow), if (inMonth) amountColor(day.cashFlow, incomeColor, expenseColor) else muted)
                                }
                                CalendarAmount(format(day.balance), if (inMonth) amountColor(day.balance, incomeColor, expenseColor) else muted)
                            }
                        }
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            CalendarLegend(R.string.income, incomeColor)
            CalendarLegend(R.string.expense, expenseColor)
            CalendarLegend(R.string.dashboard_cash_flow, MaterialTheme.colorScheme.onSurface)
            CalendarLegend(R.string.dashboard_current_balance, MaterialTheme.colorScheme.onSurface)
        }
    }

    selected?.let { day ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(day.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM uuuu", locale))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalendarDetail(R.string.income, format(day.income), incomeColor)
                    CalendarDetail(R.string.expense, format(day.expenses), expenseColor)
                    CalendarDetail(R.string.dashboard_cash_flow, format(day.cashFlow), amountColor(day.cashFlow, incomeColor, expenseColor))
                    CalendarDetail(R.string.dashboard_current_balance, format(day.balance), amountColor(day.balance, incomeColor, expenseColor))
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text(stringResource(android.R.string.ok)) } }
        )
    }
}

private fun amountColor(amount: Long, income: Color, expense: Color) = if (amount < 0) expense else income

@Composable
private fun CalendarAmount(value: String, color: Color) {
    BasicText(
        text = value,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelSmall.copy(color = color, textAlign = TextAlign.End),
        maxLines = 1,
        overflow = TextOverflow.Clip,
        autoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = 10.sp, stepSize = .5.sp)
    )
}

@Composable
private fun CalendarLegend(label: Int, color: Color) {
    Text("• ${stringResource(label)}", color = color, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun CalendarDetail(label: Int, value: String, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(label))
        Text(value, color = color)
    }
}
