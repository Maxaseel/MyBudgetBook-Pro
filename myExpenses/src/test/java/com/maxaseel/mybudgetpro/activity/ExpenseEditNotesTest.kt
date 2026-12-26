package com.maxaseel.mybudgetpro.activity

import android.content.Intent
import android.os.Looper
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.findAnyOpenByLabel
import com.maxaseel.mybudgetpro.db2.loadTransactions
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.io.CSVParser
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.viewmodel.TestImportDataViewModel
import kotlinx.coroutines.runBlocking
import org.apache.commons.csv.CSVFormat
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ExpenseEditNotesTest : BaseTestWithRepository() {
    @Test
    fun importedArabicStatementNoteIsShownWhenEditing() {
        val csv = "٨/١٢/٢٠٢٦;اسم تجريبي;202695817825;النقل;العمليات;Notes CSV test;-٥.٠٠٠;\"000١٢٣\nسطر آخر\""
        val records = CSVFormat.DEFAULT.withDelimiter(';').parse(csv.reader()).use { it.records }
        val mapping = intArrayOf(R.string.date, R.string.payer_or_payee, R.string.reference_number,
            R.string.category, R.string.subcategory, R.string.account, R.string.amount, R.string.notes)
        val parser = CSVParser(application, records, mapping, QifDateFormat.EU,
            CurrencyUnit.DebugInstance, AccountType.BANK, arabicStatement = true)
        parser.parse()
        val importer = TestImportDataViewModel(application)
        application.appComponent.inject(importer)
        importer.insertAccounts(parser.accounts, CurrencyUnit.DebugInstance, "file:///notes.csv".toUri())
        val transactionId = runBlocking {
            importer.insertTransactions(parser.accounts, CurrencyUnit.DebugInstance, false)
            val account = repository.findAnyOpenByLabel("Notes CSV test")!!
            repository.loadTransactions(account).single().id
        }
        assertEditorFields(transactionId, "000١٢٣\nسطر آخر", "202695817825")
    }

    @Test
    fun storedNoteAndReferenceAreShownWhenEditing() {
        val account = insertAccount("Notes editor")
        val note = "رقم ١٢٣, 456\nالسطر الثاني"
        val transaction = repository.insertTransaction(
            accountId = account, amount = -500, comment = note, referenceNumber = "202695817825"
        )
        assertEditorFields(transaction.id, note, "202695817825")
    }

    private fun assertEditorFields(transactionId: Long, note: String, expectedReference: String) {
        ActivityScenario.launch<ExpenseEdit>(Intent(application, ExpenseEdit::class.java).apply {
            putExtra(KEY_ROWID, transactionId)
        }).use { scenario ->
            var displayed = ""
            var reference = ""
            val deadline = System.currentTimeMillis() + 10000
            while (System.currentTimeMillis() < deadline && displayed != note) {
                shadowOf(Looper.getMainLooper()).idle()
                scenario.onActivity { activity ->
                    displayed = activity.findViewById<EditText>(R.id.Comment).text.toString()
                    reference = activity.findViewById<EditText>(R.id.Number).text.toString()
                }
                if (displayed != note) Thread.sleep(10)
            }
            assertThat(displayed).isEqualTo(note)
            assertThat(reference).isEqualTo(expectedReference)
        }
    }
}
