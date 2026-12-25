package com.maxaseel.mybudgetpro.compose.accounts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.CheckableMenuEntry
import com.maxaseel.mybudgetpro.compose.MenuEntry
import com.maxaseel.mybudgetpro.compose.SubMenuEntry
import com.maxaseel.mybudgetpro.compose.TooltipIconMenu
import com.maxaseel.mybudgetpro.compose.UiText
import com.maxaseel.mybudgetpro.compose.main.AppEvent
import com.maxaseel.mybudgetpro.compose.main.AppEventHandler
import com.maxaseel.mybudgetpro.model.AccountGrouping

@Composable
fun ViewOptionsMenu(
    activeGrouping: AccountGrouping<*>,
    onGroupingChange: (AccountGrouping<*>) -> Unit,
    onSort: () -> Unit
) {
    val groupingOptions = remember { AccountGrouping.ALL_VALUES }

    TooltipIconMenu(
        imageVector = Icons.Default.Tune,
        tooltip = stringResource(R.string.options),
        menu = listOfNotNull(
            SubMenuEntry(
                label = R.string.menu_grouping,
                subMenu = groupingOptions.map { option ->
                    CheckableMenuEntry(
                        label = UiText.StringResource(option.title),
                        isChecked = activeGrouping == option,
                        command = "CHANGE_GROUPING",
                        isRadio = true
                    ) { onGroupingChange(option) }
                },
                icon = Icons.Default.DateRange
            ),
            MenuEntry(
                label = R.string.display_options_sort_list_by,
                icon = Icons.Default.SortByAlpha,
                command = "SORT",
                action = onSort
            )
        )
    )
}

@Composable
fun ManageEntitiesMenu(
    onEvent: AppEventHandler,
    showInactiveTooltip: Boolean = false,
    onDismissInactiveTooltip: () -> Unit = {}
) {
    TooltipIconMenu(
        tooltip = stringResource(R.string.data),
        imageVector = Icons.Default.DataObject,
        menu = listOf(
            MenuEntry(label = UiText.StringResource(R.string.menu_account_types)) {
                onEvent(AppEvent.MenuItemClicked(R.id.MANAGE_ACCOUNT_TYPES_COMMAND))
            },
            MenuEntry(label = UiText.StringResource(R.string.menu_account_flags)) {
                onEvent(AppEvent.MenuItemClicked(R.id.ACCOUNT_FLAGS_COMMAND))
            },
            MenuEntry(label = UiText.StringResource(R.string.asset_type_fiat_plural)) {
                onEvent(AppEvent.MenuItemClicked(R.id.CURRENCIES_COMMAND))
            }
        ),
        showRichTooltip = showInactiveTooltip,
        richTooltipText = stringResource(
            R.string.inactive_accounts_tooltip_text,
            stringResource(R.string.data),
            stringResource(R.string.menu_account_flags)
        ),
        richTooltipActionText = stringResource(R.string.menu_account_flags),
        onActionRichTooltip = {
            onEvent(AppEvent.MenuItemClicked(R.id.ACCOUNT_FLAGS_COMMAND))
        },
        onDismissRichTooltip = onDismissInactiveTooltip
    )
}
