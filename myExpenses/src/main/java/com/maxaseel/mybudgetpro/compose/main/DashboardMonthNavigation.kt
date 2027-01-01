package com.maxaseel.mybudgetpro.compose.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.maxaseel.mybudgetpro.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun DashboardMonthNavigation(
    month: LocalDate,
    locale: Locale,
    onMonthChange: (LocalDate) -> Unit,
    onPeriodPicker: () -> Unit,
    onFilter: () -> Unit
) {
    val reverse = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { onMonthChange(month.plusMonths(if (reverse) 1 else -1)) }) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                stringResource(if (reverse) R.string.dashboard_next_month else R.string.dashboard_previous_month),
                Modifier.size(20.dp)
            )
        }
        OutlinedButton(
            onClick = onPeriodPicker,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            Text(month.format(DateTimeFormatter.ofPattern("LLLL", locale)))
        }
        OutlinedButton(onClick = onPeriodPicker,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
            Text(month.format(DateTimeFormatter.ofPattern("uuuu", locale)))
        }
        IconButton(onClick = onFilter) {
            Icon(Icons.Default.FilterAlt, stringResource(R.string.filter), Modifier.size(20.dp))
        }
        IconButton(onClick = { onMonthChange(month.plusMonths(if (reverse) -1 else 1)) }) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                stringResource(if (reverse) R.string.dashboard_previous_month else R.string.dashboard_next_month),
                Modifier.size(20.dp)
            )
        }
    }
}
