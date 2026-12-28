package com.maxaseel.mybudgetpro.compose.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maxaseel.mybudgetpro.R

internal val DashboardAddButtonDiameter = 56.dp
internal val DashboardAddButtonOverlap = DashboardAddButtonDiameter / 2

@Composable
internal fun DashboardTransactionFooter(
    enabled: Boolean,
    onAdd: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = DashboardAddButtonOverlap),
            tonalElevation = 3.dp
        ) {
            androidx.compose.foundation.layout.Column {
                HorizontalDivider()
                content()
            }
        }
        val circleColor = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            Color(0xFFEFF2F3).copy(alpha = 0.7f)
        } else {
            Color(0xFFB0B3B5)
        }
        Surface(
            onClick = onAdd,
            enabled = enabled,
            modifier = Modifier.align(Alignment.TopCenter).size(DashboardAddButtonDiameter),
            shape = CircleShape,
            color = if (enabled) circleColor else circleColor.copy(alpha = 0.4f),
            contentColor = Color.Black
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Add, stringResource(R.string.menu_create_transaction), Modifier.size(24.dp))
            }
        }
    }
}
