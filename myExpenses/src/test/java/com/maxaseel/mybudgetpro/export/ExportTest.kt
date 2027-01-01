/*   This file is part of My Expenses.
 *   My Expenses is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU General Public License as published by
 *   the Free Software Foundation, either version 3 of the License, or
 *   (at your option) any later version.
 *
 *   My Expenses is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU General Public License for more details.
 *
 *   You should have received a copy of the GNU General Public License
 *   along with My Expenses.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.maxaseel.mybudgetpro.export

import android.content.Context
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Expect
import com.google.gson.JsonParser
import java.io.File
import java.io.FileReader
import java.io.IOException
import java.math.BigDecimal
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import org.apache.commons.text.translate.UnicodeEscaper
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.QuoteMode
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.addAttachments
import com.maxaseel.mybudgetpro.db2.createSplitTransaction
import com.maxaseel.mybudgetpro.db2.entities.Transaction
import com.maxaseel.mybudgetpro.db2.findAnyOpenByLabel
import com.maxaseel.mybudgetpro.db2.loadTransactions
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.db2.findPaymentMethod
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.insertTransfer
import com.maxaseel.mybudgetpro.db2.markAsExported
import com.maxaseel.mybudgetpro.db2.requireParty
import com.maxaseel.mybudgetpro.db2.saveTagsForTransaction
import com.maxaseel.mybudgetpro.db2.writeTag
import com.maxaseel.mybudgetpro.export.AbstractExporter.Companion.UTF_8_BOM
import com.maxaseel.mybudgetpro.io.CSVParser
import com.maxaseel.mybudgetpro.io.CsvAmountFormat
import com.maxaseel.mybudgetpro.fragment.hasCsvNotesHeader
import com.maxaseel.mybudgetpro.fragment.matchCsvHeader
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.export.qif.QifBufferedReader
import com.maxaseel.mybudgetpro.export.qif.QifParser
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.viewmodel.TestImportDataViewModel
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.model.canResetAfterExport
import com.maxaseel.mybudgetpro.model.shouldMarkExported
import com.maxaseel.mybudgetpro.provider.filter.AndCriterion
import com.maxaseel.mybudgetpro.provider.filter.ExportTextCriterion
import com.maxaseel.mybudgetpro.provider.filter.ExportTextField
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_BANK
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_CASH
import com.maxaseel.mybudgetpro.model.PreDefinedPaymentMethod
import com.maxaseel.mybudgetpro.model.generateUuid
import com.maxaseel.mybudgetpro.dialog.exportPeriodCriterion
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.provider.filter.CategoryCriterion
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.util.toEpoch
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.AmountDisplay
import com.maxaseel.mybudgetpro.util.formatter

@RunWith(RobolectricTestRunner::class)
class ExportTest : BaseTestWithRepository() {
    private val openingBalance = 100L
    private val expense1 = -10L

    // status cleared
    private val expense2 = -20L
    private val income1 = 30L
    private val income2 = 40L
    private val transferP = 50L

    // status reconciled
    private val transferN = 60L
    private val expense3 = -100L
    private val income3 = 100L
    private val split1 = 70L
    private val part1 = 40L
    private val part2 = 30L

    private var catForFilter = 0L

    @Suppress("DEPRECATION")
    private val base = LocalDateTime.of(2017, 12, 15, 12, 0, 0)
    private val date: String = base.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    private val csvDate = "15\u200F/12\u200F/2017"
    private val time: String = base.format(DateTimeFormatter.ofPattern("HH:mm"))

    private lateinit var outFile: File
    private val uuidList: MutableList<String> = mutableListOf()

    private val cheque: Long
        get() = repository.findPaymentMethod(PreDefinedPaymentMethod.CHEQUE.name)!!

    @Before
    fun setUp() {
        outFile = File(context.cacheDir, FILE_NAME)
    }

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule
    val expect: Expect = Expect.create()

    private fun insertData1(): Account {
        val tag1Id = repository.writeTag("Tag One")
        val tag2Id = repository.writeTag("Tags, Tags, Tags")
        val account1 = buildAccount1()
        val account2 = buildAccount2()
        val cat1Id = writeCategory("Main")
        val cat2Id = writeCategory("Sub", cat1Id)
        val cat3Id = writeCategory("Sub2", cat1Id)
        catForFilter = writeCategory("Sub3", cat1Id)
        var op = repository.insertTransaction(
            accountId = account1.id,
            amount = expense1,
            methodId = cheque,
            crStatus = CrStatus.CLEARED,
            referenceNumber = "1",
            date = base
        ).data
        uuidList.add(op.uuid)
        repository.saveTagsForTransaction(longArrayOf(tag1Id, tag2Id), op.id)
        op = repository.insertTransaction(
            accountId = account1.id,
            amount = expense2,
            categoryId = cat1Id,
            methodId = cheque,
            payeeId = repository.requireParty("N.N."),
            crStatus = CrStatus.UNRECONCILED,
            referenceNumber = "2",
            date = base.plusSeconds(1)
        ).data
        uuidList.add(op.uuid)
        op = repository.insertTransaction(
            accountId = account1.id,
            amount = income1,
            categoryId = cat2Id,
            date = base.plusSeconds(2)
        ).data
        uuidList.add(op.uuid)
        repository.addAttachments(op.id, listOf(Uri.parse("file:///sdcard/picture.png")))
        op = repository.insertTransaction(
            accountId = account1.id,
            amount = income2,
            categoryId = cat2Id,
            comment = "Note for myself with \"quote\"",
            date = base.plusSeconds(3)
        ).data
        uuidList.add(op.uuid)
        var transfer = repository.insertTransfer(
            accountId = account1.id,
            transferAccountId = account2.id,
            categoryId = null,
            amount = transferP,
            date = base.plusSeconds(4),
            crStatus = CrStatus.RECONCILED
        )
        uuidList.add(transfer.data.uuid)
        transfer = repository.insertTransfer(
            accountId = account1.id,
            transferAccountId = account2.id,
            amount = -transferN,
            date = base.plusSeconds(5),
            categoryId = null
        )
        uuidList.add(transfer.data.uuid)
        val splitDate = base.plusSeconds(6).toEpoch()
        val split = repository.createSplitTransaction(
            Transaction(
                accountId = account1.id,
                amount = split1,
                categoryId = SPLIT_CATID,
                date = splitDate,
                payeeId = repository.requireParty("N.N."),
                uuid = generateUuid()
            ),
            listOf(
                Transaction(
                    accountId = account1.id,
                    amount = part1,
                    categoryId = cat3Id,
                    date = splitDate,
                    uuid = generateUuid()
                ),
                Transaction(
                    accountId = account1.id,
                    amount = part2,
                    date = splitDate,
                    categoryId = catForFilter,
                    uuid = generateUuid()
                )
            )
        )
        repository.saveTagsForTransaction(
            longArrayOf(tag1Id, tag2Id),
            split.splitParts!![1].data.id
        )

        uuidList.add(split.splitParts[0].data.uuid)
        uuidList.add(split.splitParts[1].data.uuid)
        uuidList.add(split.data.uuid)
        return account1
    }

    private fun insertData2(account: Account) {
        repository.insertTransaction(
            accountId = account.id,
            amount = expense3,
            methodId = cheque,
            comment = "Expense inserted after first export",
            referenceNumber = "3",
            crStatus = CrStatus.UNRECONCILED,
            date = base
        )
        repository.insertTransaction(
            accountId = account.id,
            amount = income3,
            comment = "Income inserted after first export",
            crStatus = CrStatus.UNRECONCILED,
            date = base.plusSeconds(1),
            payeeId = repository.requireParty("N.N.")
        )
    }

    private fun buildAccount1() = Account(
        label = "Account 1",
        currency = CurrencyUnit.DebugInstance.code,
        openingBalance = openingBalance,
        type = repository.findAccountType(PREDEFINED_NAME_BANK)!!
    ).createIn(repository)

    private fun buildAccount2() = Account(
        label = "Account 2",
        currency = CurrencyUnit.DebugInstance.code,
        openingBalance = openingBalance,
        type = repository.findAccountType(PREDEFINED_NAME_CASH)!!
    ).createIn(repository)

    private fun insertData3(): Pair<Account, Account> {
        val account1 = buildAccount1()
        val account2 = buildAccount2()
        repository.insertTransaction(
            accountId = account1.id,
            amount = expense1,
            methodId = cheque,
            crStatus = CrStatus.CLEARED,
            referenceNumber = "1",
            date = base
        )
        repository.insertTransaction(
            accountId = account2.id,
            amount = expense1,
            methodId = cheque,
            crStatus = CrStatus.CLEARED,
            referenceNumber = "1",
            date = base
        )
        return account1 to account2
    }

    private fun insertData4(): Account {
        val account = buildAccount1()
        val transferAccount = buildAccount2()
        val cat1Id = writeCategory("A")
        val cat2Id = writeCategory("B", cat1Id)
        val cat3Id = writeCategory("C", cat2Id)
        repository.insertTransaction(
            accountId = account.id,
            amount = income1,
            categoryId = cat1Id,
            date = base
        )
        repository.insertTransaction(
            accountId = account.id,
            amount = income1,
            categoryId = cat2Id,
            date = base.plusSeconds(1)
        )
        repository.insertTransaction(
            accountId = account.id,
            amount = income1,
            categoryId = cat3Id,
            date = base.plusSeconds(2)
        )
        repository.insertTransaction(
            accountId = account.id,
            amount = expense1,
            date = base.plusSeconds(3)
        )
        repository.insertTransfer(
            accountId = account.id,
            transferAccountId = transferAccount.id,
            amount = transferP,
            categoryId = null,
            date = base.plusSeconds(4)
        )
        return account
    }

    @Test
    fun testExportQIF() {
        val linesQIF = arrayOf(
            "!Account",
            "NAccount 1",
            "TBank",
            "^",
            "!Type:Bank",
            "D$date",
            "T-0.10",
            "C*",
            "N1",
            "^",
            "D$date",
            "T-0.20",
            "LMain",
            "PN.N.",
            "N2",
            "^",
            "D$date",
            "T0.30",
            "LMain:Sub",
            "^",
            "D$date",
            "T0.40",
            "MNote for myself with \"quote\"",
            "LMain:Sub",
            "^",
            "D$date",
            "T0.50",
            "L[Account 2]",
            "CX",
            "^",
            "D$date",
            "T-0.60",
            "L[Account 2]",
            "^",
            "D$date",
            "T0.70",
            "LMain:Sub2",
            "PN.N.",
            "SMain:Sub2",
            "$0.40",
            "SMain:Sub3",
            "$0.30",
            "^"
        )
        expect.that(
            exportAll(
                insertData1(),
                ExportFormat.QIF
            ).isSuccess
        ).isTrue()
        compare(linesQIF)
    }

    @Test
    fun csvNotesSurviveExportAndDatabaseImport() {
        val account = buildAccount1()
        val note = "  ملاحظات، \"نص\";\nالسطر الثاني  "
        repository.insertTransaction(accountId = account.id, amount = -1300, comment = note, date = base)
        expect.that(exportAll(account, ExportFormat.CSV, withAccountColumn = true).isSuccess).isTrue()
        val records = outFile.reader().use { CSVFormat.DEFAULT.withDelimiter(';').parse(it).records }
        val fields = intArrayOf(R.string.account, R.string.split_transaction, R.string.date, R.string.payer_or_payee,
            R.string.income, R.string.expense, R.string.category, R.string.notes)
        val parser = CSVParser(context, records.drop(1), fields, QifDateFormat.EU,
            CurrencyUnit.DebugInstance, AccountType.BANK)
        parser.parse()
        val imported = parser.accounts.map { it.copy(memo = "Roundtrip imported") }
        expect.that(imported.single().transactions.single().memo).isEqualTo(note)
        val importViewModel = TestImportDataViewModel(application)
        application.appComponent.inject(importViewModel)
        importViewModel.insertAccounts(imported, CurrencyUnit.DebugInstance, "file:///roundtrip.csv".toUri())
        runBlocking {
            importViewModel.insertTransactions(imported, CurrencyUnit.DebugInstance, false)
            val importedAccount = repository.findAnyOpenByLabel("Roundtrip imported")!!
            expect.that(repository.loadTransactions(importedAccount).single().comment).isEqualTo(note)
        }
    }

    @Test
    fun additionalNotesSurviveCsvAndQifExportAndImport() {
        val account = buildAccount1()
        val transaction = repository.insertTransaction(accountId = account.id, amount = -1300, comment = "الأولى", date = base)
        val note2 = "ملاحظة ثانية; \"قيمة\"\nسطر آخر"
        val note3 = "ثالثة 003"
        contentResolver.update(
            ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, transaction.id),
            ContentValues().apply { put(KEY_COMMENT_2, note2); put(KEY_COMMENT_3, note3) }, null, null
        )

        expect.that(exportAll(account, ExportFormat.CSV, withAccountColumn = true).isSuccess).isTrue()
        val records = outFile.reader().use { CSVFormat.DEFAULT.withDelimiter(';').parse(it).records }
        val fields = intArrayOf(R.string.account, R.string.split_transaction, R.string.date, R.string.payer_or_payee,
            R.string.income, R.string.expense, R.string.category, R.string.notes, R.string.notes_2, R.string.notes_3)
        val csv = CSVParser(context, records.drop(1), fields, QifDateFormat.EU,
            CurrencyUnit.DebugInstance, AccountType.BANK)
        csv.parse()
        val imported = csv.accounts.map { it.copy(memo = "Additional notes imported") }
        expect.that(imported.single().transactions.single().memo2).isEqualTo(note2)
        expect.that(imported.single().transactions.single().memo3).isEqualTo(note3)
        val importer = TestImportDataViewModel(application)
        application.appComponent.inject(importer)
        importer.insertAccounts(imported, CurrencyUnit.DebugInstance, "file:///extra-notes.csv".toUri())
        runBlocking {
            importer.insertTransactions(imported, CurrencyUnit.DebugInstance, false)
            val stored = repository.loadTransactions(repository.findAnyOpenByLabel("Additional notes imported")!!).single()
            expect.that(stored.comment2).isEqualTo(note2)
            expect.that(stored.comment3).isEqualTo(note3)
        }

        expect.that(exportAll(account, ExportFormat.QIF).isSuccess).isTrue()
        val qif = outFile.bufferedReader().use { reader ->
            QifParser(QifBufferedReader(reader), QifDateFormat.EU, CurrencyUnit.DebugInstance).apply { parse() }
        }
        val qifTransaction = qif.accounts.flatMap { it.transactions }.single()
        expect.that(qifTransaction.memo2).isEqualTo(note2)
        expect.that(qifTransaction.memo3).isEqualTo(note3)

        expect.that(exportAll(account, ExportFormat.JSON).isSuccess).isTrue()
        val jsonTransaction = JsonParser.parseReader(FileReader(outFile)).asJsonObject
            .getAsJsonArray("transactions").single().asJsonObject
        expect.that(jsonTransaction.get("comment2").asString).isEqualTo(note2)
        expect.that(jsonTransaction.get("comment3").asString).isEqualTo(note3)

        expect.that(exportAll(account, ExportFormat.HTML).isSuccess).isTrue()
        expect.that(outFile.readText()).contains(note3)
        expect.that(exportAll(account, ExportFormat.XLSX).isSuccess).isTrue()
        expect.that(workbookSheet()).contains(note3)

        val rows = File.createTempFile("pdf-extra-notes-", ".jsonl", context.cacheDir)
        try {
            val pdf = PdfExporter(account, currencyContext, null, false, "dd/MM/yyyy", '.', false, defaultPdfColumns)
            expect.that(pdf.exportRows(context, rows).isSuccess).isTrue()
            val entry = org.json.JSONObject(rows.readLines().single())
            expect.that(entry.getString("notes2")).isEqualTo(note2)
            expect.that(entry.getString("notes3")).isEqualTo(note3)
        } finally {
            rows.delete()
        }
    }

    @Test
    fun csvHeaderMapsArabicNotesAndPreservesNumericTextInDatabase() {
        val csv = "Date;Amount;Account;\u200fالملاحظات\u200e;Notes extra\n" +
            "15/12/2017;-12;Notes import;000١٢٣;ignored\n" +
            "16/12/2017;-13;Notes import;\"نص; مع رقم 001\nسطر آخر\";ignored"
        val records = CSVFormat.DEFAULT.withDelimiter(';').parse(csv.reader()).use { it.records }
        val fields = listOf(
            R.string.discard to null, R.string.date to "DATE", R.string.amount to "AMOUNT",
            R.string.account to "ACCOUNT", R.string.notes to "COMMENT"
        )
        val header = records.first().toList()
        expect.that(hasCsvNotesHeader(context, header, fields)).isTrue()
        expect.that(hasCsvNotesHeader(context, records[1].toList(), fields)).isFalse()
        val mapping = header.map {
            fields.getOrNull(matchCsvHeader(context, it, fields))?.first ?: R.string.discard
        }.toIntArray()
        val parser = CSVParser(context, records.drop(1), mapping, QifDateFormat.EU,
            CurrencyUnit.DebugInstance, AccountType.BANK)
        parser.parse()
        val importViewModel = TestImportDataViewModel(application)
        application.appComponent.inject(importViewModel)
        importViewModel.insertAccounts(parser.accounts, CurrencyUnit.DebugInstance, "file:///notes.csv".toUri())
        runBlocking {
            importViewModel.insertTransactions(parser.accounts, CurrencyUnit.DebugInstance, false)
            val importedAccount = repository.findAnyOpenByLabel("Notes import")!!
            expect.that(repository.loadTransactions(importedAccount).map { it.comment })
                .containsExactly("000١٢٣", "نص; مع رقم 001\nسطر آخر")
        }
    }

    @Test
    fun csvDateMarkersSurviveRoundTripAndRejectUnsupportedEncoding() {
        val account = buildAccount1()
        val whenExported = LocalDateTime.of(2024, 11, 1, 10, 30)
        repository.insertTransaction(accountId = account.id, amount = -1300, comment = "Test", date = whenExported)
        val exporter = CsvExporter(account, currencyContext, null, false, "M/d/yyyy", '.',
            "UTF-8", true, ';', false, splitAmount = false)
        expect.that(exporter.export(context, lazyFile, false).isSuccess).isTrue()
        val rows = outFile.reader(Charsets.UTF_8).use { CSVFormat.DEFAULT.withDelimiter(';').parse(it).records }
        expect.that(rows[1][1]).isEqualTo("01\u200F/11\u200F/2024")
        val fields = intArrayOf(R.string.split_transaction, R.string.date, R.string.payer_or_payee, R.string.amount)
        val parser = CSVParser(context, rows.drop(1), fields, QifDateFormat.EU,
            CurrencyUnit.DebugInstance, AccountType.BANK)
        parser.parse()
        val actual = parser.accounts.single().transactions.single().date.toInstant()
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        expect.that(actual).isEqualTo(whenExported.toLocalDate())

        var opened = false
        val incompatible = CsvExporter(account, currencyContext, null, false, "dd/MM/yyyy", '.',
            "ISO-8859-1", true, ';', false)
        val result = incompatible.export(context, lazy {
            opened = true
            Result.success(DocumentFile.fromFile(outFile))
        }, false)
        expect.that(result.isFailure).isTrue()
        expect.that(opened).isFalse()
    }

    @Test
    fun csvFormatsGroupedAmountsWithoutLosingFractionsAndCanReadThemBack() {
        val account = buildAccount1()
        val day = LocalDateTime.of(2024, 11, 1, 10, 30)
        repository.insertTransaction(accountId = account.id, amount = 2000000, comment = "whole", date = day)
        repository.insertTransaction(accountId = account.id, amount = -1234567, comment = "fraction", date = day)
        val exporter = CsvExporter(account, currencyContext, null, false, "dd/MM/yyyy", ',',
            "UTF-8", true, ';', false, splitAmount = false)
        expect.that(exporter.export(context, lazyFile, false).isSuccess).isTrue()
        val rows = outFile.reader().use { CSVFormat.DEFAULT.withDelimiter(';').parse(it).records }
        expect.that(rows.drop(1).map { it[3] }).containsExactly("20.000", "-12.345,67")
        val mapping = intArrayOf(R.string.split_transaction, R.string.date, R.string.payer_or_payee, R.string.amount)
        val parser = CSVParser(context, rows.drop(1), mapping, QifDateFormat.EU,
            CurrencyUnit.DebugInstance, AccountType.BANK, amountFormat = CsvAmountFormat.DOT_GROUPING)
        parser.parse()
        expect.that(parser.accounts.single().transactions.map { it.amount.stripTrailingZeros() })
            .containsExactly(BigDecimal("20000").stripTrailingZeros(), BigDecimal("-12345.67"))
        val ambiguous = CSVParser(context, rows.drop(1).take(1), mapping, QifDateFormat.EU,
            CurrencyUnit.DebugInstance, AccountType.BANK, amountFormat = CsvAmountFormat.AUTOMATIC)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { ambiguous.parse() }
    }

    @Test
    fun csvWithoutCurrencyKeepsEightFractionDigitsAndBothSeparatorChoicesRoundTrip() {
        val account = Account(label = "No currency", currency = "XXX", openingBalance = 0,
            type = repository.findAccountType(PREDEFINED_NAME_BANK)!!).createIn(repository)
        val unit = currencyContext["XXX"]
        expect.that(unit.fractionDigits).isEqualTo(8)
        val day = LocalDateTime.of(2024, 11, 1, 10, 30)
        repository.insertTransaction(accountId = account.id, amount = 2000000000000, comment = "whole", date = day)
        repository.insertTransaction(accountId = account.id, amount = -123456789, comment = "fraction", date = day)
        val mapping = intArrayOf(R.string.split_transaction, R.string.date, R.string.payer_or_payee, R.string.amount)
        for ((separator, format, expected) in listOf(
            Triple(',', CsvAmountFormat.DOT_GROUPING, setOf("20.000", "-1,23456789")),
            Triple('.', CsvAmountFormat.DOT_DECIMAL, setOf("20,000", "-1.23456789"))
        )) {
            val exporter = CsvExporter(account, currencyContext, null, false, "dd/MM/yyyy", separator,
                "UTF-8", true, ';', false, splitAmount = false)
            expect.that(exporter.export(context, lazyFile, false).isSuccess).isTrue()
            val rows = outFile.reader().use { CSVFormat.DEFAULT.withDelimiter(';').parse(it).records }
            expect.that(rows.drop(1).map { it[3] }.toSet()).isEqualTo(expected)
            val parser = CSVParser(context, rows.drop(1), mapping, QifDateFormat.EU,
                unit, AccountType.BANK, amountFormat = format)
            parser.parse()
            expect.that(parser.accounts.single().transactions.map { it.amount.stripTrailingZeros() })
                .containsExactly(BigDecimal("20000").stripTrailingZeros(), BigDecimal("-1.23456789"))
        }
    }

    @Test
    fun csvCustomCurrencyDisplayRoundTripsWithoutRounding() {
        val preferences = context.injector.prefHandler()
        val original = preferences.getString(PrefKey.AMOUNT_DISPLAY)
        val account = Account(label = "Custom currency", currency = "XXX", openingBalance = 0,
            type = repository.findAccountType(PREDEFINED_NAME_BANK)!!).createIn(repository)
        val unit = currencyContext["XXX"]
        repository.insertTransaction(accountId = account.id, amount = -123456789, date = base)
        try {
            val display = AmountDisplay("custom", ".", ",", 0, "ر.س", parentheses = true)
            display.save(preferences)
            for (split in listOf(false, true)) {
                val exporter = CsvExporter(account, currencyContext, null, false, "dd/MM/yyyy", ',',
                    "UTF-8", true, ';', false, splitAmount = split)
                expect.that(exporter.export(context, lazyFile, false).isSuccess).isTrue()
                val records = outFile.reader().use { CSVFormat.DEFAULT.withDelimiter(';').parse(it).records }
                val fields = if (split) {
                    intArrayOf(R.string.split_transaction, R.string.date, R.string.payer_or_payee,
                        R.string.income, R.string.expense)
                } else {
                    intArrayOf(R.string.split_transaction, R.string.date, R.string.payer_or_payee, R.string.amount)
                }
                val amount = if (split) records[1][4] else records[1][3]
                expect.that(amount).contains("1,23456789")
                expect.that(amount).contains("ر.س")
                if (!split) expect.that(amount).startsWith("(")
                for (arabicExport in listOf(false, true)) {
                    val parser = CSVParser(context, records.drop(1), fields, QifDateFormat.EU,
                        unit, AccountType.BANK, arabicStatement = arabicExport,
                        amountFormat = CsvAmountFormat.CURRENCY_DISPLAY,
                        displayAmountFormatter = { display.formatter(it, context) })
                    parser.parse()
                    expect.that(parser.accounts.single().transactions.single().amount)
                        .isEqualTo(BigDecimal("-1.23456789"))
                }
                val incompatible = CSVParser(context, records.drop(1), fields, QifDateFormat.EU,
                    unit, AccountType.BANK, amountFormat = CsvAmountFormat.AUTOMATIC)
                org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { incompatible.parse() }
            }
        } finally {
            preferences.putString(PrefKey.AMOUNT_DISPLAY, original)
        }
    }

    @Test
    fun arabicCsvRequiresAnExplicitChoiceForAnAmbiguousAmount() {
        val records = CSVFormat.DEFAULT.withDelimiter(';')
            .parse("15/12/2017;1.234".reader()).records
        val mapping = intArrayOf(R.string.date, R.string.amount)
        val unit = CurrencyUnit("XXX", "", 8)
        fun parser(format: CsvAmountFormat) = CSVParser(context, records, mapping, QifDateFormat.EU,
            unit, AccountType.BANK, arabicStatement = true, amountFormat = format)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            parser(CsvAmountFormat.AUTOMATIC).parse()
        }
        val grouped = parser(CsvAmountFormat.DOT_GROUPING).apply { parse() }
        val decimal = parser(CsvAmountFormat.DOT_DECIMAL).apply { parse() }
        expect.that(grouped.accounts.single().transactions.single().amount).isEqualTo(BigDecimal("1234"))
        expect.that(decimal.accounts.single().transactions.single().amount).isEqualTo(BigDecimal("1.234"))
    }

    @Test
    fun testExportCSV() {
        val cheque = context.getString(R.string.pm_cheque)
        val linesCSV = arrayOf(
            csvHeader(';', false),
            """"";"$csvDate";"";"0";"0.1";"";"";"$cheque";"*";"1";"";"Tag One, 'Tags, Tags, Tags'"""",
            """"";"$csvDate";"N.N.";"0";"0.2";"Main";"";"$cheque";"";"2";"";""""",
            """"";"$csvDate";"";"0.3";"0";"Main > Sub";"";"";"";"";"picture.png";""""",
            "\"\";\"$csvDate\";\"\";\"0.4\";\"0\";\"Main > Sub\";\"Note for myself with \"\"quote\"\"\";\"\";\"\";\"\";\"\";\"\"",
            """"";"$csvDate";"";"0.5";"0";"[Account 2]";"";"";"X";"";"";""""",
            """"";"$csvDate";"";"0";"0.6";"[Account 2]";"";"";"";"";"";""""",
            """"*";"$csvDate";"N.N.";"0.7";"0";"";"";"";"";"";"";""""",
            """"-";"$csvDate";"N.N.";"0.4";"0";"Main > Sub2";"";"";"";"";"";""""",
            """"-";"$csvDate";"N.N.";"0.3";"0";"Main > Sub3";"";"";"";"";"";"Tag One, 'Tags, Tags, Tags'""""
        )
        expect.that(
            exportAll(
                insertData1(),
                ExportFormat.CSV
            ).isSuccess
        ).isTrue()
        compareCsv(linesCSV)
    }

    @Test
    fun testExportCSVWithBOM() {
        val (account1, account2) = insertData3()
        expect.that(
            exportAll(
                account1,
                ExportFormat.CSV,
                withAccountColumn = true,
                encoding = AbstractExporter.ENCODING_UTF_8_BOM
            ).isSuccess
        ).isTrue()
        expect.that(
            exportAll(
                account2,
                ExportFormat.CSV,
                append = true,
                withAccountColumn = true,
                encoding = AbstractExporter.ENCODING_UTF_8_BOM
            ).isSuccess
        ).isTrue()
        outFile.useLines {
            it.forEachIndexed { index, line ->
                val startsWithBOM = line.startsWith(String(UTF_8_BOM))
                if (index == 0) {
                    expect.withMessage("BOM is missing on first line")
                        .that(startsWithBOM).isTrue()
                } else {
                    expect.withMessage("Unexpected BOM at line $index")
                        .that(startsWithBOM).isFalse()
                }
            }
        }
    }

    @Test
    fun testExportJson() {
        val account = insertData1()
        expect.that(
            exportAll(
                account,
                ExportFormat.JSON
            ).isSuccess
        ).isTrue()
        expect.that(JsonParser.parseReader(FileReader(outFile))).isEqualTo(
            JsonParser.parseString(
                """
{"uuid":"${account.uuid}","label":"Account 1","currency":"${CurrencyUnit.DebugInstance.code}","openingBalance":1.00,"transactions":[{"uuid":"${uuidList[0]}","date":"15/12/2017","amount":-0.10,"methodLabel":"Cheque","status":"CLEARED","referenceNumber":"1","tags":["Tag One","Tags, Tags, Tags"]},{"uuid":"${uuidList[1]}","date":"15/12/2017","payee":"N.N.","amount":-0.20,"category":["Main"],"methodLabel":"Cheque","status":"UNRECONCILED","referenceNumber":"2"},{"uuid":"${uuidList[2]}","date":"15/12/2017","amount":0.30,"category":["Main","Sub"],"status":"UNRECONCILED","attachments":["picture.png"]},{"uuid":"${uuidList[3]}","date":"15/12/2017","amount":0.40,"category":["Main","Sub"],"comment":"Note for myself with \"quote\"","status":"UNRECONCILED"},{"uuid":"${uuidList[4]}","date":"15/12/2017","amount":0.50,"transferAccount":"Account 2","status":"RECONCILED"},{"uuid":"${uuidList[5]}","date":"15/12/2017","amount":-0.60,"transferAccount":"Account 2","status":"UNRECONCILED"},{"uuid":"${uuidList[8]}","date":"15/12/2017","payee":"N.N.","amount":0.70,"status":"UNRECONCILED","splits":[{"uuid":"${uuidList[6]}","date":"15/12/2017","amount":0.40,"category":["Main","Sub2"]},{"uuid":"${uuidList[7]}","date":"15/12/2017","amount":0.30,"category":["Main","Sub3"],"tags":["Tag One","Tags, Tags, Tags"]}]}]}
                         """
            )
        )
    }

    @Test
    fun testExportCSVCustomFormat() {
        val linesCSV = arrayOf(
            csvHeader(',', false),
            """"","$csvDate","","0","0,1","","","${context.getString(
                R.string.pm_cheque
            )}","*","1","","Tag One, 'Tags, Tags, Tags'"""",
            """"","$csvDate","N.N.","0","0,2","Main","","${context.getString(
                R.string.pm_cheque
            )}","","2","",""""",
            """"","$csvDate","","0,3","0","Main > Sub","","","","","picture.png",""""",
            "\"\",\"$csvDate\",\"\",\"0,4\",\"0\",\"Main > Sub\",\"Note for myself with \"\"quote\"\"\",\"\",\"\",\"\",\"\",\"\"",
            """"","$csvDate","","0,5","0","[Account 2]","","","X","","",""""",
            """"","$csvDate","","0","0,6","[Account 2]","","","","","",""""",
            """"*","$csvDate","N.N.","0,7","0","","","","","","",""""",
            """"-","$csvDate","N.N.","0,4","0","Main > Sub2","","","","","",""""",
            """"-","$csvDate","N.N.","0,3","0","Main > Sub3","","","","","","Tag One, 'Tags, Tags, Tags'""""
        )
        expect.that(
            CsvExporter(
                insertData1(),
                currencyContext,
                null,
                false,
                "M/d/yyyy",
                ',',
                "UTF-8",
                true,
                ',',
                false
            )
                .export(
                    context,
                    lazy { Result.success(DocumentFile.fromFile(outFile)) },
                    false
                ).isSuccess
        ).isTrue()
        compareCsv(linesCSV)
    }

    @Test
    fun testQIFNoteWithNewline() {
        val linesQIF = arrayOf(
            "!Account",
            "NAccount 1",
            "TBank",
            "^",
            "!Type:Bank",
            "D$date",
            "T0.40",
            "MTacos + Service charge, 10%",
            "^"
        )

        val account = buildAccount1()
        repository.insertTransaction(
            accountId = account.id,
            amount = income2,
            date = base,
            comment = "Tacos\nService charge, 10%"
        )

        expect.that(
            exportAll(
                account,
                ExportFormat.QIF
            ).isSuccess
        ).isTrue()
        compare(linesQIF)
    }

    @Test
    fun testQIFCategorySanitizer() {
        val unicodeEscaper = UnicodeEscaper()
        val colonEscaped = unicodeEscaper.translate(":")
        val slashEscaped = unicodeEscaper.translate("/")
        val linesQIF = arrayOf(
            "!Account",
            "NAccount 1",
            "TBank",
            "^",
            "!Type:Bank",
            "D$date",
            "T0.40",
            "LWith${slashEscaped}and${colonEscaped}Main:With${slashEscaped}and${colonEscaped}Sub",
            "^"
        )

        val account = buildAccount1()
        repository.insertTransaction(
            accountId = account.id,
            amount = income2,
            date = base,
            categoryId = writeCategory("With/and:Sub", writeCategory("With/and:Main"))
        )

        expect.that(
            exportAll(
                account,
                ExportFormat.QIF
            ).isSuccess
        ).isTrue()
        compare(linesQIF)
    }

    @Test
    fun testFilter() {
        val linesQIF = arrayOf(
            "!Account",
            "NAccount 1",
            "TBank",
            "^",
            "!Type:Bank",
            "D$date",
            "T0.70",
            "LMain:Sub2",
            "PN.N.",
            "SMain:Sub2",
            "$0.40",
            "SMain:Sub3",
            "$0.30",
            "^"
        )
        expect.that(
            exportAll(
                insertData1(),
                ExportFormat.QIF,
                filter = CategoryCriterion("Sub3", catForFilter)
            ).isSuccess
        ).isTrue()
        compare(linesQIF)
    }

    @Test
    fun testExportNotYetExported() {
        val cheque = context.getString(R.string.pm_cheque)
        val linesCSV = arrayOf(
            csvHeader(';', false),
            """"";"$csvDate";"";"0";"1";"";"Expense inserted after first export";"$cheque";"";"3";"";""""",
            """"";"$csvDate";"N.N.";"1";"0";"";"Income inserted after first export";"";"";"";"";"""""
        )
        val account = insertData1()
        expect.that(
            exportAll(
                account,
                ExportFormat.CSV
            ).isSuccess
        ).isTrue()
        repository.markAsExported(account.id, null)
        outFile.delete()
        insertData2(account)
        expect.that(
            exportAll(
                account,
                ExportFormat.CSV,
                notYetExportedP = true
            ).isSuccess
        ).isTrue()
        compareCsv(linesCSV)
    }

    @Test
    @Throws(IOException::class)
    fun testExportMultipleAccountsToOneFileCSV() {
        val (account1, account2) = insertData3()
        val cheque = context.getString(R.string.pm_cheque)
        val linesCSV = arrayOf(
            csvHeader(';', true),
            """"${account1.label}";"";"$csvDate";"";"0";"0.1";"";"";"$cheque";"*";"1";"";""""",
            """"${account2.label}";"";"$csvDate";"";"0";"0.1";"";"";"$cheque";"*";"1";"";"""""
        )
        expect.that(
            exportAll(
                account1,
                ExportFormat.CSV,
                withAccountColumn = true
            ).isSuccess
        ).isTrue()
        expect.that(
            exportAll(
                account2,
                ExportFormat.CSV,
                append = true,
                withAccountColumn = true
            ).isSuccess
        ).isTrue()
        compareCsv(linesCSV)
    }

    @Test
    @Throws(IOException::class)
    fun testExportMultipleAccountsToOneFileQIF() {
        val (account1, account2) = insertData3()
        val linesQIF = arrayOf(
            "!Account",
            "NAccount 1",
            "TBank",
            "^",
            "!Type:Bank",
            "D$date",
            "T-0.10",
            "C*",
            "N1",
            "^",
            "!Account",
            "NAccount 2",
            "TCash",
            "^",
            "!Type:Cash",
            "D$date",
            "T-0.10",
            "C*",
            "N1",
            "^"
        )
        expect.that(
            exportAll(
                account1,
                ExportFormat.QIF,
                notYetExportedP = false,
                append = false,
                withAccountColumn = true
            ).isSuccess
        ).isTrue()
        expect.that(
            exportAll(
                account2,
                ExportFormat.QIF,
                notYetExportedP = false,
                append = true,
                withAccountColumn = true
            ).isSuccess
        ).isTrue()
        compare(linesQIF)
    }

    @Test
    fun testCategoryExporter() {
        val cat1Id = writeCategory("Main")
        writeCategory("Sub", cat1Id)
        val result = CategoryExporter.export(context, "UTF-8", lazyFile)
        result.onSuccess {
            // includes default transfer category, that is automatically set up
            compare(
                arrayOf(
                    "!Type:Cat",
                    "N${context.getString(R.string.transfer)}",
                    "^",
                    "NMain",
                    "^",
                    "NMain:Sub",
                    "^"
                )
            )
        }.onFailure {
            expect.fail()
        }
    }

    @Test
    fun testSplitCategoryLevels() {
        val linesCSV = arrayOf(
            csvHeader(';', false, 3, splitAmount = false, splitDateTime = true),
            """"";"$csvDate";"$time";"";"0.3";"A";"";"";"";"";"";"";"";""""",
            """"";"$csvDate";"$time";"";"0.3";"A";"B";"";"";"";"";"";"";""""",
            """"";"$csvDate";"$time";"";"0.3";"A";"B";"C";"";"";"";"";"";""""",
            """"";"$csvDate";"$time";"";"-0.1";"";"";"";"";"";"";"";"";""""",
            """"";"$csvDate";"$time";"";"0.5";"[Account 2]";"";"";"";"";"";"";"";"""""
        )
        expect.that(
            CsvExporter(
                insertData4(),
                currencyContext,
                null,
                false,
                "dd/MM/yyyy",
                '.',
                "UTF-8",
                true,
                ';',
                false,
                splitCategoryLevels = true,
                splitAmount = false,
                timeFormat = "HH:mm"
            )
                .export(
                    context,
                    lazy { Result.success(DocumentFile.fromFile(outFile)) },
                    false
                ).isSuccess
        ).isTrue()
        compareCsv(linesCSV)
    }

    @Test
    fun csvSeparatesMainAndSubcategoriesAndMapsHeadersForImport() {
        val account = insertData4()
        val exporter = CsvExporter(account, currencyContext, null, false, "dd/MM/yyyy", '.',
            "UTF-8", true, ';', false, splitAmount = false, separateMainAndSubcategory = true)
        expect.that(exporter.export(context, lazyFile, false).isSuccess).isTrue()
        val rows = outFile.reader().use { CSVFormat.DEFAULT.withDelimiter(';').parse(it).records }
        val fields = listOf(R.string.discard to null, R.string.date to "DATE", R.string.amount to "AMOUNT",
            R.string.category to "CATEGORY", R.string.subcategory to "SUB_CATEGORY", R.string.notes to "COMMENT")
        val mapped = rows.first().map { fields.getOrNull(matchCsvHeader(context, it, fields))?.first ?: R.string.discard }
        val mainIndex = mapped.indexOf(R.string.category)
        val subIndex = mapped.indexOf(R.string.subcategory)
        expect.that(mainIndex).isAtLeast(0)
        expect.that(subIndex).isEqualTo(mainIndex + 1)
        expect.that(rows[1][mainIndex]).isEqualTo("A")
        expect.that(rows[1][subIndex]).isEmpty()
        expect.that(rows[2][subIndex]).isEqualTo("B")
        expect.that(rows[3][subIndex]).isEqualTo("B > C")
        expect.that(rows[4][mainIndex]).isEmpty()
        expect.that(rows[5][mainIndex]).isEqualTo("[Account 2]")
        expect.that(rows[5][subIndex]).isEmpty()
        val parser = CSVParser(context, rows.drop(1).take(3), mapped.toIntArray(), QifDateFormat.EU,
            CurrencyUnit.DebugInstance, AccountType.BANK, " > ")
        parser.parse()
        expect.that(parser.categories.map { it.name }).containsExactly("A", "A > B", "A > B > C")
        val imported = parser.accounts.map { it.copy(memo = "Category roundtrip", type = PREDEFINED_NAME_BANK) }
        val importer = TestImportDataViewModel(application)
        application.appComponent.inject(importer)
        importer.insertAccounts(imported, CurrencyUnit.DebugInstance, "file:///categories.csv".toUri())
        importer.insertCategories(parser.categories, false, " > ")
        runBlocking {
            importer.insertTransactions(imported, CurrencyUnit.DebugInstance, false)
            val id = repository.findAnyOpenByLabel("Category roundtrip")!!
            expect.that(repository.loadTransactions(id).map { it.categoryPath })
                .containsExactly("A", "A > B", "A > B > C")
        }
    }

    @Test
    fun csvRejectsAnEmptyCategorySeparatorBeforeOpeningOutput() {
        val account = insertData4()
        var opened = false
        val exporter = CsvExporter(account, currencyContext, null, false, "dd/MM/yyyy", '.',
            "UTF-8", true, ';', false, categoryPathSeparator = "", separateMainAndSubcategory = true)
        val result = exporter.export(context, lazy {
            opened = true
            Result.success(DocumentFile.fromFile(outFile))
        }, false)
        expect.that(result.isFailure).isTrue()
        expect.that(opened).isFalse()
    }

    @Test
    fun htmlAndExcelUseSeparateCategoryCells() {
        val account = insertData4()
        expect.that(exportAll(account, ExportFormat.HTML).isSuccess).isTrue()
        val html = outFile.readText()
        expect.that(html).contains("<td>A</td><td>B &gt; C</td>")
        expect.that(html).contains("<td>[Account 2]</td><td></td>")
        expect.that(exportAll(account, ExportFormat.XLSX).isSuccess).isTrue()
        val sheet = workbookSheet()
        expect.that(sheet).contains(
            "<t xml:space=\"preserve\">A</t></is></c><c t=\"inlineStr\"><is><t xml:space=\"preserve\">B &gt; C</t>"
        )
        expect.that(sheet).doesNotContain("A &gt; B &gt; C")
        val oldSelection = listOf(XlsxColumn.CATEGORY, XlsxColumn.AMOUNT)
        expect.that(restoreXlsxCategories(oldSelection, true))
            .containsExactly(XlsxColumn.CATEGORY, XlsxColumn.SUBCATEGORY, XlsxColumn.AMOUNT).inOrder()
        expect.that(restoreXlsxCategories(oldSelection, false)).containsExactlyElementsIn(oldSelection).inOrder()
    }

    private fun compareCsv(lines: Array<String>) {
        val separator = if (lines.first().contains("\";\"")) ';' else ','
        val format = CSVFormat.DEFAULT.withDelimiter(separator)
        val noteIndex = format.parse(lines.first().reader()).records.single().toList()
            .indexOf(context.getString(R.string.notes))
        check(noteIndex >= 0)
        val updated = lines.mapIndexed { index, line ->
            if (index == 0) line else {
                val fields = format.parse(line.reader()).records.single().toList().toMutableList()
                fields.add(noteIndex + 1, "")
                fields.add(noteIndex + 2, "")
                format.withQuoteMode(QuoteMode.ALL).format(*fields.toTypedArray())
            }
        }.toTypedArray()
        compare(updated)
    }

    private fun compare(lines: Array<String>) {
        outFile.bufferedReader().use { reader ->
            var count = 0
            while (reader.readLine()?.also { line ->
                    // println("[$count]: $line")
                    expect.withMessage("Line $count does not match").that(line)
                        .isEqualTo(lines[count])
                } != null
            ) {
                count++
            }
            expect.that(count).isEqualTo(lines.size)
        }
    }

    private fun csvHeader(
        separator: Char,
        withAccountColumn: Boolean,
        numberOfCategoryColumns: Int? = null,
        splitAmount: Boolean = true,
        splitDateTime: Boolean = false
    ): String {
        val sb = StringBuilder()
        val columns = buildList {
            add(context.getString(R.string.split_transaction))
            add(context.getString(R.string.date))
            if (splitDateTime) {
                add(context.getString(R.string.time))
            }
            add(context.getString(R.string.payer_or_payee))
            if (splitAmount) {
                add(context.getString(R.string.income))
                add(context.getString(R.string.expense))
            } else {
                add(context.getString(R.string.amount))
            }
            if (numberOfCategoryColumns != null) {
                repeat(numberOfCategoryColumns) {
                    add(context.getString(R.string.category) + " " + (it + 1))
                }
            } else {
                add(context.getString(R.string.category))
            }
            add(context.getString(R.string.notes))
            add(context.getString(R.string.notes_2))
            add(context.getString(R.string.notes_3))
            add(context.getString(R.string.method))
            add(context.getString(R.string.status))
            add(context.getString(R.string.reference_number))
            add(context.getString(R.string.attachments))
            add(context.getString(R.string.tags))
        }
        if (withAccountColumn) {
            sb.append('"').append(context.getString(R.string.account)).append('"').append(separator)
        }
        val iterator = columns.iterator()
        while (iterator.hasNext()) {
            val column = iterator.next()
            sb.append('"').append(column).append('"')
            if (iterator.hasNext()) {
                sb.append(separator)
            }
        }
        return sb.toString()
    }

    @Throws(IOException::class)
    private fun exportAll(
        account: Account,
        format: ExportFormat,
        notYetExportedP: Boolean = false,
        append: Boolean = false,
        withAccountColumn: Boolean = false,
        encoding: String = AbstractExporter.ENCODING_UTF_8,
        filter: Criterion? = null
    ) = when (format) {
        ExportFormat.CSV -> CsvExporter(
            account,
            currencyContext,
            filter,
            notYetExportedP,
            "dd/MM/yyyy",
            '.',
            encoding,
            !append,
            ';',
            withAccountColumn
        )

        ExportFormat.QIF -> QifExporter(
            account,
            currencyContext,
            filter,
            notYetExportedP,
            "dd/MM/yyyy",
            '.',
            encoding
        )

        ExportFormat.JSON -> JSONExporter(
            account,
            currencyContext,
            filter,
            notYetExportedP,
            "dd/MM/yyyy",
            '.',
            encoding
        )

        ExportFormat.XLSX -> XlsxExporter(
            account, currencyContext, filter, notYetExportedP, "dd/MM/yyyy", '.'
        )

        ExportFormat.PDF, ExportFormat.PDF_SUMMARY -> PdfExporter(
            account, currencyContext, filter, notYetExportedP, "dd/MM/yyyy", '.', format == ExportFormat.PDF_SUMMARY, defaultPdfColumns
        )

        ExportFormat.HTML -> HtmlExporter(
            account,
            currencyContext,
            filter,
            notYetExportedP,
            "dd/MM/yyyy",
            '.',
            encoding
        )
    }.export(
        context,
        lazyFile,
        append
    )

    private val lazyFile = lazy { Result.success(DocumentFile.fromFile(outFile)) }

    @Test
    fun testExportHtml() {
        val result = exportAll(insertData1(), ExportFormat.HTML)
        expect.that(result.isSuccess).isTrue()
        val content = outFile.readText()
        expect.that(content).contains("<!DOCTYPE html>")
        expect.that(content).contains("</table>")
        expect.that(content).contains("N.N.")
    }

    @Test
    fun customCurrencyFormatAppliesToHtmlAndKeepsExcelValuesNumeric() {
        val preferences = context.injector.prefHandler()
        val original = preferences.getString(PrefKey.AMOUNT_DISPLAY)
        val account = buildAccount1()
        repository.insertTransaction(account.id, -123456L, date = base)
        try {
            AmountDisplay("custom", ".", ",", 0, "USD", parentheses = true).save(preferences)
            check(exportAll(account, ExportFormat.HTML).isSuccess)
            expect.that(outFile.readText()).contains("(1.235 USD)")

            check(exportAll(account, ExportFormat.XLSX).isSuccess)
            java.util.zip.ZipFile(outFile).use { workbook ->
                val sheet = workbook.getInputStream(workbook.getEntry("xl/worksheets/sheet1.xml"))
                    .bufferedReader().use { it.readText() }
                expect.that(sheet).contains("<c t=\"n\" s=\"1\"><v>-1234.56</v></c>")
                val styles = workbook.getInputStream(workbook.getEntry("xl/styles.xml"))
                    .bufferedReader().use { it.readText() }
                expect.that(styles).contains("numFmtId=\"164\"")
            }
        } finally {
            preferences.putString(PrefKey.AMOUNT_DISPLAY, original)
        }
    }

    @Test
    fun excelUsesSelectedLocaleForEachCurrencyAndKeepsNumericValues() {
        val preferences = context.injector.prefHandler()
        val original = preferences.getString(PrefKey.AMOUNT_DISPLAY)
        val euro = buildAccount1()
        val dollar = Account(label = "Dollar account", currency = "USD", openingBalance = 0,
            type = repository.findAccountType(PREDEFINED_NAME_BANK)!!).createIn(repository)
        repository.insertTransaction(euro.id, -123456L, date = base)
        repository.insertTransaction(dollar.id, 789L, date = base)
        val rows = mutableListOf<File>()
        try {
            AmountDisplay(mode = "de-DE").save(preferences)
            listOf(euro, dollar).forEach { account ->
                val file = File.createTempFile("xlsx-currency-", ".xml", context.cacheDir)
                rows.add(file)
                val exporter = XlsxExporter(account, currencyContext, null, false, "dd/MM/yyyy", '.')
                expect.that(exporter.exportRows(context, file).isSuccess).isTrue()
            }
            expect.that(XlsxExporter.writeWorkbook(context, lazyFile, rows).isSuccess).isTrue()
            java.util.zip.ZipFile(outFile).use { workbook ->
                val sheet = workbook.getInputStream(workbook.getEntry("xl/worksheets/sheet1.xml"))
                    .bufferedReader().use { it.readText() }
                expect.that(sheet).contains("""<c t="n" s="1"><v>-1234.56</v></c>""")
                expect.that(sheet).contains("""<c t="n" s="2"><v>7.89</v></c>""")
                expect.that(sheet).doesNotContain("__XLSX_CURRENCY_")
                val styles = workbook.getInputStream(workbook.getEntry("xl/styles.xml"))
                    .bufferedReader().use { it.readText() }
                expect.that(styles).contains("<numFmts count=\"2\">")
                expect.that(styles).contains("€")
                expect.that(styles).contains("$")
            }
            System.getenv("BUDGET_XLSX_VERIFY_PATH")?.let { outFile.copyTo(File(it), overwrite = true) }
        } finally {
            rows.forEach { it.delete() }
            preferences.putString(PrefKey.AMOUNT_DISPLAY, original)
        }
    }

    @Test
    fun exportIncludesBothDateBoundariesAndExcludesOtherDays() {
        val account = buildAccount1()
        val start = base.toLocalDate()
        val end = start.plusDays(1)
        listOf(
            start.minusDays(1).atTime(23, 59, 59) to "Before export period",
            start.atStartOfDay() to "First day of export",
            end.atTime(23, 59, 59) to "Last day of export",
            end.plusDays(1).atStartOfDay() to "After export period"
        ).forEach { (date, note) ->
            repository.insertTransaction(accountId = account.id, amount = expense1, date = date, comment = note)
        }

        val result = exportAll(account, ExportFormat.HTML, filter = exportPeriodCriterion(start, end))
        expect.that(result.isSuccess).isTrue()
        val content = outFile.readText()
        expect.that(content).contains("First day of export")
        expect.that(content).contains("Last day of export")
        expect.that(content).doesNotContain("Before export period")
        expect.that(content).doesNotContain("After export period")
    }

    private fun workbookSheet(): String = ZipFile(outFile).use { zip ->
        val parts = listOf(
            "[Content_Types].xml", "_rels/.rels", "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels", "xl/worksheets/sheet1.xml"
        )
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        parts.forEach { part ->
            val entry = zip.getEntry(part)
            expect.that(entry).isNotNull()
            zip.getInputStream(entry).use { factory.newDocumentBuilder().parse(it) }
        }
        zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().use { it.readText() }
    }

    private fun assertExcelTotal(
        row: org.w3c.dom.Node,
        amountIndex: Int,
        expected: String,
        labelIndex: Int? = 0
    ) {
        val cells = (row as org.w3c.dom.Element).getElementsByTagName("c")
        labelIndex?.let { index ->
            expect.that(cells.item(index).textContent)
                .isEqualTo(context.getString(R.string.export_xlsx_total))
        }
        expect.that(BigDecimal(cells.item(amountIndex).textContent).compareTo(BigDecimal(expected)))
            .isEqualTo(0)
    }

    @Test
    fun excelExportIncludesTransactionsAndSplitRows() {
        val result = exportAll(insertData1(), ExportFormat.XLSX)
        expect.that(result.isSuccess).isTrue()
        val sheet = workbookSheet()
        expect.that(sheet).contains("N.N.")
        expect.that(sheet).contains("Main")
        expect.that(sheet).contains("<c t=\"n\"><v>")
        expect.that(sheet).doesNotContain("<f>")
        expect.that(sheet).doesNotContain("XLSX_TOTALS")
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(sheet.byteInputStream())
        val rows = document.getElementsByTagName("row")
        expect.that(rows.length).isGreaterThan(3)
        val splitIndicators = mutableListOf<String>()
        for (index in 1 until rows.length - 1) {
            val cells = (rows.item(index) as org.w3c.dom.Element).getElementsByTagName("c")
            expect.that((cells.item(0) as org.w3c.dom.Element).getAttribute("t")).isEqualTo("n")
            expect.that(cells.item(0).textContent).isEqualTo(index.toString())
            splitIndicators.add(cells.item(1).textContent)
        }
        expect.that(splitIndicators).containsAtLeast("*", "-")
        val amountIndex = XlsxColumn.entries.indexOf(XlsxColumn.AMOUNT)
        assertExcelTotal(rows.item(rows.length - 1), amountIndex, "1.00")
    }

    @Test
    fun excelWorkbookMergesFilteredAccountsAndKeepsTextAsText() {
        val first = buildAccount1()
        val second = buildAccount2()
        val day = base.toLocalDate()
        repository.insertTransaction(first.id, expense1, date = base, comment = "=مرحبا & <العالم>")
        repository.insertTransaction(second.id, income1, date = base, comment = "Second account")
        repository.insertTransaction(
            second.id,
            9999,
            date = base,
            comment = "Void",
            crStatus = CrStatus.VOID
        )
        repository.insertTransaction(second.id, income2, date = base.plusDays(1), comment = "Excluded")
        val filter = exportPeriodCriterion(day, day)
        val rows = listOf(first, second).map { account ->
            val file = File.createTempFile("xlsx-test-", ".xml", context.cacheDir)
            val exporter = XlsxExporter(account, currencyContext, filter, false, "dd/MM/yyyy", '.')
            expect.that(exporter.exportRows(context, file).isSuccess).isTrue()
            file
        }
        try {
            val result = XlsxExporter.writeWorkbook(context, lazyFile, rows)
            expect.that(result.isSuccess).isTrue()
            val sheet = workbookSheet()
            expect.that(sheet).contains("=مرحبا &amp; &lt;العالم&gt;")
            expect.that(sheet).contains("Second account")
            expect.that(sheet).contains("Account 1")
            expect.that(sheet).contains("Account 2")
            expect.that(sheet).doesNotContain("Excluded")
            expect.that(sheet).doesNotContain("<f>")
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(sheet.byteInputStream())
            val sheetRows = document.getElementsByTagName("row")
            expect.that(sheetRows.length).isEqualTo(5)
            for (index in 1 until sheetRows.length - 1) {
                val cells = (sheetRows.item(index) as org.w3c.dom.Element).getElementsByTagName("c")
                expect.that(cells.item(0).textContent).isEqualTo(index.toString())
            }
            val amountIndex = XlsxColumn.entries.indexOf(XlsxColumn.AMOUNT)
            assertExcelTotal(sheetRows.item(4), amountIndex, "0.20")
            System.getenv("BUDGET_XLSX_VERIFY_PATH")?.let { outFile.copyTo(File(it), overwrite = true) }
        } finally {
            rows.forEach { it.delete() }
        }
    }

    @Test
    fun excelSelectedColumnsMatchHeadersAndMergedRows() {
        val first = buildAccount1()
        val second = buildAccount2()
        repository.insertTransaction(first.id, expense1, date = base, comment = "First selected note")
        repository.insertTransaction(second.id, income1, date = base, comment = "Second selected note")
        val columns = listOf(XlsxColumn.NOTES, XlsxColumn.ROW_NUMBER, XlsxColumn.AMOUNT)
        val rows = listOf(first, second).map { account ->
            val file = File.createTempFile("xlsx-columns-", ".xml", context.cacheDir)
            val exporter = XlsxExporter(account, currencyContext, null, false, "dd/MM/yyyy", '.', columns)
            expect.that(exporter.exportRows(context, file).isSuccess).isTrue()
            file
        }
        try {
            expect.that(XlsxExporter.writeWorkbook(context, lazyFile, rows, columns).isSuccess).isTrue()
            val sheet = workbookSheet()
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(sheet.byteInputStream())
            val rowElements = document.getElementsByTagName("row")
            expect.that(rowElements.length).isEqualTo(4)
            val header = rowElements.item(0) as org.w3c.dom.Element
            val headerCells = header.getElementsByTagName("c")
            expect.that(headerCells.length).isEqualTo(3)
            expect.that(headerCells.item(0).textContent).isEqualTo(context.getString(R.string.notes))
            val numberLabel = context.getString(R.string.export_pdf_row_number)
            expect.that(headerCells.item(1).textContent).isEqualTo(numberLabel)
            expect.that(headerCells.item(2).textContent)
                .isEqualTo(context.getString(R.string.amount))
            for (index in 1 until rowElements.length - 1) {
                val cells = (rowElements.item(index) as org.w3c.dom.Element).getElementsByTagName("c")
                expect.that(cells.length).isEqualTo(3)
                expect.that((cells.item(1) as org.w3c.dom.Element).getAttribute("t")).isEqualTo("n")
                expect.that(cells.item(1).textContent).isEqualTo(index.toString())
                expect.that((cells.item(2) as org.w3c.dom.Element).getAttribute("t")).isEqualTo("n")
            }
            assertExcelTotal(rowElements.item(3), 2, "0.20")
            expect.that(sheet).contains("First selected note")
            expect.that(sheet).contains("Second selected note")
            expect.that(sheet).doesNotContain("Account 1")
        } finally {
            rows.forEach { it.delete() }
        }
    }

    @Test
    fun excelRequiresColumnsBeforeOpeningDestination() {
        var opened = false
        val destination = lazy {
            opened = true
            Result.success(DocumentFile.fromFile(outFile))
        }
        expect.that(XlsxExporter.writeWorkbook(context, destination, emptyList(), emptyList()).isFailure).isTrue()
        expect.that(opened).isFalse()
        expect.that(xlsxHasAllColumns(XlsxColumn.entries)).isTrue()
        expect.that(xlsxHasAllColumns(XlsxColumn.entries - XlsxColumn.ROW_NUMBER)).isTrue()
        expect.that(xlsxHasAllColumns(listOf(XlsxColumn.NOTES, XlsxColumn.AMOUNT))).isFalse()
    }

    @Test
    fun excelTotalFollowsAmountColumnSelection() {
        val account = buildAccount1()
        repository.insertTransaction(account.id, expense1, date = base, comment = "Selected")
        val rows = File.createTempFile("xlsx-total-selection-", ".xml", context.cacheDir)
        try {
            val columns = listOf(XlsxColumn.AMOUNT)
            val exporter = XlsxExporter(
                account,
                currencyContext,
                null,
                false,
                "dd/MM/yyyy",
                '.',
                columns
            )
            expect.that(exporter.exportRows(context, rows).isSuccess).isTrue()
            val result = XlsxExporter.writeWorkbook(context, lazyFile, listOf(rows), columns)
            expect.that(result.isSuccess).isTrue()
            val sheet = workbookSheet()
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(sheet.byteInputStream())
            val sheetRows = document.getElementsByTagName("row")
            expect.that(sheetRows.length).isEqualTo(3)
            val cells = (sheetRows.item(2) as org.w3c.dom.Element).getElementsByTagName("c")
            expect.that(cells.length).isEqualTo(1)
            expect.that((cells.item(0) as org.w3c.dom.Element).getAttribute("t")).isEqualTo("n")
            assertExcelTotal(sheetRows.item(2), 0, "-0.10", labelIndex = null)
            val noAmount = listOf(XlsxColumn.NOTES)
            val other = XlsxExporter(
                account,
                currencyContext,
                null,
                false,
                "dd/MM/yyyy",
                '.',
                noAmount
            )
            expect.that(other.exportRows(context, rows).isSuccess).isTrue()
            val otherResult = XlsxExporter.writeWorkbook(context, lazyFile, listOf(rows), noAmount)
            expect.that(otherResult.isSuccess).isTrue()
            val noAmountSheet = workbookSheet()
            expect.that(noAmountSheet).doesNotContain(context.getString(R.string.export_xlsx_total))
            expect.that(noAmountSheet).doesNotContain("-0.10")
        } finally {
            rows.delete()
        }
    }

    @Test
    fun excelRejectsMissingTotalsBeforeOpeningDestination() {
        val rows = File.createTempFile("xlsx-incomplete-", ".xml", context.cacheDir)
        var opened = false
        try {
            rows.writeText("<row/>")
            val destination = lazy {
                opened = true
                Result.success(DocumentFile.fromFile(outFile))
            }
            val result = XlsxExporter.writeWorkbook(
                context,
                destination,
                listOf(rows),
                listOf(XlsxColumn.AMOUNT)
            )
            expect.that(result.isFailure).isTrue()
            expect.that(opened).isFalse()
        } finally {
            rows.delete()
        }
    }

    @Test
    fun pdfRowsRespectDateFilterAndPreserveArabicNotesAndReferences() {
        val account = buildAccount1()
        val date = base.toLocalDate()
        repository.insertTransaction(account.id, expense1, date = base,
            comment = "ملاحظة؛ متعددة\nالأسطر", referenceNumber = "123")
        repository.insertTransaction(account.id, income1, date = base.plusDays(1), comment = "Excluded")
        val rows = File.createTempFile("pdf-test-", ".jsonl", context.cacheDir)
        try {
            val exporter = PdfExporter(account, currencyContext, exportPeriodCriterion(date, date), false,
                "dd/MM/yyyy", '.', true, defaultPdfColumns)
            expect.that(exporter.exportRows(context, rows).isSuccess).isTrue()
            val entries = rows.readLines().map { org.json.JSONObject(it) }
            expect.that(entries).hasSize(1)
            expect.that(entries.single().getString("notes")).isEqualTo("ملاحظة؛ متعددة\nالأسطر")
            expect.that(entries.single().getString("reference")).isEqualTo("123")
            expect.that(entries.single().getString("account")).isEqualTo(account.label)
        } finally {
            rows.delete()
        }
    }

    @Test
    fun exportTextFiltersMatchNameAndReferenceLiterally() {
        val account = buildAccount1()
        val matching = repository.requireParty("أحمد %")
        val other = repository.requireParty("أحمد آخر")
        repository.insertTransaction(account.id, expense1, date = base, payeeId = matching,
            referenceNumber = "AB_1%", comment = "Matched")
        repository.insertTransaction(account.id, income1, date = base, payeeId = other,
            referenceNumber = "ABX1z", comment = "Excluded")
        val filter = AndCriterion(setOf(
            ExportTextCriterion("أحمد %", ExportTextField.NAME),
            ExportTextCriterion("AB_1%", ExportTextField.REFERENCE)
        ))
        exportAll(account, ExportFormat.CSV, filter = filter).getOrThrow()
        val result = outFile.readText()
        expect.that(result).contains("Matched")
        expect.that(result).doesNotContain("Excluded")
        repository.markAsExported(account.id, filter)
        outFile.delete()
        exportAll(account, ExportFormat.CSV, notYetExportedP = true).getOrThrow()
        val remaining = outFile.readText()
        expect.that(remaining).contains("Excluded")
        expect.that(remaining).doesNotContain("Matched")
    }

    @Test
    fun failedPdfRenderingDoesNotTouchDestination() {
        outFile.writeText("existing data")
        var destinationRequested = false
        val missingRows = File(context.cacheDir, "missing-pdf-test-rows")
        missingRows.delete()
        val result = PdfExporter.writePdf(context, lazy {
            destinationRequested = true
            Result.success(DocumentFile.fromFile(outFile))
        }, listOf(missingRows), true, defaultPdfColumns)
        expect.that(result.isFailure).isTrue()
        expect.that(destinationRequested).isFalse()
        expect.that(outFile.readText()).isEqualTo("existing data")
    }

    @Test
    fun pdfHeaderStyleKeepsTextReadableAndUsesChosenSize() {
        val light = PdfHeaderStyle(android.graphics.Color.WHITE, 18).styledText("العنوان", 12f) as android.text.Spanned
        val dark = PdfHeaderStyle(android.graphics.Color.BLACK, 8).styledText("Name", 12f) as android.text.Spanned
        expect.that(light.getSpans(0, light.length, android.text.style.ForegroundColorSpan::class.java).single().foregroundColor)
            .isEqualTo(android.graphics.Color.BLACK)
        expect.that(dark.getSpans(0, dark.length, android.text.style.ForegroundColorSpan::class.java).single().foregroundColor)
            .isEqualTo(android.graphics.Color.WHITE)
        expect.that(light.getSpans(0, light.length, android.text.style.RelativeSizeSpan::class.java).single().sizeChange)
            .isEqualTo(1.5f)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PdfHeaderStyle(android.graphics.Color.WHITE, 100)
        }
    }

    @Test
    fun pdfColumnSelectionProjectsOnlySelectedFields() {
        val entry = org.json.JSONObject().apply {
            put("rowNumber", 42)
            put("name", "أحمد")
            put("date", "26/12/2026")
            put("reference", "private reference")
            put("notes", "private notes")
            put("mainCategory", "النقل")
            put("subCategory", "الوقود")
            put("amountDisplay", "-12.50")
        }
        val selected = listOf(PdfColumn.NAME, PdfColumn.DATE, PdfColumn.AMOUNT)
        expect.that(pdfRowValues(entry, selected)).containsExactly("أحمد", "26/12/2026", "-12.50").inOrder()
        expect.that(pdfRowValues(entry, listOf(PdfColumn.ROW_NUMBER) + selected))
            .containsExactly("42", "أحمد", "26/12/2026", "-12.50").inOrder()
        expect.that(pdfColumnsAreValid(selected, false)).isTrue()
        expect.that(pdfColumnsAreValid(selected, true)).isFalse()
        expect.that(pdfColumnsAreValid(selected + PdfColumn.MAIN_CATEGORY, true)).isTrue()
        expect.that(pdfColumnsAreValid(emptyList(), false)).isFalse()
        expect.that(pdfColumnsAreValid(defaultPdfColumns, true)).isTrue()
        expect.that(pdfExportIsReady(ExportFormat.PDF, selected, false)).isFalse()
        expect.that(pdfExportIsReady(ExportFormat.PDF, selected, true)).isTrue()
        expect.that(pdfExportIsReady(ExportFormat.PDF_SUMMARY, selected, true)).isFalse()
        expect.that(pdfExportIsReady(ExportFormat.CSV, emptyList(), false)).isTrue()
        expect.that(pdfSummaryCurrenciesAreValid(listOf("USD", "EUR"), selected)).isFalse()
        expect.that(pdfSummaryCurrenciesAreValid(listOf("USD", "EUR"), selected + PdfColumn.CURRENCY)).isTrue()
        expect.that(pdfSummaryCurrenciesAreValid(listOf("USD", "USD"), selected)).isTrue()
    }

    @Test
    fun pdfSummaryUsesSelectedCategoriesAndExcludesIneligibleRows() {
        val totals = linkedMapOf<Triple<String, String, String>, Pair<BigDecimal, BigDecimal>>()
        val columns = listOf(PdfColumn.MAIN_CATEGORY, PdfColumn.AMOUNT)
        fun add(subcategory: String, currency: String, amount: String, eligible: Boolean) {
            val entry = org.json.JSONObject().apply {
                put("mainCategory", "Travel")
                put("subCategory", subcategory)
                put("currency", currency)
                put("amount", amount)
                put("summary", eligible)
            }
            addPdfSummary(totals, entry, columns, "Unmapped")
        }
        add("private", "USD", "12.50", true)
        add("other", "USD", "-2.50", true)
        add("private", "USD", "-999", false)
        add("private", "EUR", "1", true)
        expect.that(totals.keys).containsExactly(Triple("Travel", "", "USD"), Triple("Travel", "", "EUR"))
        expect.that(totals.getValue(Triple("Travel", "", "USD")).first.toPlainString()).isEqualTo("12.50")
        expect.that(totals.getValue(Triple("Travel", "", "USD")).second.toPlainString()).isEqualTo("-2.50")
        expect.that(totals.getValue(Triple("Travel", "", "EUR")).first.toPlainString()).isEqualTo("1")
        val detailed = linkedMapOf<Triple<String, String, String>, Pair<BigDecimal, BigDecimal>>()
        addPdfSummary(detailed, org.json.JSONObject().apply {
            put("mainCategory", "Travel")
            put("subCategory", "Fuel")
            put("currency", "USD")
            put("amount", "1")
            put("summary", true)
        }, listOf(PdfColumn.MAIN_CATEGORY, PdfColumn.SUBCATEGORY, PdfColumn.AMOUNT), "Unmapped")
        expect.that(detailed.keys).containsExactly(Triple("Travel", "Fuel", "USD"))
    }

    @Test
    fun pdfRowsCanBeSortedNewestFirst() {
        val account = buildAccount1()
        repository.insertTransaction(account.id, expense1, date = base, comment = "old")
        repository.insertTransaction(account.id, income1, date = base.plusDays(1), comment = "new")
        val rows = File.createTempFile("pdf-order-", ".jsonl", context.cacheDir)
        try {
            val exporter = PdfExporter(account, currencyContext, null, false,
                "dd/MM/yyyy", '.', false, defaultPdfColumns).apply { newestFirst = true }
            expect.that(exporter.exportRows(context, rows).isSuccess).isTrue()
            expect.that(rows.readLines().map { org.json.JSONObject(it).getString("notes") })
                .containsExactly("new", "old").inOrder()
        } finally {
            rows.delete()
        }
    }

    @Test
    fun pdfAndFilteredExportsCannotResetTransactions() {
        expect.that(canResetAfterExport(ExportFormat.CSV, false, false)).isTrue()
        expect.that(canResetAfterExport(ExportFormat.CSV, true, false)).isFalse()
        expect.that(canResetAfterExport(ExportFormat.CSV, false, true)).isFalse()
        expect.that(canResetAfterExport(ExportFormat.PDF, false, false)).isFalse()
        expect.that(canResetAfterExport(ExportFormat.PDF_SUMMARY, false, false)).isFalse()
        expect.that(shouldMarkExported(ExportFormat.PDF)).isFalse()
        expect.that(shouldMarkExported(ExportFormat.PDF_SUMMARY)).isFalse()
        expect.that(shouldMarkExported(ExportFormat.XLSX)).isTrue()
    }

    @Test
    fun pdfWithNoSelectedColumnsDoesNotCreateFile() {
        val exporter = PdfExporter(buildAccount1(), currencyContext, null, false, "dd/MM/yyyy", '.', false, emptyList())
        var opened = false
        val result = exporter.export(context, lazy { opened = true; Result.success(DocumentFile.fromFile(outFile)) }, false)
        expect.that(result.isFailure).isTrue()
        expect.that(opened).isFalse()
    }

    companion object {
        private const val FILE_NAME = "TEST"
    }
}
