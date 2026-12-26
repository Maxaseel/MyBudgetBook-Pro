package com.maxaseel.mybudgetpro.fragment

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CsvHeaderTest {
    @Test fun recognizesArabicStatementAndEnglishNotesAcrossLocales() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fields = listOf(R.string.discard to null, R.string.payer_or_payee to "PAYEE",
            R.string.reference_number to "NUMBER", R.string.category to "CATEGORY",
            R.string.subcategory to "SUB_CATEGORY", R.string.notes to "COMMENT")
        assertThat(matchCsvHeader(context, "الأســـــم", fields)).isEqualTo(1)
        assertThat(matchCsvHeader(context, "رقم الحوالة", fields)).isEqualTo(2)
        assertThat(matchCsvHeader(context, "الفئة الرئيسية", fields)).isEqualTo(3)
        assertThat(matchCsvHeader(context, "فئة فرعية", fields)).isEqualTo(4)
        assertThat(matchCsvHeader(context, "ملاحظات", fields)).isEqualTo(5)
        assertThat(matchCsvHeader(context, "Notes", fields)).isEqualTo(5)
    }
}
