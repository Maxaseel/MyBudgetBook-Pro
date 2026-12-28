package com.maxaseel.mybudgetpro.io

import android.net.Uri
import android.os.Looper
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.loadTransactions
import com.maxaseel.mybudgetpro.db2.saveCategory
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.fragment.statementCategoryPath
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model2.Category
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.viewmodel.AccountConfiguration
import com.maxaseel.mybudgetpro.viewmodel.CsvImportViewModel
import java.io.File
import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BankStatementImportTest : BaseTestWithRepository() {
    private val header = "المدين\tالدائن\tالرصيد\tحالته\tالمستند\tالرقم\tالتاريخ\tملاحظات"
    private val mapping = intArrayOf(R.string.date, R.string.payer_or_payee, R.string.reference_number,
        R.string.category, R.string.subcategory, R.string.discard, R.string.amount, R.string.notes,
        R.string.notes_2, R.string.discard)

    private fun <T> await(live: LiveData<Result<T>>): Result<T> {
        var result: Result<T>? = null
        val observer = Observer<Result<T>> { result = it }
        live.observeForever(observer)
        try {
            val deadline = System.currentTimeMillis() + 20000
            while (result == null && System.currentTimeMillis() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10)
            }
            return checkNotNull(result) { "Import did not finish" }
        } finally {
            live.removeObserver(observer)
        }
    }

    @Test
    fun rejectsUnreviewedRowsAndImportsCorrectedDataIntoChosenAccount() = runBlocking {
        val account = insertAccount("Statement target")
        val original = "نص لا يحتوي الاسم أو رقم الإكسبرس"
        val file = File.createTempFile("statement-", ".csv", application.cacheDir)
        file.writeText("$header\n165,000\t0\t0\t \tقبض\t2522575\t2026-12-23\t$original")
        try {
            val uri = Uri.fromFile(file)
            val handle = SavedStateHandle()
            val viewModel = CsvImportViewModel(application, handle)
            application.appComponent.inject(viewModel)
            val parsed = await(viewModel.parseFile(uri, ';', "UTF-8", "النقل", "Statement target", account, true))
            assertThat(parsed.isSuccess).isTrue()
            assertThat(viewModel.bankStatement).isTrue()
            assertThat(viewModel.dataFlow.value[1][9]).isEqualTo(original)
            val config = AccountConfiguration(account, currencyContext.homeCurrencyString, AccountType.BANK)
            fun import() = viewModel.importData(viewModel.dataFlow.value.drop(1), mapping,
                QifDateFormat.EU, false, config, uri, ignoreExistingTransactions = true)
            assertThat(await(import()).isFailure).isTrue()
            assertThat(repository.loadTransactions(account)).isEmpty()
            viewModel.editStatementCell(1, 1, "يوسف سلمان")
            viewModel.editStatementCell(1, 2, "000123")
            val restored = CsvImportViewModel(application, handle)
            assertThat(restored.dataFlow.value[1][1]).isEqualTo("يوسف سلمان")
            assertThat(restored.dataFlow.value[1][2]).isEqualTo("000123")
            assertThat(await(import()).isSuccess).isTrue()
            val transaction = repository.loadTransactions(account).single()
            assertThat(transaction.payeeName).isEqualTo("يوسف سلمان")
            assertThat(transaction.referenceNumber).isEqualTo("000123")
            val amount = BigDecimal.valueOf(transaction.amount).movePointLeft(
                currencyContext[currencyContext.homeCurrencyString].fractionDigits
            )
            assertThat(amount.compareTo(BigDecimal("-165000"))).isEqualTo(0)
            assertThat(transaction.comment).isEqualTo("2522575")
            assertThat(transaction.comment2).isEqualTo(original)
            assertThat(transaction.categoryPath).isEqualTo("النقل")
        } finally {
            file.delete()
        }
    }

    @Test
    fun changedSourceClearsSelectionsAndEditsAfterRecreation() {
        val account = insertAccount("Changed statement")
        val file = File.createTempFile("statement-changed-", ".csv", application.cacheDir)
        file.writeText("$header\n1\t0\t0\t \tقبض\t1\t2026-12-23\tباسم سارة حوالة من شخص /الاكسبرس 123")
        try {
            val handle = SavedStateHandle()
            val viewModel = CsvImportViewModel(application, handle)
            application.appComponent.inject(viewModel)
            assertThat(await(viewModel.parseFile(Uri.fromFile(file), ';', "UTF-8", "النقل", "Changed statement", account)).isSuccess).isTrue()
            viewModel.editStatementCell(1, 1, "اسم معدل")
            file.appendText("\n2\t0\t0\t \tقبض\t2\t2026-12-23\tباسم علي حوالة من شخص /الإكسبرس 456")
            val restored = CsvImportViewModel(application, handle)
            assertThat(restored.bankSourceChanged).isTrue()
            assertThat(restored.selectedRows.toList()).containsExactly(false, false, false)
            assertThat(restored.dataFlow.value[1][1]).isEqualTo("سارة")
        } finally {
            file.delete()
        }
    }

    @Test
    fun failedNewParseDoesNotLeavePreviousRowsAvailableForImport() {
        val account = insertAccount("Parse retry")
        val file = File.createTempFile("statement-retry-", ".csv", application.cacheDir)
        file.writeText("$header\n1\t0\t0\t \tقبض\t1\t2026-12-23\tباسم سارة حوالة من شخص /الاكسبرس 123")
        try {
            val handle = SavedStateHandle()
            val viewModel = CsvImportViewModel(application, handle)
            application.appComponent.inject(viewModel)
            val uri = Uri.fromFile(file)
            assertThat(await(viewModel.parseFile(uri, ';', "UTF-8", "النقل", "Parse retry", account)).isSuccess).isTrue()
            assertThat(viewModel.dataFlow.value).hasSize(2)
            file.writeText("$header\nmalformed")
            assertThat(await(viewModel.parseFile(uri, ';', "UTF-8", "النقل", "Parse retry", account)).isFailure).isTrue()
            assertThat(viewModel.dataFlow.value).isEmpty()
            assertThat(viewModel.selectedRows).isEmpty()
            val restored = CsvImportViewModel(application, handle)
            assertThat(restored.bankSourceUnavailable).isTrue()
            assertThat(restored.dataFlow.value).isEmpty()
            assertThat(restored.selectedRows).isEmpty()
        } finally {
            file.delete()
        }
    }

    @Test
    fun selectedSubcategoryUsesConfiguredSeparatorAndExistingCategory() = runBlocking {
        val account = insertAccount("Category statement")
        val parent = repository.saveCategory(Category(label = "النقل"))!!
        val child = repository.saveCategory(Category(label = "فرعي", parentId = parent))!!
        val unsafe = repository.saveCategory(Category(label = "جزء:ثان", parentId = parent))!!
        val oldSeparator = prefHandler.getString(PrefKey.CSV_EXPORT_CATEGORY_SEPARATOR)
        val file = File.createTempFile("statement-category-", ".csv", application.cacheDir)
        file.writeText("$header\n1\t0\t0\t \tقبض\t1\t2026-12-23\tباسم سارة حوالة من شخص /الاكسبرس 123")
        try {
            prefHandler.putString(PrefKey.CSV_EXPORT_CATEGORY_SEPARATOR, ":")
            val category = statementCategoryPath(repository, child, ":")
            assertThat(category).isEqualTo("النقل:فرعي")
            assertThat(statementCategoryPath(repository, unsafe, ":")).isNull()
            val viewModel = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(viewModel)
            val uri = Uri.fromFile(file)
            assertThat(await(viewModel.parseFile(uri, ';', "UTF-8", category!!, "Category statement", account)).isSuccess).isTrue()
            val config = AccountConfiguration(account, currencyContext.homeCurrencyString, AccountType.BANK)
            assertThat(await(viewModel.importData(viewModel.dataFlow.value.drop(1), mapping,
                QifDateFormat.EU, false, config, uri, ignoreExistingTransactions = true)).isSuccess).isTrue()
            assertThat(repository.loadTransactions(account).single().categoryPath).isEqualTo("النقل > فرعي")
        } finally {
            prefHandler.putString(PrefKey.CSV_EXPORT_CATEGORY_SEPARATOR, oldSeparator)
            file.delete()
        }
    }
}
