package com.maxaseel.mybudgetpro.viewmodel.data

import android.database.Cursor
import android.os.Parcelable
import androidx.compose.runtime.Immutable
import java.io.Serializable
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import com.maxaseel.mybudgetpro.provider.KEY_BUDGET
import com.maxaseel.mybudgetpro.provider.KEY_BUDGET_ROLLOVER_NEXT
import com.maxaseel.mybudgetpro.provider.KEY_BUDGET_ROLLOVER_PREVIOUS
import com.maxaseel.mybudgetpro.provider.KEY_ONE_TIME
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getLong

@Immutable
@Parcelize
data class BudgetAllocation(
    val budget: Long,
    val rollOverPrevious: Long,
    val rollOverNext: Long,
    val oneTime: Boolean
) : Parcelable, Serializable {
    @IgnoredOnParcel
    val totalAllocated = budget + rollOverPrevious

    companion object {
        val EMPTY = BudgetAllocation(0, 0, 0, false)

        fun fromCursor(cursor: Cursor) = BudgetAllocation(
            budget = cursor.getLong(KEY_BUDGET),
            rollOverPrevious = cursor.getLong(KEY_BUDGET_ROLLOVER_PREVIOUS),
            rollOverNext = cursor.getLong(KEY_BUDGET_ROLLOVER_NEXT),
            oneTime = cursor.getInt(KEY_ONE_TIME) != 0
        )
    }
}
