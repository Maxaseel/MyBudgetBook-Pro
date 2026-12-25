package com.maxaseel.mybudgetpro.util

import android.os.Parcelable
import java.io.Serializable
import kotlinx.parcelize.Parcelize
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model.Grouping.DAY
import com.maxaseel.mybudgetpro.model.Grouping.MONTH
import com.maxaseel.mybudgetpro.model.Grouping.NONE
import com.maxaseel.mybudgetpro.model.Grouping.WEEK
import com.maxaseel.mybudgetpro.model.Grouping.YEAR
import com.maxaseel.mybudgetpro.viewmodel.data.DateInfo
import com.maxaseel.mybudgetpro.viewmodel.data.DateInfoExtra

@Parcelize
data class GroupingInfo(
    val grouping: Grouping = NONE,
    val year: Int = -1,
    val second: Int = -1
) : Parcelable, Serializable

object GroupingNavigator {
    fun current(grouping: Grouping, dateInfo: DateInfo) = with(dateInfo) {
        GroupingInfo(
            grouping = grouping,
            year = when (grouping) {
                WEEK -> yearOfWeekStart
                MONTH -> yearOfMonthStart
                YEAR -> yearOfYearStart
                else -> year
            },
            second = when (grouping) {
                DAY -> day
                WEEK -> week
                MONTH -> month
                else -> 0
            }
        )
    }

    suspend fun next(groupingInfo: GroupingInfo, dateInfo: suspend () -> DateInfoExtra) =
        when (groupingInfo.grouping) {
            NONE -> throw IllegalArgumentException()

            YEAR -> groupingInfo.copy(year = groupingInfo.year + 1)

            else -> {
                val nextSecond = groupingInfo.second + 1
                val overflow = nextSecond > dateInfo().maxValue
                groupingInfo.copy(
                    year = if (overflow) groupingInfo.year + 1 else groupingInfo.year,
                    second = if (overflow) groupingInfo.grouping.minValue else nextSecond
                )
            }
        }

    suspend fun previous(groupingInfo: GroupingInfo, dateInfo: suspend () -> DateInfoExtra) =
        when (groupingInfo.grouping) {
            NONE -> throw IllegalArgumentException()

            YEAR -> groupingInfo.copy(year = groupingInfo.year - 1)

            else -> {
                val nextSecond = groupingInfo.second - 1
                val underflow = nextSecond < groupingInfo.grouping.minValue
                groupingInfo.copy(
                    year = if (underflow) groupingInfo.year - 1 else groupingInfo.year,
                    second = if (underflow) dateInfo().maxValue else nextSecond
                )
            }
        }
}
