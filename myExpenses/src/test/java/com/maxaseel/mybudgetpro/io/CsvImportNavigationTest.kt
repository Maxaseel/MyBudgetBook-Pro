package com.maxaseel.mybudgetpro.io

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.viewpager2.widget.ViewPager2
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.databinding.ImportCsvParseBinding
import com.maxaseel.mybudgetpro.fragment.CsvImportParseFragment
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class CsvImportNavigationTest : BaseTestWithRepository() {
    @Test
    fun arabicExportLetsTheUserChooseTheCurrentCurrencyFormat() {
        val file = File.createTempFile("arabic-export-", ".csv", application.cacheDir)
        file.writeText("التاريخ;الاسم;رقم الحوالة;الفئة الرئيسية;فئة فرعية;الحساب;المبلغ;ملاحظات\n" +
            "15/12/2017;اسم;;;;حساب;1.234;ملاحظة")
        try {
            ActivityScenario.launch<CsvImportActivity>(
                Intent(application, CsvImportActivity::class.java)
            ).use { scenario ->
                fun setup(activity: CsvImportActivity) = ImportCsvParseBinding.bind(
                    activity.findViewById<View>(R.id.csvSetupScroll).parent as View
                )
                scenario.onActivity { activity ->
                    val fragment = activity.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                    fragment.uri = Uri.fromFile(file)
                    fragment.filenameEditText.setText(file.name)
                    setup(activity).csvSetupContinue.performClick()
                }
                val deadline = System.currentTimeMillis() + 20000
                var ready = false
                while (!ready && System.currentTimeMillis() < deadline) {
                    shadowOf(Looper.getMainLooper()).idle()
                    scenario.onActivity { ready = setup(it).Table.visibility == View.VISIBLE }
                    if (!ready) Thread.sleep(10)
                }
                assertThat(ready).isTrue()
                scenario.onActivity { activity ->
                    val fragment = activity.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                    val spinner = setup(activity).csvAmountFormat
                    assertThat(spinner.isEnabled).isTrue()
                    assertThat(spinner.selectedItemPosition).isEqualTo(0)
                    spinner.setSelection(3)
                    assertThat(fragment.amountFormat).isEqualTo(CsvAmountFormat.CURRENCY_DISPLAY)
                }
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun systemBackReturnsThroughImportSteps() = exerciseBack(toolbar = false)

    @Test
    fun toolbarBackReturnsThroughImportSteps() = exerciseBack(toolbar = true)

    @Suppress("LongMethod")
    private fun exerciseBack(toolbar: Boolean) {
        val account = insertAccount("Navigation account")
        val file = File.createTempFile("import-navigation-", ".csv", application.cacheDir)
        file.writeText("Date;Amount;Notes\n12/12/2026;25;Example")
        val uri = Uri.fromFile(file)
        val replacement = File.createTempFile("import-replacement-", ".csv", application.cacheDir)
        replacement.writeText("Date;Amount;Notes\n12/12/2026;75;Replacement")
        val replacementUri = Uri.fromFile(replacement)
        try {
            ActivityScenario.launch<CsvImportActivity>(
                Intent(application, CsvImportActivity::class.java)
            ).use { scenario ->
                fun setup(activity: CsvImportActivity) = ImportCsvParseBinding.bind(
                    activity.findViewById<View>(R.id.csvSetupScroll).parent as View
                )
                fun fragment(activity: CsvImportActivity) =
                    activity.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                fun back(activity: CsvImportActivity) {
                    if (toolbar) assertThat(activity.dispatchCommand(android.R.id.home, null)).isTrue()
                    else activity.onBackPressedDispatcher.onBackPressed()
                }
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
                    val ui = setup(activity)
                    fragment(activity).uri = uri
                    fragment(activity).filenameEditText.setText(file.name)
                    ui.csvFileSearch.setText("statement")
                    ui.csvFolderFiles.addView(TextView(activity).apply { tag = "previous-file" })
                    ui.csvSetupContinue.performClick()
                }
                awaitCondition { setup(it).Table.visibility == View.VISIBLE }
                scenario.onActivity { activity ->
                    assertThat(setup(activity).csvAmountFormat.isEnabled).isTrue()
                    assertThat(setup(activity).csvAmountFormat.selectedItemPosition).isEqualTo(0)
                    back(activity)
                    assertThat(activity.isFinishing).isFalse()
                    assertThat(setup(activity).csvFileStep.visibility).isEqualTo(View.VISIBLE)
                    assertThat(setup(activity).Table.visibility).isEqualTo(View.GONE)
                    assertThat(fragment(activity).uri).isEqualTo(uri)
                    assertThat(setup(activity).csvFileSearch.text.toString()).isEqualTo("statement")
                    assertThat(setup(activity).csvFolderFiles.findViewWithTag<View>("previous-file")).isNotNull()
                    fragment(activity).uri = replacementUri
                    fragment(activity).filenameEditText.setText(replacement.name)
                    setup(activity).csvSetupContinue.performClick()
                }
                awaitCondition { setup(it).Table.visibility == View.VISIBLE }
                awaitCondition { setup(it).AccountTable.Account.adapter.count > 0 }
                scenario.onActivity { activity ->
                    val ui = setup(activity)
                    val accounts = ui.AccountTable.Account
                    accounts.setSelection((0 until accounts.adapter.count).first { accounts.adapter.getItemId(it) == account })
                    ui.Delimiter.setSelection(1)
                }
                awaitCondition { fragment(it).getSelectedAccountId() == account && fragment(it).isReady }
                scenario.onActivity { setup(it).csvSetupContinue.performClick() }
                awaitCondition { it.findViewById<ViewPager2>(R.id.viewPager).currentItem == 1 }
                scenario.onActivity { activity ->
                    val model = ViewModelProvider(activity)[CsvImportViewModel::class.java]
                    assertThat(model.uri).isEqualTo(replacementUri)
                    assertThat(model.dataFlow.value[1][1]).isEqualTo("75")
                    back(activity)
                }
                awaitCondition { it.findViewById<ViewPager2>(R.id.viewPager).currentItem == 0 }
                scenario.onActivity { activity ->
                    assertThat(setup(activity).Table.visibility).isEqualTo(View.VISIBLE)
                    back(activity)
                    assertThat(setup(activity).csvFileStep.visibility).isEqualTo(View.VISIBLE)
                    assertThat(fragment(activity).uri).isEqualTo(replacementUri)
                    back(activity)
                    assertThat(activity.isFinishing).isTrue()
                }
            }
        } finally {
            file.delete()
            replacement.delete()
        }
    }

    @Test
    fun restoredSettingsStepReturnsToFileSelection() {
        val file = File.createTempFile("import-restored-", ".csv", application.cacheDir)
        file.writeText("Date;Amount;Notes\n12/12/2026;25;Example")
        val uri = Uri.fromFile(file)
        try {
            ActivityScenario.launch<CsvImportActivity>(
                Intent(application, CsvImportActivity::class.java)
            ).use { scenario ->
                fun setup(activity: CsvImportActivity) = ImportCsvParseBinding.bind(
                    activity.findViewById<View>(R.id.csvSetupScroll).parent as View
                )
                fun awaitSettings() {
                    val deadline = System.currentTimeMillis() + 20000
                    var ready = false
                    while (!ready && System.currentTimeMillis() < deadline) {
                        shadowOf(Looper.getMainLooper()).idle()
                        scenario.onActivity { ready = setup(it).Table.visibility == View.VISIBLE }
                        if (!ready) Thread.sleep(10)
                    }
                    assertThat(ready).isTrue()
                }
                scenario.onActivity { activity ->
                    val fragment = activity.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                    fragment.uri = uri
                    fragment.filenameEditText.setText(file.name)
                    setup(activity).csvSetupContinue.performClick()
                }
                awaitSettings()
                scenario.recreate()
                awaitSettings()
                scenario.onActivity { activity ->
                    activity.onBackPressedDispatcher.onBackPressed()
                    assertThat(activity.isFinishing).isFalse()
                    assertThat(setup(activity).csvFileStep.visibility).isEqualTo(View.VISIBLE)
                    val fragment = activity.supportFragmentManager.findFragmentByTag("f0") as CsvImportParseFragment
                    assertThat(fragment.uri).isEqualTo(uri)
                }
            }
        } finally {
            file.delete()
        }
    }
}
