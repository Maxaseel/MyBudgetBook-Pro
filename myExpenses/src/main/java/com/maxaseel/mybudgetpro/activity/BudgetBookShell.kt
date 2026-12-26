package com.maxaseel.mybudgetpro.activity

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHorizontal
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.setContent

class BudgetBookShellActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BudgetBookShell()
        }
    }
}

@Composable
fun BudgetBookShell() {
    var showViewOptions by remember { mutableStateOf(false) }
    var showSortBy by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            onOpenSideMenu = {},
            onViewOptions = { showViewOptions = true },
            onSortBy = { showSortBy = true },
            onGroupBy = {},
            onSearch = {}
        )
        TabStrip()
        PeriodBar()
        TransactionsList()
        BottomSummary()
        FloatingActionButton(onClick = {}) {
            Icon(Icons.Filled.Add, contentDescription = "New")
        }
    }
    if (showViewOptions) ViewOptionsDialog(onDismiss = { showViewOptions = false })
    if (showSortBy) SortBySheet(onDismiss = { showSortBy = false })
}

@Composable
fun TopBar(
    onOpenSideMenu: () -> Unit,
    onViewOptions: () -> Unit,
    onSortBy: () -> Unit,
    onGroupBy: () -> Unit,
    onSearch: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onOpenSideMenu) {
            Icon(Icons.Filled.Menu, contentDescription = "Open side menu")
        }
        Text("My Budget Book Pro", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = onViewOptions) {
            Icon(Icons.Filled.MoreHorizontal, contentDescription = "View options")
        }
        IconButton(onClick = onSortBy) {
            Icon(Icons.Filled.Sort, contentDescription = "Sort by")
        }
        IconButton(onClick = onGroupBy) {
            Icon(Icons.Filled.Group, contentDescription = "Group by")
        }
        IconButton(onClick = onSearch) {
            Icon(Icons.Filled.Search, contentDescription = "Search")
        }
    }
}

@Composable
fun TabStrip() {
    val tabs = listOf("HOME", "TRANSACTIONS", "OVERVIEW", "STATISTICS", "DIAGRAM", "CALENDAR", "BUDGETS", "SAVINGS GOALS")
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp)
    ) {
        items(tabs) { tab ->
            Text(tab, modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
fun PeriodBar() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = {}) { Text("Previous month") }
        Text("ديسمبر")
        Text("2026")
        TextButton(onClick = {}) { Text("Filter") }
        TextButton(onClick = {}) { Text("Next month") }
    }
}

@Composable
fun BottomSummary() {
    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
        Text("١.١٠٢.٧.٠.٠")
        Text("Remaining budget: ٠")
        Text("Cash Flow")
        Text("٢.٧٦٥.٧.٠.٠")
        Text("Current balance")
        Text("٢.٧٦.٥.٧.٠.٠")
    }
}

data class DayGroup(
    val day: String,
    val weekday: String,
    val monthYear: String,
    val dailyTotal: String
)

@Composable
fun TransactionsList() {
    val days = listOf(
        DayGroup("01", "الثلاثاء", "ديسمبر 2026", "-١٩٧.٠٠.٠"),
        DayGroup("02", "الأربعاء", "ديسمبر 2026", "-٧٠.٠٠.٠")
    )
    if (days.isEmpty()) {
        Text("There is no data available")
    } else {
        LazyColumn {
            items(days) { d ->
                item {
                    Text("${d.day} ${d.weekday}, ${d.monthYear} — total: ${d.dailyTotal}")
                }
            }
        }
    }
}

@Composable
fun ViewOptionsDialog(onDismiss: () -> Unit) {
    Dialog(onDismiss = onDismiss) {
        Column(modifier = Modifier.width(280.dp)) {
            Text("View options")
            Text("Daily balance")
            Text("Hide future transactions")
            Text("Consider budgets in balance")
            Text("Use up budgets completely")
            Text("Ignore transfers")
            Button(onClick = onDismiss) { Text("OK") }
        }
    }
}

@Composable
fun SortBySheet(onDismiss: () -> Unit) {
    Dialog(onDismiss = onDismiss) {
        Column(modifier = Modifier.width(280.dp)) {
            Text("Sort by")
            Text("Date (most recent)")
            Text("Date (oldest)")
            Text("Amount (greatest)")
            Text("Amount (smallest)")
            Text("Title (A-Z)")
            Text("Title (Z-A)")
            Text("Category (A-Z)")
            Text("Category (Z-A)")
            Text("Account (A-Z)")
            Text("Account (Z-A)")
            Text("Daily balance")
            Text("Cash flow")
            Text("Remaining budget")
            Text("Current balance")
            Text("Upcoming recurring")
            Text("Ignore transfers")
            Text("Show comment")
            Text("Show account balance")
            Button(onClick = onDismiss) { Text("Cancel") }
        }
    }
}
