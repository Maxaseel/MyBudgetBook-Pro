package com.maxaseel.mybudgetpro.io

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.ViewGroup
import android.widget.CheckBox
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.viewpager2.widget.ViewPager2
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class CsvImportCellHighlightTest : BaseTestWithRepository() {
    @Test
    @Config(qualifiers = "notnight")
    fun highlightsFollowCellsInLightTheme() = checkHighlights()

    @Test
    @Config(qualifiers = "night")
    fun highlightsFollowCellsInDarkTheme() = checkHighlights()

    @Suppress("LongMethod", "UNCHECKED_CAST")
    private fun checkHighlights() {
        val file = File.createTempFile("highlight-", ".csv", application.cacheDir)
        file.writeText("Date;Amount;Notes\n" + (1..30).joinToString("\n") { "12/12/2026;$it;Row $it" })
        try {
            ActivityScenario.launch<CsvImportActivity>(Intent(application, CsvImportActivity::class.java)).use { scenario ->
                var parsed = false
                scenario.onActivity { activity ->
                    ViewModelProvider(activity)[CsvImportViewModel::class.java]
                        .parseFile(Uri.fromFile(file), ';', "UTF-8")
                        .observe(activity) { result ->
                            assertThat(result.isSuccess).isTrue()
                            activity.findViewById<ViewPager2>(R.id.viewPager).setCurrentItem(1, false)
                            parsed = true
                        }
                }
                val deadline = System.currentTimeMillis() + 20000
                while (!parsed && System.currentTimeMillis() < deadline) {
                    shadowOf(Looper.getMainLooper()).idle()
                    Thread.sleep(10)
                }
                assertThat(parsed).isTrue()
                shadowOf(Looper.getMainLooper()).idle()
                scenario.onActivity { activity ->
                    val model = ViewModelProvider(activity)[CsvImportViewModel::class.java]
                    val recycler = activity.findViewById<RecyclerView>(R.id.my_recycler_view)
                    val adapter = recycler.adapter as RecyclerView.Adapter<RecyclerView.ViewHolder>
                    val holder = adapter.createViewHolder(recycler, adapter.getItemViewType(1))
                    fun bind(row: Int): ViewGroup {
                        adapter.bindViewHolder(holder, row)
                        return holder.itemView as ViewGroup
                    }
                    var row = bind(1)
                    assertThat(row.foreground).isNull()
                    assertThat(model.isSelected(1)).isTrue()
                    row.getChildAt(2).performClick()
                    row = bind(1)
                    assertThat(row.foreground).isNotNull()
                    assertThat(row.getChildAt(2).foreground).isNotNull()
                    assertThat(row.getChildAt(1).foreground).isNull()
                    val checkbox = row.findViewById<CheckBox>(R.id.checkBox)
                    checkbox.isChecked = false
                    assertThat(model.isSelected(1)).isFalse()
                    assertThat(bind(1).foreground).isNotNull()

                    // Rebinding the same holder represents a row recycled after scrolling.
                    row = bind(20)
                    assertThat(row.foreground).isNull()
                    assertThat(row.getChildAt(2).foreground).isNull()
                    row = bind(1)
                    assertThat(row.foreground).isNotNull()
                    assertThat(row.getChildAt(2).foreground).isNotNull()
                    assertThat(row.findViewById<CheckBox>(R.id.checkBox).isChecked).isFalse()

                    bind(2).getChildAt(3).performClick()
                    assertThat(model.activeCell).isEqualTo(2 to 2)
                    assertThat(bind(1).foreground).isNull()
                    row = bind(2)
                    assertThat(row.foreground).isNotNull()
                    assertThat(row.getChildAt(3).foreground).isNotNull()
                    assertThat(model.isSelected(2)).isTrue()

                    recycler.adapter = null
                    model.parseFile(Uri.fromFile(file), ';', "UTF-8")
                    assertThat(model.activeCell).isNull()
                }
            }
        } finally {
            file.delete()
        }
    }
}
