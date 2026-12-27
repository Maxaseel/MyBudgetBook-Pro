package com.maxaseel.mybudgetpro.compose.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.LocalColors
import com.maxaseel.mybudgetpro.viewmodel.CalendarGroup
import com.maxaseel.mybudgetpro.viewmodel.overviewMonths
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@Composable
internal fun DashboardOverview(
    month: LocalDate,
    balanceGroups: List<CalendarGroup>,
    displayedGroups: List<CalendarGroup>,
    openingBalance: Long,
    locale: Locale,
    amountsVisible: Boolean,
    format: (Long) -> String,
    onMonth: (LocalDate) -> Unit,
    onHistory: () -> Unit,
    monthStart: Int = 1
) {
    val months = remember(month, balanceGroups, displayedGroups, openingBalance, monthStart) {
        overviewMonths(month, openingBalance, balanceGroups, displayedGroups, monthStart)
    }
    val numbers = remember(locale) {
        NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
    }
    val monthNumbers = remember(locale) {
        NumberFormat.getIntegerInstance(locale).apply {
            isGroupingUsed = false
            minimumIntegerDigits = 2
        }
    }
    val selected = YearMonth.from(month)
    val colors = LocalColors.current
    val neutral = MaterialTheme.colorScheme.surfaceVariant
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f)
    val selectedColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(months, key = { it.month.toString() }) { row ->
                val income = row.income.coerceAtLeast(0).toDouble()
                val expense = abs(row.expenses.toDouble())
                val scale = max(income, expense)
                val showBar = amountsVisible && scale > 0
                val expenseFraction = if (scale > 0) (expense / scale).toFloat().coerceIn(0f, 1f) else 0f
                val incomeFraction = if (scale > 0) (income / scale).toFloat().coerceIn(0f, 1f) else 0f
                val balanceLabel = stringResource(R.string.dashboard_current_balance) + ": " + format(row.balance)
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (row.month == selected) selectedColor else Color.Transparent)
                        .clickable { onMonth(row.month.atDay(1)) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        "${monthNumbers.format(row.month.monthValue)}/${numbers.format(row.month.year)}",
                        Modifier.widthIn(min = 54.dp).padding(top = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Column(Modifier.weight(1f)) {
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 22.dp).clip(RoundedCornerShape(50)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Canvas(Modifier.matchParentSize()) {
                                drawRect(if (showBar && income > 0) colors.income else neutral)
                                if (showBar && expense > 0) {
                                    drawRect(colors.expense, size = Size(size.width * expenseFraction, size.height))
                                }
                                for (quarter in 1..3) {
                                    val x = size.width * quarter / 4
                                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                                }
                                if (showBar && expense > income && income > 0) {
                                    val x = size.width * incomeFraction
                                    drawLine(Color.Yellow, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                                }
                            }
                            Text(
                                balanceLabel,
                                Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = if (showBar) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(Modifier.padding(start = 4.dp, top = 2.dp)) {
                            Text(
                                format(row.cashFlow),
                                color = if (!amountsVisible || row.cashFlow == 0L) MaterialTheme.colorScheme.onSurface
                                    else if (row.cashFlow < 0) colors.expense else colors.income,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                " (${format(row.income)} / ${format(row.expenses)})",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                HorizontalDivider()
            }
            item {
                TextButton(onClick = onHistory) { Text(stringResource(R.string.menu_history)) }
            }
        }
    }
}
