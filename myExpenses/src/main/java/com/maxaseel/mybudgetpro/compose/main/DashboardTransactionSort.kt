package com.maxaseel.mybudgetpro.compose.main

import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model.sort.SortDirection
import com.maxaseel.mybudgetpro.provider.CTE_SEARCH
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNT_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_PATH
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_PEER
import com.maxaseel.mybudgetpro.provider.VIEW_EXTENDED
import com.maxaseel.mybudgetpro.viewmodel.data.PageAccount

/** Applies a dashboard sort to the existing paged query without changing account preferences. */
internal fun PageAccount.withDashboardSort(sort: MonthSort): PageAccount {
    val direction = if (sort.descending) SortDirection.DESC else SortDirection.ASC
    if (sort.byDate) return copy(sortBy = KEY_DATE, sortDirection = direction,
        grouping = if (isPortfolio) grouping else Grouping.DAY)
    val expression = when (sort) {
        MonthSort.AmountLargest, MonthSort.AmountSmallest -> "$KEY_AMOUNT + 0"
        MonthSort.NameAscending, MonthSort.NameDescending -> "coalesce($KEY_PAYEE_NAME, $KEY_COMMENT, '')"
        MonthSort.CategoryAscending, MonthSort.CategoryDescending -> "coalesce($KEY_PATH, '')"
        MonthSort.AccountAscending, MonthSort.AccountDescending -> "coalesce($KEY_ACCOUNT_LABEL, '')"
        else -> error("Unexpected sort: $sort")
    }
    // Transfer counterparts must remain adjacent for aggregate paging to merge them.
    val field = if (isAggregate) {
        "(SELECT $expression FROM $VIEW_EXTENDED AS dashboard_sort_peer " +
            "WHERE dashboard_sort_peer.$KEY_ROWID = CASE WHEN $CTE_SEARCH.$KEY_TRANSFER_PEER IS NULL " +
            "THEN $CTE_SEARCH.$KEY_ROWID ELSE min($CTE_SEARCH.$KEY_ROWID, " +
            "$CTE_SEARCH.$KEY_TRANSFER_PEER) END)"
    } else expression
    val collate = if (sort == MonthSort.AmountLargest || sort == MonthSort.AmountSmallest) "" else " COLLATE LOCALIZED"
    val tie = if (isAggregate) ", CASE WHEN $KEY_TRANSFER_PEER IS NULL THEN $KEY_ROWID " +
        "ELSE max($KEY_ROWID, $KEY_TRANSFER_PEER) END" else ""
    return copy(sortBy = if (isAggregate) "$field$collate $direction$tie" else "$field$collate",
        sortDirection = direction, grouping = Grouping.NONE)
}
