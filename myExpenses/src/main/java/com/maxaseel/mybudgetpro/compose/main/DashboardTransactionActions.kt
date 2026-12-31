package com.maxaseel.mybudgetpro.compose.main

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Subject
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.OverFlowMenu
import com.maxaseel.mybudgetpro.compose.TestTags
import com.maxaseel.mybudgetpro.compose.transactions.SelectionAction
import com.maxaseel.mybudgetpro.compose.transactions.canEditComment
import com.maxaseel.mybudgetpro.compose.transactions.dashboardSelectionMenu
import com.maxaseel.mybudgetpro.viewmodel.DashboardEntry
import com.maxaseel.mybudgetpro.viewmodel.MyExpensesViewModel
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import timber.log.Timber

internal class DashboardTransactionActions(
    private val canSelect: Boolean,
    val selected: List<MyExpensesViewModel.SelectionInfo>,
    val pending: Boolean,
    val entries: List<DashboardEntry>,
    val accounts: Map<Long, FullAccount>,
    val messages: SnackbarHostState,
    val clear: () -> Unit,
    val toggle: (DashboardEntry) -> Unit,
    val selectAll: () -> Unit
) {
    private val selectedIds = selected.mapTo(hashSetOf()) { it.id }
    val isActive get() = pending || selected.isNotEmpty()
    val total get() = entries.asSequence().filter(::isSelected).sumOf { it.amount }
    val title get() = selected.singleOrNull()?.let { item ->
        item.title ?: entries.firstOrNull { it.detailTransactionId == item.id }?.title
    }

    fun isSelected(entry: DashboardEntry) = entry.detailTransactionId in selectedIds

    fun Modifier.transactionSelection(entry: DashboardEntry, onOpen: () -> Unit): Modifier =
        semantics { selected = isSelected(entry) }.combinedClickable(
            onClick = { if (isActive) toggle(entry) else onOpen() },
            onLongClick = if (canSelect) ({ toggle(entry) }) else null
        )
}

@Composable
internal fun rememberDashboardTransactionActions(
    viewModel: MyExpensesViewModel?,
    entries: List<DashboardEntry>,
    accounts: List<FullAccount>
): DashboardTransactionActions {
    val scope = rememberCoroutineScope()
    val messages = remember { SnackbarHostState() }
    val failed = stringResource(R.string.selection_update_failed)
    val accountMap = remember(accounts) { accounts.associateBy { it.id } }
    val pageAccounts = remember(accountMap) { accountMap.mapValues { it.value.toPageAccount } }
    val ids = remember(entries) { entries.mapTo(hashSetOf()) { it.detailTransactionId } }
    val currentIds by rememberUpdatedState(ids)
    val selected = viewModel?.selectionState?.value.orEmpty().filter { it.id in ids }
    var request by remember(viewModel) { mutableStateOf<Job?>(null) }

    fun clear() {
        request?.cancel()
        request = null
        viewModel?.clearSelection()
    }

    DisposableEffect(viewModel) {
        onDispose { clear() }
    }

    LaunchedEffect(viewModel, ids) {
        viewModel?.let { model ->
            val retained = model.selectionState.value.filter { it.id in ids }
            if (retained != model.selectionState.value) model.selectionState.value = retained
        }
    }

    fun load(rows: List<DashboardEntry>, replace: Boolean) {
        if (viewModel == null || request != null || rows.isEmpty()) return
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val loaded = runCatching { viewModel.loadDashboardSelection(rows, pageAccounts) }
                    .getOrElse { error ->
                        ensureActive()
                        Timber.e(error, "Unable to load dashboard transaction selection")
                        launch { messages.showSnackbar(failed) }
                        return@launch
                    }
                if (currentIds == ids) {
                    val previous = if (replace) emptyList() else viewModel.selectionState.value
                    viewModel.selectionState.value = (previous + loaded).distinctBy { it.id }
                }
            } finally {
                if (request == coroutineContext[Job]) request = null
            }
        }
        request = job
        job.start()
    }

    return DashboardTransactionActions(
        viewModel != null,
        selected,
        request != null,
        entries,
        accountMap,
        messages,
        clear = ::clear,
        toggle = { row ->
            viewModel?.takeIf { request == null }?.toggleDashboardRow(row) {
                load(listOf(row), replace = false)
            }
        },
        selectAll = { load(entries, replace = true) }
    )
}

private fun MyExpensesViewModel.toggleDashboardRow(row: DashboardEntry, onAdd: () -> Unit) {
    val remaining = selectionState.value.filterNot { it.id == row.detailTransactionId }
    if (remaining.size == selectionState.value.size) {
        onAdd()
    } else {
        selectionState.value = remaining
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardSelectionBar(
    selection: DashboardTransactionActions,
    format: (Long) -> String,
    onAction: (SelectionAction) -> Unit
) {
    val items = selection.selected
    val accountIds = items.map { it.accountId }.distinct()
    val firstAccount = selection.accounts[accountIds.first()] ?: return
    val account = if (accountIds.size == 1) firstAccount else firstAccount.copy(id = 0L)
    fun dispatch(action: SelectionAction) {
        if (action == SelectionAction.SelectAll) selection.selectAll() else onAction(action)
    }

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        navigationIcon = {
            IconButton(onClick = selection.clear) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.menu_close))
            }
        },
        title = {
            Column(Modifier.testTag(TestTags.CAB)) {
                Text(
                    if (items.size == 1) {
                        selection.title ?: stringResource(R.string.selection_one)
                    } else {
                        stringResource(R.string.selection_count, items.size)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    format(selection.total),
                    maxLines = 1,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        actions = {
            if (items.size == 1) {
                DashboardActionIcon(Icons.Default.ContentCopy, R.string.menu_clone_transaction) {
                    dispatch(SelectionAction.Clone)
                }
                DashboardActionIcon(
                    Icons.Default.ContentPaste,
                    R.string.menu_create_template_from_transaction
                ) { dispatch(SelectionAction.CreateTemplate) }
            } else {
                if (items.none { it.isTransfer || it.isPortfolio }) {
                    DashboardActionIcon(Icons.Default.Subject, R.string.selection_new_title) {
                        dispatch(SelectionAction.RemapPayee)
                    }
                }
                if (items.canEditComment()) {
                    DashboardActionIcon(Icons.Default.Comment, R.string.selection_new_comment) {
                        dispatch(SelectionAction.EditComment)
                    }
                }
            }
            OverFlowMenu(
                menu = dashboardSelectionMenu(
                    items,
                    account,
                    selection.accounts.size,
                    { false },
                    ::dispatch,
                    includeAdvanced = false,
                    allowMixedAmounts = true
                )
            )
        }
    )
}

@Composable
private fun DashboardActionIcon(icon: ImageVector, label: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(icon, stringResource(label), Modifier.size(20.dp))
    }
}
