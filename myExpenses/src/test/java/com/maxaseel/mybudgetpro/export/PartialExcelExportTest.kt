package com.maxaseel.mybudgetpro.export

import android.os.Bundle
import androidx.core.content.FileProvider
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.loadTransactions
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.STATUS_NONE
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_DATE_FORMAT
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_DECIMAL_SEPARATOR
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_DELETE_P
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_DELIMITER
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_ENCODING
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_FILE_NAME
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_FORMAT
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel.Companion.KEY_XLSX_COLUMNS
import java.util.UUID
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.Before
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.apache.commons.csv.CSVFormat
import com.maxaseel.mybudgetpro.preference.PrefKey

@RunWith(RobolectricTestRunner::class)
class PartialExcelExportTest : BaseTestWithRepository() {
    // Robolectric gives each test a different external-files root; AndroidX caches it statically.
    @Before
    @After
    fun clearFileProviderCache() {
        val field = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        val cache = field.get(null) as MutableMap<*, *>
        synchronized(cache) { cache.clear() }
    }

    @Test
    fun partialExportDoesNotDeleteOrMarkTransactionsEvenWhenResetIsRequested() = runBlocking {
        for (deleteRequested in listOf(false, true)) {
            val account = insertAccount("Partial Excel $deleteRequested")
            val transaction = repository.insertTransaction(account, -500, comment = "Keep this")
            val viewModel = ExportViewModel(application)
            application.appComponent.inject(viewModel)
            val args = Bundle().apply {
                putSerializable(KEY_FORMAT, ExportFormat.XLSX)
                putLong(KEY_ROWID, account)
                putBoolean(KEY_DELETE_P, deleteRequested)
                putStringArray(KEY_XLSX_COLUMNS, arrayOf(XlsxColumn.NOTES.name))
                putString(KEY_DATE_FORMAT, "dd/MM/yyyy")
                putChar(KEY_DECIMAL_SEPARATOR, '.')
                putString(KEY_ENCODING, "UTF-8")
                putString(KEY_FILE_NAME, "partial-test-${UUID.randomUUID()}")
            }
            viewModel.startExport(args)
            val result = withTimeout(30000) { viewModel.result.filterNotNull().first() }
            assertThat(result.second).hasSize(1)
            val retained = repository.loadTransactions(account).single()
            assertThat(retained.id).isEqualTo(transaction.id)
            assertThat(retained.status).isEqualTo(STATUS_NONE)
            assertThat(retained.comment).isEqualTo("Keep this")
            result.second.forEach { it.delete() }
        }
    }

    @Test
    fun defaultExcelColumnsExportInOrderAndKeepTransactionsWhenResetIsRequested() = runBlocking {
        val account = insertAccount("Default Excel")
        val transaction = repository.insertTransaction(account, -500, comment = "Keep this")
        val viewModel = ExportViewModel(application)
        application.appComponent.inject(viewModel)
        val args = Bundle().apply {
            putSerializable(KEY_FORMAT, ExportFormat.XLSX)
            putLong(KEY_ROWID, account)
            putBoolean(KEY_DELETE_P, true)
            putString(KEY_DATE_FORMAT, "dd/MM/yyyy")
            putChar(KEY_DECIMAL_SEPARATOR, '.')
            putString(KEY_ENCODING, "UTF-8")
            putString(KEY_FILE_NAME, "default-test-${UUID.randomUUID()}")
        }
        viewModel.startExport(args)
        val result = withTimeout(30000) { viewModel.result.filterNotNull().first() }
        assertThat(result.second).hasSize(1)
        try {
            val stream = application.contentResolver.openInputStream(result.second.single().uri)!!
            ZipInputStream(stream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null && entry.name != "xl/worksheets/sheet1.xml") {
                    entry = zip.nextEntry
                }
                assertThat(entry).isNotNull()
                val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(zip)
                val rows = document.getElementsByTagName("row")
                val headers = (rows.item(0) as org.w3c.dom.Element).getElementsByTagName("c")
                val labels = (0 until headers.length).map { headers.item(it).textContent }
                val expected = listOf(
                    R.string.export_pdf_row_number,
                    R.string.date,
                    R.string.payer_or_payee,
                    R.string.pdf_main_category,
                    R.string.subcategory,
                    R.string.account,
                    R.string.amount,
                    R.string.notes,
                    R.string.reference_number
                ).map(application::getString)
                assertThat(labels).containsExactlyElementsIn(expected).inOrder()
                assertThat(rows.length).isEqualTo(3)
                val firstRow = (rows.item(1) as org.w3c.dom.Element).getElementsByTagName("c")
                assertThat(firstRow.item(0).textContent).isEqualTo("1")
                val numberCell = firstRow.item(0) as org.w3c.dom.Element
                assertThat(numberCell.getAttribute("t")).isEqualTo("n")
                val totalRow = (rows.item(2) as org.w3c.dom.Element).getElementsByTagName("c")
                assertThat(totalRow.item(0).textContent)
                    .isEqualTo(application.getString(R.string.export_xlsx_total))
            }
            val retained = repository.loadTransactions(account).single()
            assertThat(retained.id).isEqualTo(transaction.id)
            assertThat(retained.status).isEqualTo(STATUS_NONE)
        } finally {
            result.second.forEach { it.delete() }
        }
    }

    @Test
    fun csvExportAlwaysSeparatesCategoriesRegardlessOfOldPreference() = runBlocking {
        val account = insertAccount("CSV categories")
        val root = writeCategory("النقل")
        val child = writeCategory("أبو محمد", root)
        repository.insertTransaction(account, -500, categoryId = child, comment = "Keep this")
        val previous = prefHandler.getBoolean(PrefKey.CSV_EXPORT_SPLIT_CATEGORIES, false)
        try {
            for (setting in listOf(false, true)) {
                prefHandler.putBoolean(PrefKey.CSV_EXPORT_SPLIT_CATEGORIES, setting)
                val viewModel = ExportViewModel(application)
                application.appComponent.inject(viewModel)
                val args = Bundle().apply {
                    putSerializable(KEY_FORMAT, ExportFormat.CSV)
                    putLong(KEY_ROWID, account)
                    putString(KEY_DATE_FORMAT, "dd/MM/yyyy")
                    putChar(KEY_DECIMAL_SEPARATOR, '.')
                    putChar(KEY_DELIMITER, ';')
                    putString(KEY_ENCODING, "UTF-8")
                    putString(KEY_FILE_NAME, "category-test-${UUID.randomUUID()}")
                }
                viewModel.startExport(args)
                val result = withTimeout(30000) { viewModel.result.filterNotNull().first() }
                assertThat(result.second).hasSize(1)
                val rows = application.contentResolver.openInputStream(result.second.single().uri)!!.reader().use {
                    CSVFormat.DEFAULT.withDelimiter(';').parse(it).records
                }
                val main = rows.first().toList().indexOf(application.getString(com.maxaseel.mybudgetpro.R.string.pdf_main_category))
                assertThat(main).isAtLeast(0)
                assertThat(rows.first()[main + 1]).isEqualTo(application.getString(com.maxaseel.mybudgetpro.R.string.subcategory))
                assertThat(rows[1][main]).isEqualTo("النقل")
                assertThat(rows[1][main + 1]).isEqualTo("أبو محمد")
                assertThat(rows[1].toList()).contains("Keep this")
                result.second.forEach { it.delete() }
            }
        } finally {
            prefHandler.putBoolean(PrefKey.CSV_EXPORT_SPLIT_CATEGORIES, previous)
        }
    }
}
