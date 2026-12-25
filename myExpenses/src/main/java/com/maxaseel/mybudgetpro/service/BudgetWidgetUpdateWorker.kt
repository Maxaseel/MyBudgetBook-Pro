package com.maxaseel.mybudgetpro.service

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS
import android.content.ComponentName
import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters.next
import java.util.concurrent.TimeUnit
import com.maxaseel.mybudgetpro.activity.BudgetWidgetConfigure
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model.Grouping.DAY
import com.maxaseel.mybudgetpro.model.Grouping.MONTH
import com.maxaseel.mybudgetpro.model.Grouping.NONE
import com.maxaseel.mybudgetpro.model.Grouping.WEEK
import com.maxaseel.mybudgetpro.model.Grouping.YEAR
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.provider.KEY_GROUPING
import com.maxaseel.mybudgetpro.widget.BudgetWidget
import com.maxaseel.mybudgetpro.widget.updateWidgets
import timber.log.Timber

class BudgetWidgetUpdateWorker(context: Context, workerParameters: WorkerParameters) :
    CoroutineWorker(context, workerParameters) {

    override suspend fun doWork(): Result {
        Timber.d("doWork: %s", inputData)
        updateWidgets(
            applicationContext,
            BudgetWidget::class.java,
            AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            inputData.getIntArray(EXTRA_APPWIDGET_IDS)!!
        )
        scheduleNextRun(Grouping.valueOf(inputData.getString(KEY_GROUPING)!!))
        return Result.success()
    }

    private fun scheduleNextRun(grouping: Grouping) {
        enqueueSelf(applicationContext, grouping)
    }

    companion object {
        private const val DEBUG = false
        private const val WORK_NAME_PREFIX = "BudgetWidgetUpdate"
        private fun workName(grouping: Grouping) = WORK_NAME_PREFIX + grouping.name

        fun enqueueSelf(
            context: Context,
            grouping: Grouping,
            forceImmediate: Boolean = false,
            clock: Clock = Clock.systemDefaultZone()
        ) {
            val prefHandler = context.injector.prefHandler()
            val manager = WorkManager.getInstance(context)
            if (grouping == NONE) return
            val workName = workName(grouping)
            val widgetIds = AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, BudgetWidget::class.java))
                .filter {
                    BudgetWidgetConfigure.loadGroupingString(context, it) == grouping.name
                }.toIntArray()
            if (widgetIds.isEmpty()) {
                manager.cancelUniqueWork(workName)
            } else {
                val nextScheduledTime = getNextScheduledTime(grouping, prefHandler, clock)
                // extend delay for 5 seconds into next day to prevent it from running too early
                val delay = Duration.between(clock.instant(), nextScheduledTime).toMillis() + 5000
                manager.enqueueUniqueWork(
                    workName,
                    ExistingWorkPolicy.REPLACE,
                    OneTimeWorkRequestBuilder<BudgetWidgetUpdateWorker>()
                        .apply {
                            if (!forceImmediate) {
                                setInitialDelay(delay, TimeUnit.MILLISECONDS)
                            }
                            setInputData(
                                Data.Builder()
                                    .putIntArray(EXTRA_APPWIDGET_IDS, widgetIds)
                                    .putString(KEY_GROUPING, grouping.name)
                                    .build()
                            )
                        }.build()
                )
            }
        }

        @VisibleForTesting
        fun getNextScheduledTime(
            grouping: Grouping,
            prefHandler: PrefHandler,
            clock: Clock = Clock.systemDefaultZone()
        ): Instant {
            val now = LocalDate.now(clock)
            return (
                if (DEBUG) {
                    ZonedDateTime.of(
                        now,
                        LocalTime.now().plusMinutes(1),
                        ZoneId.systemDefault()
                    )
                } else {
                    when (grouping) {
                        NONE -> throw IllegalArgumentException()

                        DAY -> ZonedDateTime.of(
                            now.plusDays(1),
                            LocalTime.MIDNIGHT,
                            ZoneId.systemDefault()
                        )

                        WEEK -> ZonedDateTime.of(
                            now.with(next(prefHandler.weekStartAsDayOfWeek)),
                            LocalTime.MIDNIGHT,
                            ZoneId.systemDefault()
                        )

                        MONTH -> {
                            val monthStart = prefHandler.monthStart
                            val monthsToAdd = if (now.dayOfMonth < monthStart) 0L else 1L
                            val targetDate = now.plusMonths(monthsToAdd)
                            val periodStart = if (monthStart > targetDate.lengthOfMonth()) {
                                targetDate.withDayOfMonth(1).plusMonths(1)
                            } else {
                                targetDate.withDayOfMonth(monthStart)
                            }
                            ZonedDateTime.of(
                                periodStart,
                                LocalTime.MIDNIGHT,
                                ZoneId.systemDefault()
                            )
                        }

                        YEAR -> {
                            val yearStart = prefHandler.yearStart
                            val startMonth = yearStart.monthValue
                            val maxDay = Month.of(startMonth).length(false)
                            val startDay = yearStart.dayOfMonth.coerceAtMost(maxDay)
                            val targetYear =
                                if (now.monthValue < startMonth ||
                                    (now.monthValue == startMonth && now.dayOfMonth < startDay)
                                ) {
                                    now.year
                                } else {
                                    now.year + 1
                                }
                            ZonedDateTime.of(
                                LocalDate.of(targetYear, startMonth, startDay),
                                LocalTime.MIDNIGHT,
                                ZoneId.systemDefault()
                            )
                        }
                    }
                }
                ).toInstant()
        }
    }
}
