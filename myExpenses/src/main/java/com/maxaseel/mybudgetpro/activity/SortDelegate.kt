package com.maxaseel.mybudgetpro.activity

import android.view.Menu
import android.view.MenuItem
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.sort.Sort
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.enumValueOrNull

class SortDelegate(
    val defaultSortOrder: Sort,
    val prefKey: PrefKey,
    val options: Array<Sort>,
    val prefHandler: PrefHandler
) {
    val collate = prefHandler.collate

    fun onPrepareOptionsMenu(menu: Menu) {
        menu.findItem(R.id.SORT_COMMAND)?.subMenu?.findItem(currentSortOrder.commandId)?.isChecked =
            true
    }

    fun onOptionsItemSelected(item: MenuItem) = Sort.fromCommandId(item.itemId)
        ?.takeIf { options.contains(it) }
        ?.let {
            if (!item.isChecked) {
                prefHandler.putString(prefKey, it.name)
            }
            true
        } == true

    val currentSortOrder: Sort
        get() = enumValueOrNull<Sort>(
            prefHandler.requireString(
                prefKey,
                defaultSortOrder.name
            )
        )?.takeIf {
            options.contains(it)
        } ?: defaultSortOrder
}
