// CSV fixtures use escaped tabs and newlines to make the separators explicit.
@file:Suppress("StringShouldBeRawString")

package com.maxaseel.mybudgetpro.io

import android.app.Activity
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.viewpager2.widget.ViewPager2
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.AccountEdit
import com.maxaseel.mybudgetpro.activity.Action
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.activity.ManageCategories
import com.maxaseel.mybudgetpro.databinding.ImportCsvParseBinding
import com.maxaseel.mybudgetpro.db2.saveCategory
import com.maxaseel.mybudgetpro.fragment.CsvImportParseFragment
import com.maxaseel.mybudgetpro.model2.Category
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class BankStatementPreviewTest : BaseTestWithRepository() {
    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun analyzeButtonRemainsVisibleWithLongFileListBeforeAndAfterScrolling() {
        ActivityScenario.launch<CsvImportActivity>(
            Intent(application, CsvImportActivity::class.java)
        ).use { scenario ->
            scenario.onActivity { activity ->
                val folder = activity.findViewById<LinearLayout>(R.id.csvFolderFiles)
                repeat(30) { index ->
                    folder.addView(TextView(activity).apply {
                        text = "Statement ${index + 1}.csv"
                        minHeight = (64 * resources.displayMetrics.density).toInt()
                    })
                }
                activity.findViewById<TextView>(R.id.csvSelectedFile).apply {
                    visibility = View.VISIBLE
                    text = "Selected file: Statement 1.csv"
                }
                val button = activity.findViewById<View>(R.id.csvSetupContinue)
                button.isEnabled = true
                val root = activity.window.decorView
                val width = activity.resources.displayMetrics.widthPixels
                val height = activity.resources.displayMetrics.heightPixels
                fun layout() {
                    root.measure(
                        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
                    )
                    root.layout(0, 0, width, height)
                }
                fun visibleBounds(): Rect {
                    val bounds = Rect()
                    assertThat(button.getGlobalVisibleRect(bounds)).isTrue()
                    assertThat(bounds.height()).isEqualTo(button.height)
                    return bounds
                }
                layout()
                val initial = visibleBounds()
                val scroller = activity.findViewById<NestedScrollView>(R.id.csvSetupScroll)
                scroller.scrollTo(0, 1000)
                assertThat(scroller.scrollY).isGreaterThan(0)
                layout()
                assertThat(visibleBounds()).isEqualTo(initial)
            }
        }
    }

    @Test
    fun importSetupSelectsNewAccountAndUsesCreatedSubcategoryWithoutChangingFile() {
        val file = File.createTempFile("statement-setup-", ".csv", application.cacheDir)
        file.writeText("المدين\tالدائن\tالرصيد\tحالته\tالمستند\tالرقم\tالتاريخ\tملاحظات\n")
        val uri = Uri.fromFile(file)
        try {
            ActivityScenario.launch<CsvImportActivity>(
                Intent(application, CsvImportActivity::class.java)
            ).use { scenario ->
                fun setup(activity: CsvImportActivity): ImportCsvParseBinding =
                    ImportCsvParseBinding.bind(activity.findViewById<View>(R.id.csvSetupScroll).parent as View)

                fun awaitCondition(condition: (CsvImportActivity) -> Boolean) {
                    val deadline = System.currentTimeMillis() + 5000
                    var met = false
                    while (!met && System.currentTimeMillis() < deadline) {
                        shadowOf(Looper.getMainLooper()).idle()
                        scenario.onActivity { met = condition(it) }
                        if (!met) Thread.sleep(10)
                    }
                    assertThat(met).isTrue()
                }

                scenario.onActivity { activity ->
                    val fragment = activity.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                    fragment.uri = uri
                    setup(activity).csvSetupContinue.performClick()
                }
                awaitCondition { setup(it).Table.visibility == View.VISIBLE }
                scenario.onActivity { activity ->
                    setup(activity).csvCreateAccount.performClick()
                    val shadow = shadowOf(activity)
                    val request = shadow.nextStartedActivityForResult.intent
                    assertThat(request.component?.className).isEqualTo(AccountEdit::class.java.name)
                    val accountId = insertAccount("New import account")
                    shadow.receiveResult(request, Activity.RESULT_OK, Intent().putExtra(KEY_ROWID, accountId))
                }
                awaitCondition {
                    (it.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment)
                        .selectedAccountLabel == "New import account"
                }
                scenario.onActivity { activity ->
                    setup(activity).bankStatementChooseCategory.performClick()
                    val shadow = shadowOf(activity)
                    val request = shadow.nextStartedActivityForResult.intent
                    assertThat(request.component?.className).isEqualTo(ManageCategories::class.java.name)
                    assertThat(request.action).isEqualTo(Action.SELECT_MAPPING.name)
                    val parent = checkNotNull(repository.saveCategory(Category(label = "Services")))
                    val child = checkNotNull(repository.saveCategory(Category(label = "Telecom", parentId = parent)))
                    shadow.receiveResult(
                        request, Activity.RESULT_OK,
                        Intent().putExtra(KEY_ROWID, child).putExtra(KEY_LABEL, "Services > Telecom")
                    )
                }
                awaitCondition { setup(it).bankStatementCategory.text.toString() == "Services > Telecom" }
                scenario.onActivity { activity ->
                    val fragment = activity.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                    assertThat(fragment.uri).isEqualTo(uri)
                    assertThat(fragment.selectedAccountLabel).isEqualTo("New import account")
                    assertThat(fragment.getSelectedAccountId()).isGreaterThan(0)
                    assertThat(setup(activity).bankStatementClearCategory.visibility).isEqualTo(View.VISIBLE)
                    setup(activity).bankStatementClearCategory.performClick()
                    assertThat(fragment.statementCategory).isEmpty()
                    assertThat(setup(activity).bankStatementClearCategory.visibility).isEqualTo(View.GONE)
                }
            }
        } finally {
            file.delete()
        }
    }

    @Test
    // Keep the complete interactive preview scenario together.
    @Suppress("LongMethod")
    fun previewMapsFieldsAndAllowsCorrectingUnrecognizedName() {
        val account = insertAccount("Preview account")
        val file = File.createTempFile("statement-preview-", ".csv", application.cacheDir)
        file.writeText(
            "المدين\tالدائن\tالرصيد\tحالته\tالمستند\tالرقم\tالتاريخ\tملاحظات\n" +
                "165,000\t0\t0\t \tقبض\t2522575\t2026-12-23\tنص غير معروف /الاكسبرس 123"
        )
        try {
            ActivityScenario.launch<CsvImportActivity>(
                Intent(application, CsvImportActivity::class.java)
            ).use { scenario ->
                var parsed = false
                scenario.onActivity { activity ->
                    val model = ViewModelProvider(activity)[CsvImportViewModel::class.java]
                    model.parseFile(
                        Uri.fromFile(file),
                        ';',
                        "UTF-8",
                        "النقل",
                        "Preview account",
                        account
                    )
                        .observe(activity) { result ->
                            assertThat(result.isSuccess).isTrue()
                            activity.findViewById<ViewPager2>(
                                R.id.viewPager
                            ).setCurrentItem(1, false)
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
                    val header = activity.findViewById<LinearLayout>(R.id.header_line)
                    val expected =
                        listOf(
                            R.string.date, R.string.payer_or_payee, R.string.reference_number,
                            R.string.category, R.string.subcategory, R.string.discard,
                            R.string.amount,
                            R.string.notes, R.string.notes_2, R.string.discard
                        )
                    val selectedLabels = expected.indices.map { i ->
                        val spinner = header.getChildAt(i + 1) as Spinner
                        assertThat(spinner.isEnabled).isFalse()
                        val field = spinner.selectedItem as Pair<*, *>
                        field.first as Int
                    }
                    assertThat(selectedLabels).containsExactlyElementsIn(expected).inOrder()
                    assertThat(model.isSelected(0)).isFalse()
                    val recycler = activity.findViewById<RecyclerView>(R.id.my_recycler_view)

                    @Suppress("UNCHECKED_CAST")
                    val adapter = recycler.adapter as RecyclerView.Adapter<RecyclerView.ViewHolder>
                    val holder = adapter.createViewHolder(recycler, adapter.getItemViewType(1))
                    adapter.bindViewHolder(holder, 1)
                    val name = (holder.itemView as ViewGroup).getChildAt(2) as TextView
                    assertThat(name.text.toString()).isEmpty()
                    name.performClick()
                    assertThat(model.activeCell).isEqualTo(1 to 1)
                    val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                    fun findInput(view: View): EditText? = when (view) {
                        is EditText -> view

                        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull {
                            findInput(view.getChildAt(it))
                        }

                        else -> null
                    }
                    val input = checkNotNull(findInput(dialog.window!!.decorView))
                    input.setText("يوسف سلمان")
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                    shadowOf(Looper.getMainLooper()).idle()
                    assertThat(model.dataFlow.value[1][1]).isEqualTo("يوسف سلمان")
                    assertThat(BankStatementCsv.invalidColumns(model.dataFlow.value[1])).isEmpty()
                    assertThat(model.activeCell).isEqualTo(1 to 1)
                    val updatedAdapter = recycler.adapter as RecyclerView.Adapter<RecyclerView.ViewHolder>
                    val updatedHolder = updatedAdapter.createViewHolder(recycler, updatedAdapter.getItemViewType(1))
                    updatedAdapter.bindViewHolder(updatedHolder, 1)
                    assertThat(updatedHolder.itemView.foreground).isNotNull()
                    assertThat((updatedHolder.itemView as ViewGroup).getChildAt(2).foreground).isNotNull()
                }
            }
        } finally {
            file.delete()
        }
    }
}
