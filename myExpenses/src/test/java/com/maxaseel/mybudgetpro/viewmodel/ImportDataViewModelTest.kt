package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Date
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.findAnyOpenByLabel
import com.maxaseel.mybudgetpro.db2.archive
import com.maxaseel.mybudgetpro.db2.findCategory
import com.maxaseel.mybudgetpro.db2.findParty
import com.maxaseel.mybudgetpro.db2.loadTransaction
import com.maxaseel.mybudgetpro.db2.loadTransactions
import com.maxaseel.mybudgetpro.db2.updateTransaction
import com.maxaseel.mybudgetpro.export.CategoryInfo
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.io.CSVParser
import com.maxaseel.mybudgetpro.io.CsvImportHistory
import com.maxaseel.mybudgetpro.io.csvAtomicOperation
import com.maxaseel.mybudgetpro.io.ImportAccount
import com.maxaseel.mybudgetpro.io.ImportTransaction
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.provider.filter.AmountCriterion
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.DbUtils
import com.maxaseel.mybudgetpro.provider.getBackupDbFile
import com.maxaseel.mybudgetpro.provider.filter.FilterPersistence
import com.maxaseel.mybudgetpro.provider.filter.Operation
import com.maxaseel.mybudgetpro.util.epoch2LocalDate
import org.apache.commons.csv.CSVFormat

// Concrete implementation for testing
class TestImportDataViewModel(
    application: Application
) : ImportDataViewModel(application) {
    override val format: String = "TestFormat"
}

@RunWith(AndroidJUnit4::class)
class ImportDataViewModelTest : BaseViewModelTest() {

    private lateinit var viewModel: ImportDataViewModel

    private val uri = "file:///data.qif".toUri()
    private val testCurrency = CurrencyUnit.DebugInstance

    private fun <T> LiveData<Result<T>>.awaitCsv(): Result<T> {
        var result: Result<T>? = null
        val observer = Observer<Result<T>> { result = it }
        observeForever(observer)
        try {
            val deadline = System.currentTimeMillis() + 20000
            while (result == null && System.currentTimeMillis() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10)
            }
            return checkNotNull(result) { "CSV import did not finish" }
        } finally {
            removeObserver(observer)
        }
    }

    @Test
    fun csvImportDefaultsToSkippingExistingButAllowsExplicitOverride() {
        val account = insertAccount("CSV option", currency = testCurrency.code)
        val model = CsvImportViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val mapping = intArrayOf(R.string.date, R.string.payer_or_payee, R.string.reference_number,
            R.string.amount, R.string.notes)
        val records = CSVFormat.DEFAULT.withDelimiter(';')
            .parse("08/12/2026;Ali;001;-5.00;note".reader()).records
        val config = AccountConfiguration(account, testCurrency.code, AccountType.BANK)
        fun runImport(ignoreExisting: Boolean? = null): List<ImportResult> {
            val result = if (ignoreExisting == null) {
                model.importData(records, mapping, QifDateFormat.EU, false, config, uri)
            } else {
                model.importData(records, mapping, QifDateFormat.EU, false, config, uri, ignoreExisting)
            }
            return result.awaitCsv().getOrThrow()
        }
        assertThat(runImport().single()).isEqualTo(ImportResult("CSV option", 1, 0))
        assertThat(runImport().single()).isEqualTo(ImportResult("CSV option", 0, 1))
        assertThat(runImport(true).single()).isEqualTo(ImportResult("CSV option", 1, 0))
        assertThat(runBlocking { repository.loadTransactions(account, limit = null) }).hasSize(2)
    }

    @Test
    fun csvReimportSkipsExistingRowsAndCanExplicitlyAllowDuplicates() = runBlocking {
        val mapping = intArrayOf(R.string.date, R.string.payer_or_payee, R.string.reference_number,
            R.string.category, R.string.subcategory, R.string.account, R.string.amount, R.string.notes)
        val first = "٨/١٢/٢٠٢٦;اسم;001;نقل;فرعي;CSV A;-٥٠٠;ملاحظة ١"
        val different = "٨/١٢/٢٠٢٦;اسم;002;نقل;فرعي;CSV A;-٥٠٠;ملاحظة ٢"
        val otherAccount = first.replace("CSV A", "CSV B")
        val newRow = "٩/١٢/٢٠٢٦;اسم;003;نقل;فرعي;CSV A;-٥٠٠;جديد"
        fun parser(rows: List<String>): CSVParser {
            val records = CSVFormat.DEFAULT.withDelimiter(';').parse(rows.joinToString("\n").reader()).records
            return CSVParser(application, records, mapping, QifDateFormat.EU, testCurrency,
                AccountType.BANK, " > ", true).also { it.parse() }
        }
        suspend fun runImport(rows: List<String>, skip: Boolean): List<ImportResult> {
            val parsed = parser(rows)
            viewModel.insertAccounts(parsed.accounts, testCurrency, uri)
            viewModel.insertPayees(parsed.payees)
            viewModel.insertCategories(parsed.categories, false, " > ")
            return viewModel.insertTransactions(parsed.accounts, testCurrency, false,
                skipExisting = skip, mappedFields = mapping.toSet()).filterNotNull()
        }

        val initial = runImport(listOf(first, first, different, otherAccount), true)
        assertThat(initial.sumOf { it.successCount }).isEqualTo(3)
        assertThat(initial.sumOf { it.skippedCount }).isEqualTo(1)
        val accountA = repository.findAnyOpenByLabel("CSV A")!!
        val accountB = repository.findAnyOpenByLabel("CSV B")!!
        val filter = FilterPersistence(dataStore, MyExpensesViewModel.prefNameForCriteria(accountA))
        try {
            filter.persist(AmountCriterion(Operation.EQ, listOf(-1L), testCurrency.code, false))
            val again = runImport(listOf(first, first, different, otherAccount, newRow), true)
            assertThat(again.sumOf { it.successCount }).isEqualTo(1)
            assertThat(again.sumOf { it.skippedCount }).isEqualTo(4)
        } finally {
            filter.persist(emptyList())
        }
        val saved = repository.loadTransactions(accountA, limit = null)
        assertThat(saved.map { it.referenceNumber }).containsExactly("001", "002", "003")
        assertThat(saved.map { it.comment }).containsExactly("ملاحظة ١", "ملاحظة ٢", "جديد")
        assertThat(repository.loadTransactions(accountB, limit = null)).hasSize(1)

        val allowed = runImport(listOf(first, otherAccount), false)
        assertThat(allowed.sumOf { it.successCount }).isEqualTo(2)
        assertThat(allowed.sumOf { it.skippedCount }).isEqualTo(0)
        assertThat(repository.loadTransactions(accountA, limit = null)).hasSize(4)
        assertThat(repository.loadTransactions(accountB, limit = null)).hasSize(2)
    }

    @Test
    fun reimportWithBlankCategoryPreservesManuallyClassifiedTransaction() {
        val account = insertAccount("Classified CSV", currency = testCurrency.code)
        val model = CsvImportViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val mapping = intArrayOf(
            R.string.date, R.string.payer_or_payee, R.string.reference_number,
            R.string.amount, R.string.category, R.string.subcategory
        )
        val config = AccountConfiguration(account, testCurrency.code, AccountType.BANK)
        fun import(category: String = "", subcategory: String = "", reference: String = "001"): ImportResult {
            val rows = CSVFormat.DEFAULT.withDelimiter(';')
                .parse("08/12/2026;Ali;$reference;-5.00;$category;$subcategory".reader()).records
            return model.importData(rows, mapping, QifDateFormat.EU, false, config, uri)
                .awaitCsv().getOrThrow().single()
        }
        assertThat(import()).isEqualTo(ImportResult("Classified CSV", 1, 0))
        viewModel.insertCategories(setOf(CategoryInfo("Food > Bakery")), false, " > ")
        val parent = checkNotNull(repository.findCategory("Food"))
        val child = checkNotNull(repository.findCategory("Bakery", parent))
        val saved = runBlocking { repository.loadTransactions(account).single() }
        repository.updateTransaction(saved.copy(categoryId = child))

        assertThat(import()).isEqualTo(ImportResult("Classified CSV", 0, 1))
        val after = runBlocking { repository.loadTransactions(account).single() }
        assertThat(after.id).isEqualTo(saved.id)
        assertThat(after.categoryId).isEqualTo(child)
        assertThat(import("Food", "Bakery")).isEqualTo(ImportResult("Classified CSV", 0, 1))
        assertThat(import("Transport", "Bus")).isEqualTo(ImportResult("Classified CSV", 0, 1))
        assertThat(runBlocking { repository.loadTransactions(account).single() }.categoryId).isEqualTo(child)
        assertThat(import("Transport", "Bus", "002")).isEqualTo(ImportResult("Classified CSV", 1, 0))
        assertThat(import("Food", "Bakery", "")).isEqualTo(ImportResult("Classified CSV", 1, 0))
        assertThat(import("Transport", "Bus", "")).isEqualTo(ImportResult("Classified CSV", 1, 0))
    }

    @Test
    fun csvKeepsDatesWithDirectionMarksAndAbortsBeforeSavingInvalidDates() {
        val account = insertAccount("CSV dates", currency = testCurrency.code)
        val model = CsvImportViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val config = AccountConfiguration(account, testCurrency.code, AccountType.BANK)
        val mapping = intArrayOf(R.string.date, R.string.amount)
        fun import(text: String): Result<List<ImportResult>> {
            val rows = CSVFormat.DEFAULT.withDelimiter(';').parse(text.reader()).records.drop(1)
            return model.importData(rows, mapping, QifDateFormat.EU, false, config, uri)
                .awaitCsv()
        }
        val marked = "Date;Amount\n23\u200f/12\u200f/2026;-5\n30\u200f/12\u200f/2026;-6"
        for (badDate in listOf("not a date", "", "31/02/2026")) {
            val error = import("$marked\n$badDate;-7").exceptionOrNull()
                as com.maxaseel.mybudgetpro.io.CsvInvalidDateException
            assertThat(error.recordNumber).isEqualTo(4L)
            assertThat(error.field).isEqualTo(R.string.date)
            assertThat(runBlocking { repository.loadTransactions(account) }).isEmpty()
        }

        assertThat(import(marked).getOrThrow().single().successCount).isEqualTo(2)
        val dates = runBlocking { repository.loadTransactions(account) }.map { epoch2LocalDate(it.date) }
        assertThat(dates).containsExactly(LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 30))
    }

    @Test
    fun csvHistoryUndoProtectsEditedTransactionsAndUndoesAnUnchangedBatch() {
        val account = insertAccount("CSV history", currency = testCurrency.code)
        val model = CsvImportViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val config = AccountConfiguration(account, testCurrency.code, AccountType.BANK)
        val mapping = intArrayOf(R.string.date, R.string.amount, R.string.notes)
        fun import(note: String) {
            val records = CSVFormat.DEFAULT.withDelimiter(';')
                .parse("08/12/2026;-5.00;$note".reader()).records
            model.importData(records, mapping, QifDateFormat.EU, false, config, uri)
                .awaitCsv().getOrThrow()
        }
        fun batches() = runBlocking {
            contentResolver.csvAtomicOperation { CsvImportHistory.batches(it) }
        }
        fun undo(id: Long) = runBlocking {
            contentResolver.csvAtomicOperation { db ->
                CsvImportHistory.undo(db, id) { repository.deleteTransaction(it, inBulk = true) }
            }
        }
        import("first")
        val firstBatch = batches().first()
        assertThat(firstBatch.file).isEqualTo("data.qif")
        assertThat(firstBatch.added).isEqualTo(1)
        val first = runBlocking { repository.loadTransactions(account).single() }
        repository.updateTransaction(first.copy(comment = "edited later"))
        assertThat(undo(firstBatch.id)).isFalse()
        import("second")
        val secondBatch = batches().first()
        assertThat(undo(secondBatch.id)).isTrue()
        assertThat(undo(secondBatch.id)).isFalse()
        val remaining = runBlocking { repository.loadTransactions(account) }
        assertThat(remaining.map { it.comment }).containsExactly("edited later")
        assertThat(batches().first().undone).isTrue()
    }

    @Test
    fun csvHistoryRefusesUndoAfterEditingASplitPart() {
        val account = insertAccount("CSV split history", currency = testCurrency.code)
        val model = CsvImportViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val mapping = intArrayOf(R.string.date, R.string.amount, R.string.split_transaction, R.string.notes)
        val records = CSVFormat.DEFAULT.withDelimiter(';').parse(
            "08/12/2026;-10;*;parent\n08/12/2026;-3;-;part 1\n08/12/2026;-7;-;part 2".reader()
        ).records
        model.importData(records, mapping, QifDateFormat.EU, false,
            AccountConfiguration(account, testCurrency.code, AccountType.BANK), uri)
            .awaitCsv().getOrThrow()
        val parent = runBlocking { repository.loadTransactions(account).single() }
        val part = repository.loadTransaction(parent.id).splitParts!!.first().data
        repository.updateTransaction(part.copy(comment = "edited split"))
        runBlocking {
            val batch = contentResolver.csvAtomicOperation { CsvImportHistory.batches(it).first() }
            assertThat(contentResolver.csvAtomicOperation { db ->
                CsvImportHistory.undo(db, batch.id) { repository.deleteTransaction(it, inBulk = true) }
            }).isFalse()
        }
        assertThat(repository.loadTransaction(parent.id).splitParts!!.map { it.data.comment })
            .contains("edited split")
    }

    @Test
    fun csvImportRollsBackEarlierRowsAndHistoryWhenLaterSplitIsInvalid() {
        val account = insertAccount("CSV rollback", currency = testCurrency.code)
        val model = CsvImportViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val mapping = intArrayOf(R.string.date, R.string.amount, R.string.split_transaction,
            R.string.notes, R.string.category, R.string.payer_or_payee)
        val records = CSVFormat.DEFAULT.withDelimiter(';').parse(
            ("08/12/2026;-5;;first;Temporary category;Temporary payee\n" +
                "08/12/2026;-10;*;parent;;\n08/12/2026;-3;-;part;;").reader()
        ).records
        val result = model.importData(records, mapping, QifDateFormat.EU, false,
            AccountConfiguration(account, testCurrency.code, AccountType.BANK), uri)
            .awaitCsv()
        assertThat(result.exceptionOrNull()).isInstanceOf(InvalidDataException::class.java)
        assertThat(result.exceptionOrNull()?.message).isEqualTo("Sum of splits must equal parent amount.")
        assertThat(repository.findCategory("Temporary category")).isEqualTo(-1L)
        assertThat(repository.findParty("Temporary payee")).isNull()
        assertThat(runBlocking { repository.loadTransactions(account) }).isEmpty()
        assertThat(runBlocking { contentResolver.csvAtomicOperation { CsvImportHistory.batches(it) } }).isEmpty()
    }

    @Test
    fun backupRestoreRecoversImportedTransactionsAndTheirUndoHistory() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(application)
        val account = insertAccount("CSV backup", currency = testCurrency.code)
        val model = CsvImportViewModel(application, SavedStateHandle())
        application.appComponent.inject(model)
        val config = AccountConfiguration(account, testCurrency.code, AccountType.BANK)
        val mapping = intArrayOf(R.string.date, R.string.amount, R.string.notes)
        fun import(note: String) {
            val records = CSVFormat.DEFAULT.withDelimiter(';')
                .parse("08/12/2026;-5.00;$note".reader()).records
            model.importData(records, mapping, QifDateFormat.EU, false, config, uri)
                .awaitCsv().getOrThrow()
        }
        val folder = java.nio.file.Files.createTempDirectory(application.cacheDir.toPath(), "csv-backup-").toFile()
        try {
            import("before backup")
            val client = contentResolver.acquireContentProviderClient(TransactionProvider.AUTHORITY)!!
            try {
                val provider = client.localContentProvider as TransactionProvider
                assertThat(provider.backup(application, folder, false).isSuccess).isTrue()
            } finally {
                client.close()
            }
            import("after backup")
            assertThat(DbUtils.restore(application, getBackupDbFile(folder), false)).isTrue()
            assertThat(runBlocking { repository.loadTransactions(account).map { it.comment } })
                .containsExactly("before backup")
            runBlocking {
                val batches = contentResolver.csvAtomicOperation { CsvImportHistory.batches(it) }
                assertThat(batches).hasSize(1)
                assertThat(contentResolver.csvAtomicOperation { db ->
                    CsvImportHistory.undo(db, batches.single().id) { repository.deleteTransaction(it, inBulk = true) }
                }).isTrue()
                assertThat(repository.loadTransactions(account)).isEmpty()
            }
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun csvAtomicOperationRollsBackOnCancellation() {
        runBlocking {
            try {
                contentResolver.csvAtomicOperation { db ->
                    db.execSQL("INSERT INTO csv_import_batches (file_name,imported_at,imported_count,skipped_count) VALUES ('cancelled',1,0,0)")
                    throw kotlinx.coroutines.CancellationException("interrupted")
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                // Expected interruption.
            }
            assertThat(contentResolver.csvAtomicOperation { CsvImportHistory.batches(it) }).isEmpty()
        }
    }

    @Before
    fun setUp() {
        // Provide a concrete implementation of the ViewModel with mocked dependencies
        viewModel = TestImportDataViewModel(ApplicationProvider.getApplicationContext())
        application.appComponent.inject(viewModel)
    }

    @Test
    fun `insertAccounts creates new account when it does not exist`() {
        // Arrange
        val newAccountName = "New Bank Account"
        val importAccounts = listOf(ImportAccount(memo = newAccountName))

        // Act
        val importCount = viewModel.insertAccounts(importAccounts, testCurrency, uri)

        // Assert
        assertThat(importCount).isEqualTo(1)
    }

    @Test
    fun `insertAccounts reuses existing account if found`() {
        // Arrange
        val existingAccountName = "Existing Account"
        insertAccount(existingAccountName)
        val importAccounts = listOf(ImportAccount(memo = existingAccountName))
        // Act
        val importCount = viewModel.insertAccounts(importAccounts, testCurrency, uri)

        // Assert
        assertThat(importCount).isEqualTo(0)
    }

    @Test
    fun `insertAccounts uses default name from URI if import account label is empty`() {
        // Arrange
        val importAccounts = listOf(ImportAccount(memo = "")) // Empty label

        // Act
        val importCount = viewModel.insertAccounts(importAccounts, testCurrency, uri)

        // Assert
        assertThat(importCount).isEqualTo(1)
        assertThat(repository.findAnyOpenByLabel("data")).isNotNull()
    }

    @Test
    fun insertTransaction() {
        // Arrange
        val importAccounts = listOf(
            ImportAccount(
                memo = "test",
                transactions = listOf(
                    ImportTransaction(
                        date = Date(),
                        valueDate = null,
                        amount = BigDecimal.TEN,
                        payee = "Joe",
                        memo = "Comment",
                        category = "Grocery",
                        categoryClass = null,
                        toAccount = null,
                        toAmount = null,
                        status = "X",
                        number = "1",
                        method = null,
                        tags = null,
                        splits = null
                    )
                )
            )
        )

        // Act
        val importCount = viewModel.insertAccounts(importAccounts, testCurrency, uri)

        // Assert
        assertThat(importCount).isEqualTo(1)
        val account = repository.findAnyOpenByLabel("test")
        assertThat(account).isNotNull()
        runBlocking {
            viewModel.insertCategories(setOf(CategoryInfo("Grocery")), false)
            viewModel.insertPayees(setOf("Joe"))
            viewModel.insertTransactions(importAccounts, testCurrency, false)
            val transactions = repository.loadTransactions(account!!)
            assertThat(transactions).hasSize(1)
            val party = repository.findParty("Joe")
            val category = repository.findCategory("Grocery")
            assertThat(party).isNotNull()
            assertThat(category).isNotNull()
            val transaction = transactions[0]
            assertThat(transaction.payeeId).isEqualTo(party)
            assertThat(transaction.comment).isEqualTo("Comment")
            assertThat(transaction.categoryId).isEqualTo(category)
            assertThat(transaction.amount).isEqualTo(1000)
            assertThat(transaction.crStatus).isEqualTo(CrStatus.RECONCILED)
            assertThat(epoch2LocalDate(transaction.date)).isEqualTo(LocalDate.now())
            assertThat(transaction.referenceNumber).isEqualTo("1")
            repository.archive(account, LocalDate.now() to LocalDate.now())
            val repeated = viewModel.insertTransactions(importAccounts, testCurrency, false,
                skipExisting = true, mappedFields = setOf(R.string.date, R.string.amount,
                    R.string.payer_or_payee, R.string.reference_number, R.string.notes, R.string.category))
                .filterNotNull()
            assertThat(repeated.sumOf { it.successCount }).isEqualTo(0)
            assertThat(repeated.sumOf { it.skippedCount }).isEqualTo(1)
        }
    }

    @Test
    fun `insertCategories creates parent and child categories with custom separator`() {
        runBlocking {
            viewModel.insertCategories(setOf(CategoryInfo("Food > Baker")), false, " > ")
            val parentCategory = repository.findCategory("Food")
            val childCategory = repository.findCategory("Baker", parentCategory)
            assertThat(parentCategory).isNotNull()
            assertThat(childCategory).isNotNull()
        }
    }

    @Test
    fun insertTransfer() {
        // Arrange
        val date = Date()
        val importAccounts = listOf(
            ImportAccount(
                memo = "test2",
                transactions = listOf(
                    ImportTransaction(
                        date = date,
                        valueDate = null,
                        amount = BigDecimal.TEN.negate(),
                        payee = null,
                        memo = "Comment",
                        category = null,
                        categoryClass = null,
                        toAccount = "test",
                        toAmount = null,
                        status = "X",
                        number = null,
                        method = null,
                        tags = null,
                        splits = null
                    )
                )
            ),
            ImportAccount(
                memo = "test",
                transactions = listOf(
                    ImportTransaction(
                        date = date,
                        valueDate = null,
                        amount = BigDecimal.TEN,
                        payee = null,
                        memo = "Comment",
                        category = null,
                        categoryClass = null,
                        toAccount = "test2",
                        toAmount = null,
                        status = "X",
                        number = null,
                        method = null,
                        tags = null,
                        splits = null
                    )
                )
            )
        )

        // Act
        val importCount = viewModel.insertAccounts(importAccounts, testCurrency, uri)

        // Assert
        assertThat(importCount).isEqualTo(2)
        val account = repository.findAnyOpenByLabel("test")
        val transferAccount = repository.findAnyOpenByLabel("test2")
        assertThat(account).isNotNull()
        assertThat(transferAccount).isNotNull()
        runBlocking {
            viewModel.insertTransactions(importAccounts, testCurrency, false)
            val transactions = repository.loadTransactions(account!!)
            assertThat(transactions).hasSize(1)
            val transaction = transactions[0]
            assertThat(transaction.comment).isEqualTo("Comment")
            assertThat(transaction.amount).isEqualTo(1000)
            assertThat(transaction.crStatus).isEqualTo(CrStatus.RECONCILED)
            assertThat(epoch2LocalDate(transaction.date)).isEqualTo(LocalDate.now())
            assertThat(transaction.transferAccountId).isEqualTo(transferAccount)
            assertThat(transaction.transferPeerId).isNotNull()
            val repeated = viewModel.insertTransactions(importAccounts, testCurrency, false,
                skipExisting = true, mappedFields = setOf(R.string.date, R.string.amount, R.string.notes))
                .filterNotNull()
            assertThat(repeated.sumOf { it.successCount }).isEqualTo(0)
            assertThat(repeated.sumOf { it.skippedCount }).isEqualTo(1)
            assertThat(repository.loadTransactions(account, limit = null)).hasSize(1)
        }
    }

    @Test
    fun insertSplitTransaction() {
        // Arrange
        val importAccounts = listOf(
            ImportAccount(
                memo = "test",
                transactions = listOf(
                    ImportTransaction(
                        date = Date(),
                        valueDate = null,
                        amount = BigDecimal.TEN,
                        payee = "Joe",
                        memo = "Comment",
                        category = null,
                        categoryClass = null,
                        toAccount = null,
                        toAmount = null,
                        status = "X",
                        number = "1",
                        method = null,
                        tags = null,
                        splits = listOf(
                            ImportTransaction(
                                date = Date(),
                                valueDate = null,
                                amount = BigDecimal(5),
                                payee = null,
                                memo = "Comment 1",
                                category = "Grocery",
                                categoryClass = null,
                                toAccount = null,
                                toAmount = null,
                                status = "X",
                                number = "1",
                                method = null,
                                tags = null,
                                splits = null
                            ),
                            ImportTransaction(
                                date = Date(),
                                valueDate = null,
                                amount = BigDecimal(5),
                                payee = null,
                                memo = "Comment 2",
                                category = "Sports",
                                categoryClass = null,
                                toAccount = null,
                                toAmount = null,
                                status = "X",
                                number = "1",
                                method = null,
                                tags = null,
                                splits = null
                            )
                        )
                    )
                )
            )
        )

        // Act
        val importCount = viewModel.insertAccounts(importAccounts, testCurrency, uri)

        // Assert
        assertThat(importCount).isEqualTo(1)
        val account = repository.findAnyOpenByLabel("test")
        assertThat(account).isNotNull()
        runBlocking {
            viewModel.insertCategories(
                setOf(CategoryInfo("Grocery"), CategoryInfo("Sports")),
                false
            )
            viewModel.insertPayees(setOf("Joe"))
            viewModel.insertTransactions(importAccounts, testCurrency, false)
            val transactions = repository.loadTransactions(account!!)
            assertThat(transactions).hasSize(1)
            val party = repository.findParty("Joe")
            val category1 = repository.findCategory("Grocery")
            val category2 = repository.findCategory("Sports")
            assertThat(party).isNotNull()
            assertThat(category1).isNotNull()
            assertThat(category2).isNotNull()
            val transaction = transactions[0]
            assertThat(transaction.payeeId).isEqualTo(party)
            assertThat(transaction.comment).isEqualTo("Comment")
            assertThat(transaction.isSplit).isTrue()
            assertThat(transaction.amount).isEqualTo(1000)
            assertThat(transaction.crStatus).isEqualTo(CrStatus.RECONCILED)
            assertThat(epoch2LocalDate(transaction.date)).isEqualTo(LocalDate.now())
            assertThat(transaction.referenceNumber).isEqualTo("1")
            val splitTransaction = repository.loadTransaction(transaction.id)
            val parts = splitTransaction.splitParts
            assertThat(parts).hasSize(2)
            assertThat(
                parts!!.count { (data, _, _) ->
                    data.amount == 500L && data.comment == "Comment 1" &&
                        data.categoryId == category1
                }
            ).isEqualTo(1)
            assertThat(
                parts.count { (data, _, _) ->
                    data.amount == 500L && data.comment == "Comment 2" &&
                        data.categoryId == category2
                }
            ).isEqualTo(1)
            val repeated = viewModel.insertTransactions(importAccounts, testCurrency, false,
                skipExisting = true, mappedFields = setOf(R.string.date, R.string.amount,
                    R.string.payer_or_payee, R.string.reference_number, R.string.notes, R.string.category))
                .filterNotNull()
            assertThat(repeated.sumOf { it.successCount }).isEqualTo(0)
            assertThat(repeated.sumOf { it.skippedCount }).isEqualTo(1)
            repository.archive(account, LocalDate.now() to LocalDate.now())
            val archived = viewModel.insertTransactions(importAccounts, testCurrency, false,
                skipExisting = true, mappedFields = setOf(R.string.date, R.string.amount,
                    R.string.payer_or_payee, R.string.reference_number, R.string.notes, R.string.category))
                .filterNotNull()
            assertThat(archived.sumOf { it.successCount }).isEqualTo(0)
            assertThat(archived.sumOf { it.skippedCount }).isEqualTo(1)
        }
    }
}
