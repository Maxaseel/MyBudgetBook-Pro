package com.maxaseel.mybudgetpro.io

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.databinding.CsvStatementReviewCardBinding
import com.maxaseel.mybudgetpro.databinding.FilenameBinding
import com.maxaseel.mybudgetpro.databinding.ImportCsvDataBinding
import com.maxaseel.mybudgetpro.databinding.ImportCsvParseBinding
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CsvImportLayoutTest {
    @Test
    fun importLayoutsInflateWithSeparateFileSetupAndReviewControls() {
        val context = ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.MyTheme)
        val inflater = LayoutInflater.from(context)
        val setup = ImportCsvParseBinding.inflate(inflater)
        assertThat(setup.csvFileStep.visibility).isEqualTo(View.VISIBLE)
        assertThat(setup.Table.visibility).isEqualTo(View.GONE)
        assertThat(FilenameBinding.bind(setup.root).Filename.isShown).isFalse()
        assertThat(setup.csvSetupContinue.text).isEqualTo(context.getString(R.string.csv_analyze_file))

        val review = ImportCsvDataBinding.inflate(inflater)
        assertThat(review.switcher.childCount).isEqualTo(2)
        assertThat(review.csvCards.visibility).isEqualTo(View.GONE)
        val card = CsvStatementReviewCardBinding.inflate(inflater)
        assertThat(card.csvCardCorrect.text).isEqualTo(context.getString(R.string.csv_correct_field))
    }
}
