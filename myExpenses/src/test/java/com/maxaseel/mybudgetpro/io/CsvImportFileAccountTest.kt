package com.maxaseel.mybudgetpro.io

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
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
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.viewmodel.data.Currency
import java.io.File
import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class CsvImportFileAccountTest : BaseTestWithRepository() {
    @Test
    fun importsAccountsWithoutCurrency() = importFileAccounts("XXX")

    @Test
    fun importsAccountsWithChosenCurrency() = importFileAccounts("EUR")

    @Suppress("LongMethod")
    private fun importFileAccounts(currency: String) {
        val existing = insertAccount("Existing file account", currency = "JPY")
        insertAccount("Euro currency source", currency = "EUR")
        val file = File.createTempFile("accounts-from-file-", ".csv", application.cacheDir)
        val newAmount = if (currency == "XXX") "12,34567890" else "12,50"
        val existingAmount = if (currency == "XXX") "10000000000" else "3,00"
        file.writeText(
            "التاريخ;الاسم;رقم الحوالة;الفئة الرئيسية;فئة فرعية;الحساب;المبلغ;ملاحظات\n" +
                "23/12/2026;New payee;;;;New file account;$newAmount;First\n" +
                "23/12/2026;Existing payee;;;;Existing file account;$existingAmount;Second\n" +
                "23/12/2026;Existing payee;;;;Existing file account;$existingAmount;Second\n"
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
                scenario.onActivity {
                    assertThat(setup(it).csvAmountFormat.isEnabled).isTrue()
                    assertThat(setup(it).csvAmountFormat.selectedItemPosition).isEqualTo(0)
                }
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
                    val selection = Currency.create(currency, activity)
                    assertThat(currencies.getPosition(selection)).isAtLeast(0)
                    ui.AccountTable.Currency.setSelection(currencies.getPosition(selection))
                }
                awaitCondition {
                    val fragment = it.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                    fragment.getSelectedCurrency() == currency && fragment.isReady && setup(it).csvSetupContinue.isEnabled
                }
                if (currency == "XXX") {
                    scenario.onActivity { activity ->
                        assertThat(setup(activity).AccountTable.Currency.selectedItem.toString())
                            .isEqualTo(activity.getString(R.string.csv_no_currency))
                        assertThat(setup(activity).csvSettingsHint.text.toString())
                            .isEqualTo(activity.getString(R.string.csv_no_currency_hint))
                    }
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
                var cancelled: AlertDialog? = null
                scenario.onActivity {
                    cancelled = ShadowDialog.getLatestDialog() as AlertDialog
                    cancelled.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                }
                awaitCondition { cancelled?.isShowing == false }
                assertThat(repository.findAnyOpenByLabel("New file account")).isNull()
                scenario.onActivity { it.findViewById<View>(R.id.csvReviewImport).performClick() }
                scenario.onActivity {
                    (ShadowDialog.getLatestDialog() as AlertDialog)
                        .getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                awaitCondition { repository.findAnyOpenByLabel("New file account") != null }
                val created = checkNotNull(repository.findAnyOpenByLabel("New file account"))
                awaitCondition {
                    runBlocking {
                        repository.loadTransactions(created).size == 1 && repository.loadTransactions(existing).size == 1
                    }
                }
                fun awaitDuplicateSummary(title: Int, skipped: Int) {
                    awaitCondition { activity ->
                        val result = activity.supportFragmentManager.findFragmentByTag("MESSAGE") as? DialogFragment
                        result?.dialog?.isShowing == true
                    }
                    scenario.onActivity { activity ->
                        val result = activity.supportFragmentManager.findFragmentByTag("MESSAGE") as DialogFragment
                        assertThat(result.requireArguments().getCharSequence("message").toString())
                            .contains(activity.getString(R.string.csv_duplicates_skipped, skipped))
                        assertThat(result.requireArguments().getCharSequence("title").toString())
                            .isEqualTo(activity.getString(title))
                        (result.requireDialog() as AlertDialog).getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
                    }
                    awaitCondition { it.supportFragmentManager.findFragmentByTag("MESSAGE") == null }
                }
                awaitDuplicateSummary(R.string.csv_some_duplicates_title, 1)
                scenario.onActivity { it.findViewById<View>(R.id.csvReviewImport).performClick() }
                scenario.onActivity {
                    (ShadowDialog.getLatestDialog() as AlertDialog)
                        .getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                awaitDuplicateSummary(R.string.csv_all_duplicates_title, 3)
                assertThat(repository.loadAccount(created)!!.currency).isEqualTo(currency)
                assertThat(repository.findAnyOpenByLabel("Existing file account")).isEqualTo(existing)
                runBlocking {
                    val newTransaction = repository.loadTransactions(created).single()
                    val existingTransaction = repository.loadTransactions(existing).single()
                    assertThat(newTransaction.comment).isEqualTo("First")
                    val expected = if (currency == "XXX") BigDecimal("12.34567890") else BigDecimal("12.50")
                    assertThat(Money(currencyContext[currency], newTransaction.amount).amountMajor)
                        .isEquivalentAccordingToCompareTo(expected)
                    assertThat(existingTransaction.comment).isEqualTo("Second")
                    assertThat(existingTransaction.amount).isEqualTo(if (currency == "XXX") 10000000000L else 3L)
                }
            }
        } finally {
            file.delete()
        }
    }
}
