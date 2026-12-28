package com.maxaseel.mybudgetpro.activity

import android.content.Intent
import android.content.ContentUris
import android.content.ContentValues
import android.os.Looper
import android.view.View
import android.view.ViewGroup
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
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.TransactionProvider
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

    @Test
    fun additionalNotesCanBeExpandedAndSurviveCollapsing() {
        val account = insertAccount("Additional notes editor")
        val transaction = repository.insertTransaction(accountId = account, amount = -500, comment = "Ready")
        contentResolver.update(
            ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, transaction.id),
            ContentValues().apply {
                put(KEY_COMMENT_2, "الثانية")
                put(KEY_COMMENT_3, "الثالثة")
            }, null, null
        )
        ActivityScenario.launch<ExpenseEdit>(Intent(application, ExpenseEdit::class.java).apply {
            putExtra(KEY_ROWID, transaction.id)
        }).use { scenario ->
            val deadline = System.currentTimeMillis() + 10000
            var loaded = false
            while (System.currentTimeMillis() < deadline && !loaded) {
                shadowOf(Looper.getMainLooper()).idle()
                scenario.onActivity { activity ->
                    loaded = activity.findViewById<EditText>(R.id.Comment).text.toString() == "Ready"
                }
                if (!loaded) Thread.sleep(10)
            }
            assertThat(loaded).isTrue()
            scenario.onActivity { activity ->
                val row = activity.findViewById<View>(R.id.Comment2Row)
                val toggle = activity.findViewById<View>(R.id.AdditionalNotesToggle)
                assertAdditionalNotesPosition(activity)
                assertAdditionalNotesState(activity, expanded = false)
                toggle.performClick()
                assertAdditionalNotesState(activity, expanded = true)
                assertThat(activity.findViewById<EditText>(R.id.Comment2).text.toString()).isEqualTo("الثانية")
                assertThat(activity.findViewById<EditText>(R.id.Comment3).text.toString()).isEqualTo("الثالثة")
                toggle.performClick()
                toggle.performClick()
                assertThat(activity.findViewById<EditText>(R.id.Comment2).text.toString()).isEqualTo("الثانية")
                activity.findViewById<EditText>(R.id.Comment2).setText("الثانية بعد التعديل")
                activity.findViewById<EditText>(R.id.Comment3).setText("الثالثة بعد التعديل")
                toggle.performClick()
                assertThat(row.visibility).isEqualTo(View.GONE)
                val save = activity.findViewById<View>(R.id.fab)
                assertThat(save.isEnabled).isTrue()
                save.performClick()
            }
            val savedDeadline = System.currentTimeMillis() + 10000
            var saved = false
            while (System.currentTimeMillis() < savedDeadline && !saved) {
                shadowOf(Looper.getMainLooper()).idle()
                saved = contentResolver.query(
                    ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, transaction.id),
                    arrayOf(KEY_COMMENT_2, KEY_COMMENT_3), null, null, null
                )!!.use { cursor ->
                    cursor.moveToFirst() && cursor.getString(0) == "الثانية بعد التعديل" &&
                        cursor.getString(1) == "الثالثة بعد التعديل"
                }
                if (!saved) Thread.sleep(10)
            }
            assertThat(saved).isTrue()
        }
    }

    private fun assertAdditionalNotesPosition(activity: ExpenseEdit) {
        val table = activity.findViewById<ViewGroup>(R.id.Table)
        val commentIndex = table.indexOfChild(activity.findViewById(R.id.CommentRow))
        val followingRows = listOf(
            R.id.AdditionalNotesRow, R.id.Comment2Row, R.id.Comment3Row, R.id.DateAmountRow
        )
        followingRows.forEachIndexed { index, id ->
            assertThat(table.indexOfChild(activity.findViewById(id))).isEqualTo(commentIndex + index + 1)
        }
    }

    private fun assertAdditionalNotesState(activity: ExpenseEdit, expanded: Boolean) {
        val visibility = if (expanded) View.VISIBLE else View.GONE
        assertThat(activity.findViewById<View>(R.id.Comment2Row).visibility).isEqualTo(visibility)
        assertThat(activity.findViewById<View>(R.id.Comment3Row).visibility).isEqualTo(visibility)
        val description = if (expanded) R.string.hide_additional_notes else R.string.show_additional_notes
        assertThat(activity.findViewById<View>(R.id.AdditionalNotesToggle).contentDescription.toString())
            .isEqualTo(activity.getString(description))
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
