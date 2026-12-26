package com.maxaseel.mybudgetpro.delegate

import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.util.ui.UiUtils.DateMode
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Test

class EditorDateTest {
    @Test fun preservesStoredTimeForDateTimeAccounts() {
        val date = LocalDate.of(2026, 12, 8)
        val time = LocalTime.of(14, 23, 19)
        assertThat(editorTransactionDateTime(date, time, DateMode.DATE_TIME)).isEqualTo(date.atTime(time))
        assertThat(editorTransactionDateTime(date, time, DateMode.DATE)).isEqualTo(date.atTime(LocalTime.NOON))
        assertThat(editorTransactionDateTime(date, time, DateMode.BOOKING_VALUE)).isEqualTo(date.atTime(LocalTime.NOON))
    }
}
