package com.maxaseel.mybudgetpro.io

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.viewpager2.widget.ViewPager2
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.databinding.ImportCsvParseBinding
import com.maxaseel.mybudgetpro.db2.loadTransactions
import com.maxaseel.mybudgetpro.fragment.CsvImportParseFragment
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class CsvImportOptionalCategoryTest : BaseTestWithRepository() {
    @Test
    fun emptySubcategoryDoesNotRequireCategory() = importWithoutCategory("")

    @Test
    fun nonemptySubcategoryRequiresExplicitChoiceBeforeIgnoring() = importWithoutCategory("Services")

    @Test
    fun mappedEmptyParentWarnsAndKeepsOtherRowsCategories() = importWithoutCategory("Services", true)

    @Suppress("LongMethod")
    private fun importWithoutCategory(subcategory: String, mappedParent: Boolean = false) {
        val account = insertAccount("Optional category target")
        val file = File.createTempFile("optional-category-", ".csv", application.cacheDir)
        file.writeText(if (mappedParent) {
            "Date;Category;Subcategory;Amount;Notes\n" +
                "12/12/2026;;$subcategory;25;Example\n" +
                "12/12/2026;Food;Bakery;10;Categorized"
        } else {
            "Date;Subcategory;Amount;Notes\n12/12/2026;$subcategory;25;Example"
        })
        try {
            ActivityScenario.launch<CsvImportActivity>(
                Intent(application, CsvImportActivity::class.java)
            ).use { scenario ->
                fun setup(activity: CsvImportActivity) = ImportCsvParseBinding.bind(
                    activity.findViewById<View>(R.id.csvSetupScroll).parent as View
                )
                fun awaitCondition(condition: (CsvImportActivity) -> Boolean) {
                    val deadline = System.currentTimeMillis() + 20000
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
                    fragment.uri = Uri.fromFile(file)
                    setup(activity).csvSetupContinue.performClick()
                }
                awaitCondition { setup(it).Table.visibility == View.VISIBLE }
                awaitCondition { setup(it).AccountTable.Account.adapter.count > 0 }
                scenario.onActivity { activity ->
                    val ui = setup(activity)
                    val accounts = ui.AccountTable.Account
                    val position = (0 until accounts.adapter.count).first { accounts.adapter.getItemId(it) == account }
                    accounts.setSelection(position)
                    ui.Delimiter.setSelection(1)
                    ui.AutoFillTable.autofillCategories.isChecked = false
                }
                awaitCondition {
                    val fragment = it.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                    fragment.getSelectedAccountId() == account && fragment.isReady
                }
                scenario.onActivity { setup(it).csvSetupContinue.performClick() }
                awaitCondition {
                    it.findViewById<ViewPager2>(R.id.viewPager).currentItem == 1 &&
                        it.findViewById<LinearLayout>(R.id.header_line).childCount == (if (mappedParent) 6 else 5)
                }
                scenario.onActivity { activity ->
                    val field = activity.findViewById<LinearLayout>(R.id.header_line)
                        .getChildAt(if (mappedParent) 3 else 2) as Spinner
                    assertThat((field.selectedItem as Pair<*, *>).first).isEqualTo(R.string.subcategory)
                    activity.findViewById<View>(R.id.csvReviewImport).performClick()
                }
                if (subcategory.isNotBlank()) {
                    var warning: AlertDialog? = null
                    scenario.onActivity { activity ->
                        warning = ShadowDialog.getLatestDialog() as AlertDialog
                        assertThat(warning!!.findViewById<TextView>(android.R.id.message)?.text.toString())
                            .isEqualTo(activity.getString(R.string.csv_skip_subcategory_message))
                        warning!!.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                    }
                    awaitCondition { warning?.isShowing == false }
                    assertThat(runBlocking { repository.loadTransactions(account) }).isEmpty()
                    scenario.onActivity { it.findViewById<View>(R.id.csvReviewImport).performClick() }
                    var secondWarning: AlertDialog? = null
                    scenario.onActivity {
                        secondWarning = ShadowDialog.getLatestDialog() as AlertDialog
                        secondWarning.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                    }
                    awaitCondition {
                        val current = ShadowDialog.getLatestDialog() as? AlertDialog
                        current !== secondWarning && current?.isShowing == true
                    }
                }
                scenario.onActivity { activity ->
                    val confirmation = ShadowDialog.getLatestDialog() as AlertDialog
                    assertThat(confirmation.findViewById<TextView>(android.R.id.message)?.text.toString())
                        .contains(activity.getString(R.string.csv_confirm_reviewed_import, if (mappedParent) 2 else 1, 0)
                            .substringBefore('\n'))
                    confirmation.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                awaitCondition { runBlocking { repository.loadTransactions(account).size == (if (mappedParent) 2 else 1) } }
                runBlocking {
                    val transactions = repository.loadTransactions(account).associateBy { it.comment }
                    val transaction = checkNotNull(transactions["Example"])
                    assertThat(transaction.categoryId).isNull()
                    if (mappedParent) {
                        assertThat(transactions["Categorized"]?.categoryPath).isEqualTo("Food > Bakery")
                    }
                }
            }
        } finally {
            file.delete()
        }
    }
}
