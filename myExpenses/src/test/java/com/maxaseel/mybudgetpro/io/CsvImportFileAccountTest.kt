package com.maxaseel.mybudgetpro.io

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.viewpager2.widget.ViewPager2
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.adapter.CurrencyAdapter
import com.maxaseel.mybudgetpro.databinding.ImportCsvParseBinding
import com.maxaseel.mybudgetpro.db2.findAnyOpenByLabel
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.db2.loadTransactions
import com.maxaseel.mybudgetpro.fragment.CsvImportParseFragment
import com.maxaseel.mybudgetpro.viewmodel.data.Currency
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class CsvImportFileAccountTest : BaseTestWithRepository() {
    @Test
    @Suppress("LongMethod")
    fun previewsFileAccountsAndPromptsForCurrencyBeforeCreatingThem() {
        val existing = insertAccount("Existing file account", currency = "JPY")
        insertAccount("Euro currency source", currency = "EUR")
        val file = File.createTempFile("accounts-from-file-", ".csv", application.cacheDir)
        file.writeText(
            "التاريخ;الاسم;رقم الحوالة;الفئة الرئيسية;فئة فرعية;الحساب;المبلغ;ملاحظات\n" +
                "23/12/2026;New payee;;;;New file account;12,50;First\n" +
                "23/12/2026;Existing payee;;;;Existing file account;3,00;Second\n"
        )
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
                awaitCondition {
                    val ui = setup(it)
                    ui.AccountTable.Account.adapter.count > 0 &&
                        ui.AccountTable.Currency.adapter.count > 0 &&
                        ui.AccountTable.AccountType.adapter.count > 0
                }
                scenario.onActivity { activity ->
                    val ui = setup(activity)
                    val account = ui.AccountTable.Account
                    val position = (0 until account.adapter.count).first { account.adapter.getItemId(it) == 0L }
                    account.setSelection(position)
                }
                awaitCondition {
                    (it.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment)
                        .getSelectedAccountId() == 0L
                }
                scenario.onActivity { activity ->
                    val ui = setup(activity)
                    val currencies = ui.AccountTable.Currency.adapter as CurrencyAdapter
                    val unknown = Currency.create("XXX", activity)
                    if (currencies.getPosition(unknown) < 0) currencies.add(unknown)
                    ui.AccountTable.Currency.setSelection(currencies.getPosition(unknown))
                }
                awaitCondition {
                    val fragment = it.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                    fragment.needsImportCurrency && fragment.isReady && setup(it).csvSetupContinue.isEnabled
                }
                scenario.onActivity { setup(it).csvSetupContinue.performClick() }
                awaitCondition {
                    it.findViewById<ViewPager2>(R.id.viewPager).currentItem == 1 &&
                        it.findViewById<LinearLayout>(R.id.header_line).childCount == 9
                }
                scenario.onActivity { activity ->
                    val accountField = activity.findViewById<LinearLayout>(R.id.header_line)
                        .getChildAt(6) as Spinner
                    assertThat((accountField.selectedItem as Pair<*, *>).first).isEqualTo(R.string.account)
                    assertThat(repository.findAnyOpenByLabel("New file account")).isNull()
                    activity.findViewById<View>(R.id.csvReviewImport).performClick()
                }
                scenario.onActivity {
                    (ShadowDialog.getLatestDialog() as AlertDialog)
                        .getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                awaitCondition {
                    (ShadowDialog.getLatestDialog() as? AlertDialog)?.let { it.isShowing && it.listView != null } == true
                }
                var cancelled: AlertDialog? = null
                scenario.onActivity {
                    cancelled = ShadowDialog.getLatestDialog() as AlertDialog
                    cancelled.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                }
                awaitCondition { cancelled?.isShowing == false }
                scenario.onActivity { activity ->
                    assertThat(repository.findAnyOpenByLabel("New file account")).isNull()
                    activity.findViewById<View>(R.id.csvReviewImport).performClick()
                }
                scenario.onActivity {
                    (ShadowDialog.getLatestDialog() as AlertDialog)
                        .getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                awaitCondition {
                    (ShadowDialog.getLatestDialog() as? AlertDialog)?.let { it.isShowing && it.listView != null } == true
                }
                scenario.onActivity { activity ->
                    val picker = ShadowDialog.getLatestDialog() as AlertDialog
                    val list = picker.listView
                    val euro = Currency.create("EUR", activity).toString()
                    val position = (0 until list.count).first { list.adapter.getItem(it) == euro }
                    list.performItemClick(list.getChildAt(position), position, list.adapter.getItemId(position))
                }
                awaitCondition { repository.findAnyOpenByLabel("New file account") != null }
                val created = checkNotNull(repository.findAnyOpenByLabel("New file account"))
                awaitCondition {
                    runBlocking {
                        repository.loadTransactions(created).size == 1 && repository.loadTransactions(existing).size == 1
                    }
                }
                assertThat(repository.loadAccount(created)!!.currency).isEqualTo("EUR")
                assertThat(repository.findAnyOpenByLabel("Existing file account")).isEqualTo(existing)
                runBlocking {
                    val newTransaction = repository.loadTransactions(created).single()
                    val existingTransaction = repository.loadTransactions(existing).single()
                    assertThat(newTransaction.comment).isEqualTo("First")
                    assertThat(newTransaction.amount).isEqualTo(1250L)
                    assertThat(existingTransaction.comment).isEqualTo("Second")
                    assertThat(existingTransaction.amount).isEqualTo(3L)
                }
            }
        } finally {
            file.delete()
        }
    }
}
