package com.maxaseel.mybudgetpro.service

import com.google.common.truth.Truth.assertThat
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import java.util.concurrent.TimeUnit
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
class TransactionReminderTest {
    @Test fun schedulesOnOrBeforeTheTransactionDateAtTheChosenTime() {
        val date = LocalDate.of(2026, 12, 8)
        val zone = ZoneId.of("UTC")
        assertThat(ReminderChoice(0, 9 * 60 + 30).at(date, zone))
            .isEqualTo(Instant.parse("2026-12-08T09:30:00Z"))
        assertThat(ReminderChoice(1, 14 * 60).at(date, zone))
            .isEqualTo(Instant.parse("2026-12-07T14:00:00Z"))
        assertThat(ReminderChoice(7, 0).at(date, zone))
            .isEqualTo(Instant.parse("2026-12-01T00:00:00Z"))
    }
    @Test fun saveAndCancelUpdateStoredChoiceAndScheduledWork() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val id = 97531L
        val date = LocalDate.now().plusDays(30)
        val choice = ReminderChoice(1, 12 * 60)
        val scheduled = choice.at(date).toEpochMilli()
        TransactionReminder.save(context, id, date, choice)
        assertThat(TransactionReminder.load(context, id)).isEqualTo(choice)
        assertThat(TransactionReminder.isCurrent(context, id, scheduled)).isTrue()
        val work = WorkManager.getInstance(context).getWorkInfosForUniqueWork("transaction_reminder_$id")
            .get(10, TimeUnit.SECONDS)
        assertThat(work).isNotEmpty()
        TransactionReminder.save(context, id, date, null)
        assertThat(TransactionReminder.load(context, id)).isNull()
        assertThat(TransactionReminder.isCurrent(context, id, scheduled)).isFalse()
    }
}
