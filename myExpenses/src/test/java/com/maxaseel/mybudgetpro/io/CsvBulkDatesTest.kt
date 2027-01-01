package com.maxaseel.mybudgetpro.io

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.Observer
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.viewpager2.widget.ViewPager2
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class CsvBulkDatesTest : BaseTestWithRepository() {
    @Test
    fun bulkEditsSurviveRestorationOnlyForTheSameSource() {
        val file = File.createTempFile("bulk-date-state-", ".csv", application.cacheDir)
        file.writeText("Date;Amount;Notes\nbad;1;first\nbad;2;second\nbad;3;third")
        try {
            val handle = SavedStateHandle()
            val model = CsvImportViewModel(application, handle)
            application.appComponent.inject(model)
            var result: Result<Unit>? = null
            val live = model.parseFile(Uri.fromFile(file), ';', "UTF-8")
            val observer = Observer<Result<Unit>> { result = it }
            live.observeForever(observer)
            val deadline = System.currentTimeMillis() + 20000
            while (result == null && System.currentTimeMillis() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10)
            }
            live.removeObserver(observer)
            assertThat(result?.isSuccess).isTrue()
            model.headerLine = 0
            model.applyDateToRows(setOf(1, 3), 0, "01/11/2024")
            val restored = CsvImportViewModel(application, handle)
            assertThat(restored.dataFlow.value.map { it[0] })
                .containsExactly("Date", "01/11/2024", "bad", "01/11/2024").inOrder()
            assertThat(restored.dataFlow.value[3].recordNumber).isEqualTo(4L)
            file.writeText("Date;Amount;Notes\nnew;5;other")
            val changed = CsvImportViewModel(application, handle)
            assertThat(changed.dataFlow.value[1][0]).isEqualTo("new")
            assertThat(changed.bankSourceChanged).isTrue()
            assertThat(changed.selectedRows.toList()).containsExactly(false, false)
        } finally {
            file.delete()
        }
    }

    @Test
    @Suppress("UNCHECKED_CAST", "LongMethod")
    fun selectingDateCellsChangesOnlyThoseRowsAndKeepsImportSelection() {
        val file = File.createTempFile("bulk-dates-", ".csv", application.cacheDir)
        file.writeText("Date;Amount;Notes\nbad;1;first\nbad;2;second\nbad;3;third")
        try {
            ActivityScenario.launch<CsvImportActivity>(
                Intent(application, CsvImportActivity::class.java)
            ).use { scenario ->
                var ready = false
                scenario.onActivity { activity ->
                    ViewModelProvider(activity)[CsvImportViewModel::class.java]
                        .parseFile(Uri.fromFile(file), ';', "UTF-8").observe(activity) {
                            assertThat(it.isSuccess).isTrue()
                            activity.findViewById<ViewPager2>(
                                R.id.viewPager
                            ).setCurrentItem(1, false)
                            ready = true
                        }
                }
                val deadline = System.currentTimeMillis() + 20000
                while (!ready && System.currentTimeMillis() < deadline) {
                    shadowOf(Looper.getMainLooper()).idle()
                    Thread.sleep(10)
                }
                assertThat(ready).isTrue()
                shadowOf(Looper.getMainLooper()).idle()
                scenario.onActivity { activity ->
                    val model = ViewModelProvider(activity)[CsvImportViewModel::class.java]
                    assertThat(model.headerLine).isEqualTo(0)
                    model.unselectRow(3)
                    activity.findViewById<View>(R.id.csvDateSelect).performClick()
                    val recycler = activity.findViewById<RecyclerView>(R.id.my_recycler_view)
                    val adapter = recycler.adapter as RecyclerView.Adapter<RecyclerView.ViewHolder>
                    fun tapDate(position: Int) {
                        val holder = adapter.createViewHolder(
                            recycler,
                            adapter.getItemViewType(position)
                        )
                        adapter.bindViewHolder(holder, position)
                        (holder.itemView as ViewGroup).getChildAt(1).performClick()
                    }
                    tapDate(1)
                    tapDate(3)
                    assertThat(activity.findViewById<TextView>(R.id.csvDateApply).text.toString())
                        .isEqualTo(activity.getString(R.string.csv_apply_dates, 2))
                    activity.findViewById<View>(R.id.csvDateApply).performClick()
                    val picker = ShadowDialog.getLatestDialog() as DatePickerDialog
                    picker.datePicker.updateDate(2024, 10, 1)
                    picker.getButton(DatePickerDialog.BUTTON_POSITIVE).performClick()
                }
                shadowOf(Looper.getMainLooper()).idle()
                scenario.onActivity { activity ->
                    val model = ViewModelProvider(activity)[CsvImportViewModel::class.java]
                    val expected = when (activity.dateFormat) {
                        QifDateFormat.US -> "11/01/2024"
                        QifDateFormat.EU -> "01/11/2024"
                        QifDateFormat.YMD -> "2024/11/01"
                    }
                    assertThat(model.dataFlow.value.map { it[0] })
                        .containsExactly("Date", expected, "bad", expected).inOrder()
                    assertThat(model.dataFlow.value[3].recordNumber).isEqualTo(4L)
                    assertThat(model.isSelected(1)).isTrue()
                    assertThat(model.isSelected(3)).isFalse()
                }
            }
        } finally {
            file.delete()
        }
    }
}
