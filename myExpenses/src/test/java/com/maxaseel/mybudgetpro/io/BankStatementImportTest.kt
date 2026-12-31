// CSV fixtures use escaped tabs and newlines to make the separators explicit.
@file:Suppress("StringShouldBeRawString")

package com.maxaseel.mybudgetpro.io

import android.net.Uri
import android.os.Looper
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.findAnyOpenByLabel
import com.maxaseel.mybudgetpro.db2.loadSplitParts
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
    private val mapping =
        intArrayOf(
            R.string.date, R.string.payer_or_payee, R.string.reference_number,
            R.string.category, R.string.subcategory, R.string.discard, R.string.amount,
            R.string.notes,
            R.string.notes_2, R.string.discard
        )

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
    fun genericCsvUsesEachExistingAccountCurrency() = runBlocking {
        val existing = insertAccount("Existing yen account", currency = "JPY")
        val file = File.createTempFile("generic-currencies-", ".csv", application.cacheDir)
        file.writeText(
            "Date;Account;Amount\n" +
                "23/12/2026;New euro account;12.50\n" +
                "23/12/2026;Existing yen account;3.00\n"
        )
        try {
            val model = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(model)
            val uri = Uri.fromFile(file)
            assertThat(await(model.parseFile(uri, ';', "UTF-8")).isSuccess).isTrue()
            assertThat(model.arabicStatement).isFalse()
            assertThat(
                await(
                    model.importData(
                        model.dataFlow.value.drop(1),
                        intArrayOf(R.string.date, R.string.account, R.string.amount),
                        QifDateFormat.EU,
                        false,
                        AccountConfiguration(0L, "EUR", AccountType.CASH),
                        uri
                    )
                ).isSuccess
            ).isTrue()
            val created = checkNotNull(repository.findAnyOpenByLabel("New euro account"))
            assertThat(repository.loadTransactions(created).single().amount).isEqualTo(1250L)
            assertThat(repository.loadTransactions(existing).single().amount).isEqualTo(3L)
        } finally {
            file.delete()
        }
    }

    @Test
    fun currencylessImportRejectsUnrepresentableAmountsBeforeCreatingAccounts() = runBlocking {
        insertAccount("Precision control", currency = "JPY")
        assertThat(currencyContext["XXX"].fractionDigits).isEqualTo(8)
        val file = File.createTempFile("no-currency-precision-", ".csv", application.cacheDir)
        try {
            val examples = listOf(
                "Date;Account;Amount\n12/12/2026;Precise account;1.123456789" to "Precise account",
                "Date;Account;Amount\n12/12/2026;Large account;10000000000" to "Large account",
                ("التاريخ;الاسم;رقم الحوالة;الفئة الرئيسية;فئة فرعية;الحساب;المبلغ;ملاحظات\n" +
                    "12/12/2026;Person;;;;Arabic account;1,123456789;Note") to "Arabic account"
            )
            examples.forEach { (contents, accountName) ->
                file.writeText(contents)
                val model = CsvImportViewModel(application, SavedStateHandle())
                application.appComponent.inject(model)
                val uri = Uri.fromFile(file)
                assertThat(await(model.parseFile(uri, ';', "UTF-8")).isSuccess).isTrue()
                val columns = if (model.arabicStatement) {
                    intArrayOf(
                        R.string.date, R.string.payer_or_payee, R.string.reference_number,
                        R.string.category, R.string.subcategory, R.string.account, R.string.amount, R.string.notes
                    )
                } else intArrayOf(R.string.date, R.string.account, R.string.amount)
                val result = await(
                    model.importData(
                        model.dataFlow.value.drop(1), columns, QifDateFormat.EU, false,
                        AccountConfiguration(0L, "XXX", AccountType.CASH), uri
                    )
                )
                assertThat(result.isFailure).isTrue()
                assertThat(repository.findAnyOpenByLabel(accountName)).isNull()
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun currencylessImportRejectsOversizedExistingAccountAmountBeforeAnyWrites() = runBlocking {
        val existing = insertAccount("Existing oversized yen", currency = "JPY")
        val file = File.createTempFile("no-currency-mixed-", ".csv", application.cacheDir)
        file.writeText(
            "Date;Account;Amount\n" +
                "12/12/2026;New account before failure;25\n" +
                "12/12/2026;Existing oversized yen;1000000000000000000"
        )
        try {
            val model = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(model)
            val uri = Uri.fromFile(file)
            assertThat(await(model.parseFile(uri, ';', "UTF-8")).isSuccess).isTrue()
            val result = await(
                model.importData(
                    model.dataFlow.value.drop(1),
                    intArrayOf(R.string.date, R.string.account, R.string.amount),
                    QifDateFormat.EU, false, AccountConfiguration(0L, "XXX", AccountType.CASH), uri
                )
            )
            assertThat(result.isFailure).isTrue()
            assertThat(repository.findAnyOpenByLabel("New account before failure")).isNull()
            assertThat(repository.loadTransactions(existing)).isEmpty()
        } finally {
            file.delete()
        }
    }

    @Test
    fun currencylessImportUsesExistingAccountCurrencyForSplitParts(): Unit = runBlocking {
        val existing = insertAccount("Existing split yen", currency = "JPY")
        val file = File.createTempFile("no-currency-split-", ".csv", application.cacheDir)
        file.writeText(
            "Date;Account;Amount;Split;Category\n" +
                "12/12/2026;Existing split yen;10000000000;*;\n" +
                "12/12/2026;;6000000000;-;Food\n" +
                "12/12/2026;;4000000000;-;Housing"
        )
        try {
            val model = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(model)
            val uri = Uri.fromFile(file)
            assertThat(await(model.parseFile(uri, ';', "UTF-8")).isSuccess).isTrue()
            val result = await(
                model.importData(
                    model.dataFlow.value.drop(1),
                    intArrayOf(R.string.date, R.string.account, R.string.amount, R.string.split_transaction, R.string.category),
                    QifDateFormat.EU, false, AccountConfiguration(0L, "XXX", AccountType.CASH), uri
                )
            )
            assertThat(result.isSuccess).isTrue()
            val parent = repository.loadTransactions(existing).single()
            assertThat(parent.amount).isEqualTo(10000000000L)
            assertThat(repository.loadSplitParts(parent.id).map { it.amount })
                .containsExactly(6000000000L, 4000000000L)
        } finally {
            file.delete()
        }
    }

    @Test
    fun currencylessSplitRejectsExcessPrecisionBeforeCreatingAccount() = runBlocking {
        insertAccount("Split precision control", currency = "JPY")
        val file = File.createTempFile("no-currency-split-precision-", ".csv", application.cacheDir)
        file.writeText(
            "Date;Account;Amount;Split\n" +
                "12/12/2026;New split account;1;*\n" +
                "12/12/2026;;0.500000001;-\n" +
                "12/12/2026;;0.499999999;-"
        )
        try {
            val model = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(model)
            val uri = Uri.fromFile(file)
            assertThat(await(model.parseFile(uri, ';', "UTF-8")).isSuccess).isTrue()
            val result = await(
                model.importData(
                    model.dataFlow.value.drop(1),
                    intArrayOf(R.string.date, R.string.account, R.string.amount, R.string.split_transaction),
                    QifDateFormat.EU, false, AccountConfiguration(0L, "XXX", AccountType.CASH), uri
                )
            )
            assertThat(result.isFailure).isTrue()
            assertThat(repository.findAnyOpenByLabel("New split account")).isNull()
        } finally {
            file.delete()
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
            val parsed =
                await(
                    viewModel.parseFile(
                        uri,
                        ';',
                        "UTF-8",
                        "النقل",
                        "Statement target",
                        account,
                        true
                    )
                )
            assertThat(parsed.isSuccess).isTrue()
            assertThat(viewModel.bankStatement).isTrue()
            assertThat(viewModel.dataFlow.value[1][9]).isEqualTo(original)
            val config =
                AccountConfiguration(account, currencyContext.homeCurrencyString, AccountType.BANK)
            fun import() = viewModel.importData(
                viewModel.dataFlow.value.drop(1),
                mapping,
                QifDateFormat.EU,
                false,
                config,
                uri,
                ignoreExistingTransactions = true
            )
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
            assertImportedAmount(transaction.amount, "-165000")
            assertThat(transaction.comment).isEqualTo("2522575")
            assertThat(transaction.comment2).isEqualTo(original)
            assertThat(transaction.categoryPath).isEqualTo("النقل")
        } finally {
            file.delete()
        }
    }

    private val walletDeposit = "عليكم الى حساب محفظة جيب مقابل ايداع نقدي(محفظة جيب ) " +
        "رقم السند 90217 باسم :عبدالله أحمد محمد سالم المبلغ: 8000 " +
        "رقم المرجع: 17944886955253 المودع: عاصم يحيى أحمد ملاحظات:"

    @Test
    fun importsStatementWithoutChoosingCategory() = runBlocking {
        val account = insertAccount("Uncategorized statement")
        val file = File.createTempFile("statement-no-category-", ".csv", application.cacheDir)
        file.writeText("$header\n0\t8000\t0\t \tقبض\t0007\t2026-12-23\t$walletDeposit")
        try {
            val uri = Uri.fromFile(file)
            val model = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(model)
            assertThat(
                await(model.parseFile(uri, ';', "UTF-8", "", "Uncategorized statement", account)).isSuccess
            ).isTrue()
            val row = model.dataFlow.value[1]
            assertThat(row[3]).isEmpty()
            assertThat(BankStatementCsv.invalidColumns(row)).isEmpty()
            assertThat(
                CsvImportReview.build(model.dataFlow.value, 0, true, model::isSelected).selectedReady
            ).containsExactly(1)
            assertThat(
                await(
                    model.importData(
                        listOf(row), mapping, QifDateFormat.EU, false,
                        AccountConfiguration(account, currencyContext.homeCurrencyString, AccountType.BANK), uri
                    )
                ).isSuccess
            ).isTrue()
            val transaction = repository.loadTransactions(account).single()
            assertThat(transaction.categoryId).isNull()
            assertThat(transaction.payeeName).isEqualTo("عبدالله أحمد محمد سالم")
            assertImportedAmount(transaction.amount, "8000")
        } finally {
            file.delete()
        }
    }

    @Test
    fun reviewImportsOnlySelectedReadyRowsAndKeepsOriginalRecordPositions() = runBlocking {
        val account = insertAccount("Review target")
        val file = File.createTempFile("statement-review-", ".csv", application.cacheDir)
        try {
            val source = listOf(
                "0\t8000\t0\t \tقبض\t0007\t2026-12-23\t$walletDeposit",
                "0\t50\t0\t \tقبض\t0008\t2026-12-23\tوصف بلا اسم أو رقم",
                "0\t300\t0\t \tقبض\t0009\t2026-12-23\tباسم أحمد سالم من علي رقم الحوالة 22"
            )
            file.writeText((listOf(header) + source).joinToString("\n"))
            val uri = Uri.fromFile(file)
            val model = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(model)
            assertThat(await(
                model.parseFile(uri, ';', "UTF-8", "النقل", "Review target", account, true)
            ).isSuccess).isTrue()
            val rows = model.dataFlow.value
            model.unselectRow(3)
            val review = CsvImportReview.build(rows, 0, true, model::isSelected)
            assertThat(review.selectedReady).containsExactly(1)
            assertThat(review.selectedIssues).containsExactly(2)
            assertThat(review.issues.getValue(2)).containsExactly(1, 2)
            val config = AccountConfiguration(account, currencyContext.homeCurrencyString, AccountType.BANK)
            assertThat(await(
                model.importData(review.selectedReady.map(rows::get), mapping, QifDateFormat.EU, false, config, uri)
            ).isSuccess).isTrue()
            val imported = repository.loadTransactions(account).single()
            assertThat(imported.comment).isEqualTo("0007")
            assertThat(imported.comment2).isEqualTo(walletDeposit)
        } finally {
            file.delete()
        }
    }

    @Test
    fun importsNamedStatementRowsWithAndWithoutRemittanceNumbers() = runBlocking {
        val account = insertAccount("Statement reference")
        val original = "باسم أحمد سالم من اصيل اكسبرس 111 /الرقم العام 00042"
        val transferNote = "عليكم الى حساب محمد صالح أحمد سالم/حسب الرساله"
        val branchDeposit = "عليكم الى حساب محفظة جيب مقابل ايداع نقدي(محفظة جيب ) " +
            "رقم السند 12345 باسم :محلمة رشيد قعيش - الروضة المبلغ: 6000 " +
            "رقم المرجع: 123456789 المودع: أحمد سالم ملاحظات:"
        val file = File.createTempFile("statement-reference-", ".csv", application.cacheDir)
        try {
            val row = listOf("100", "0", "0", "", "قبض", "0007", "2026-12-23", original)
            val transfer = listOf("0", "-200", "0", "", "قبض", "0008", "2026-12-23", transferNote)
            val deposit = listOf("0", "8000", "0", "", "قبض", "0009", "2026-12-23", walletDeposit)
            val branch = listOf("0", "6000", "0", "", "قبض", "0010", "2026-12-23", branchDeposit)
            val lines = listOf(row, transfer, deposit, branch).joinToString("\n") {
                it.joinToString("\t")
            }
            file.writeText("$header\n$lines")
            val uri = Uri.fromFile(file)
            val model = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(model)
            assertThat(
                await(
                    model.parseFile(
                        uri,
                        ';',
                        "UTF-8",
                        "النقل",
                        "Statement reference",
                        account,
                        true
                    )
                )
                    .isSuccess
            ).isTrue()
            val config =
                AccountConfiguration(account, currencyContext.homeCurrencyString, AccountType.BANK)
            val imported = model.importData(
                model.dataFlow.value.drop(1),
                mapping,
                QifDateFormat.EU,
                false,
                config,
                uri
            )
            assertThat(await(imported).isSuccess).isTrue()
            val transactions = repository.loadTransactions(account)
            val transaction = transactions.single { it.comment == "0007" }
            assertThat(transaction.payeeName).isEqualTo("أحمد سالم")
            assertThat(transaction.referenceNumber).isEqualTo("00042")
            assertThat(transaction.comment2).isEqualTo(original)
            val savedTransfer = transactions.single { it.comment == "0008" }
            assertImportedAmount(savedTransfer.amount, "200")
            assertThat(savedTransfer.payeeName).isEqualTo("محمد صالح أحمد سالم")
            assertThat(savedTransfer.referenceNumber.orEmpty()).isEmpty()
            assertThat(savedTransfer.comment2).isEqualTo(transferNote)
            val savedDeposit = transactions.single { it.comment == "0009" }
            assertImportedAmount(savedDeposit.amount, "8000")
            assertThat(savedDeposit.payeeName).isEqualTo("عبدالله أحمد محمد سالم")
            assertThat(savedDeposit.referenceNumber.orEmpty()).isEmpty()
            assertThat(savedDeposit.comment2).isEqualTo(walletDeposit)
            val savedBranch = transactions.single { it.comment == "0010" }
            assertImportedAmount(savedBranch.amount, "6000")
            assertThat(savedBranch.payeeName).isEqualTo("محلمة رشيد قعيش - الروضة")
            assertThat(savedBranch.referenceNumber.orEmpty()).isEmpty()
            assertThat(savedBranch.comment2).isEqualTo(branchDeposit)
        } finally {
            file.delete()
        }
    }

    @Test
    fun importsAccountNameWithNumericSuffixWithoutRemittanceNumber() = runBlocking {
        val account = insertAccount("Numbered recipient")
        val name = "محمد صالح علي صالح العرشي 2"
        val note = "عليكم الى حساب $name/حسب الرسالة"
        val file = File.createTempFile("statement-numbered-", ".csv", application.cacheDir)
        try {
            file.writeText("$header\n50\t0\t0\t \tقبض\t0010\t2026-12-23\t$note")
            val uri = Uri.fromFile(file)
            val model = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(model)
            val parsed = model.parseFile(
                uri,
                ';',
                "UTF-8",
                "النقل",
                "Numbered recipient",
                account,
                true
            )
            assertThat(await(parsed).isSuccess).isTrue()
            val preview = model.dataFlow.value[1]
            assertThat(preview[1]).isEqualTo(name)
            assertThat(preview[2]).isEmpty()
            assertThat(BankStatementCsv.invalidColumns(preview)).isEmpty()
            val config = AccountConfiguration(
                account,
                currencyContext.homeCurrencyString,
                AccountType.BANK
            )
            val imported = model.importData(
                model.dataFlow.value.drop(1),
                mapping,
                QifDateFormat.EU,
                false,
                config,
                uri
            )
            assertThat(await(imported).isSuccess).isTrue()
            val saved = repository.loadTransactions(account).single()
            assertThat(saved.payeeName).isEqualTo(name)
            assertThat(saved.referenceNumber.orEmpty()).isEmpty()
            assertThat(saved.comment2).isEqualTo(note)
        } finally {
            file.delete()
        }
    }

    @Test
    fun importsMessageBasedRecipientAndTelecomServiceWithTheirExpectedNames() = runBlocking {
        val account = insertAccount("Statement target")
        val recipient = "محمد صالح علي صالح العرشي"
        val transfer = "عليكم الى حساب $recipient 2/بحسب الرساله"
        val payment = "تسديد خدمة : 13- يمن فورجي باقات للرقم: 101069123"
        val telecom = "عليكم الى حساب فورتك موبايل لخدمات الاتصالات مقابل $payment"
        val file = File.createTempFile("statement-service-", ".csv", application.cacheDir)
        try {
            file.writeText(
                "$header\n50\t0\t0\t \tقبض\t0010\t2026-12-23\t$transfer\n" +
                    "100\t0\t0\t \tقبض\t0011\t2026-12-23\t$telecom"
            )
            val uri = Uri.fromFile(file)
            val model = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(model)
            assertThat(
                await(model.parseFile(uri, ';', "UTF-8", "النقل", "Statement target", account, true))
                    .isSuccess
            ).isTrue()
            val rows = model.dataFlow.value.drop(1)
            assertThat(rows.map { it[1] }).containsExactly(recipient, payment).inOrder()
            assertThat(rows.map { it[2] }).containsExactly("", "101069123").inOrder()
            assertThat(rows.flatMap(BankStatementCsv::invalidColumns)).isEmpty()

            val config = AccountConfiguration(account, currencyContext.homeCurrencyString, AccountType.BANK)
            assertThat(await(model.importData(rows, mapping, QifDateFormat.EU, false, config, uri)).isSuccess)
                .isTrue()
            val saved = repository.loadTransactions(account).associateBy { it.comment }
            assertThat(saved.keys).containsExactly("0010", "0011")
            with(saved.getValue("0010")) {
                assertThat(payeeName).isEqualTo(recipient)
                assertThat(referenceNumber.orEmpty()).isEmpty()
                assertThat(comment2).isEqualTo(transfer)
            }
            with(saved.getValue("0011")) {
                assertThat(payeeName).isEqualTo(payment)
                assertThat(referenceNumber).isEqualTo("101069123")
                assertThat(comment2).isEqualTo(telecom)
            }
        } finally {
            file.delete()
        }
    }

    private fun assertImportedAmount(minorAmount: Long, expected: String) {
        val fractionDigits = currencyContext[currencyContext.homeCurrencyString].fractionDigits
        val amount = BigDecimal.valueOf(minorAmount).movePointLeft(fractionDigits)
        assertThat(amount.compareTo(BigDecimal(expected))).isEqualTo(0)
    }

    @Test
    fun changedSourceClearsSelectionsAndEditsAfterRecreation() {
        val account = insertAccount("Changed statement")
        val file = File.createTempFile("statement-changed-", ".csv", application.cacheDir)
        file.writeText(
            "$header\n1\t0\t0\t \tقبض\t1\t2026-12-23\tباسم سارة حوالة من شخص /الاكسبرس 123"
        )
        try {
            val handle = SavedStateHandle()
            val viewModel = CsvImportViewModel(application, handle)
            application.appComponent.inject(viewModel)
            assertThat(
                await(
                    viewModel.parseFile(
                        Uri.fromFile(file),
                        ';',
                        "UTF-8",
                        "النقل",
                        "Changed statement",
                        account
                    )
                ).isSuccess
            ).isTrue()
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
        file.writeText(
            "$header\n1\t0\t0\t \tقبض\t1\t2026-12-23\tباسم سارة حوالة من شخص /الاكسبرس 123"
        )
        try {
            val handle = SavedStateHandle()
            val viewModel = CsvImportViewModel(application, handle)
            application.appComponent.inject(viewModel)
            val uri = Uri.fromFile(file)
            assertThat(
                await(
                    viewModel.parseFile(uri, ';', "UTF-8", "النقل", "Parse retry", account)
                ).isSuccess
            ).isTrue()
            assertThat(viewModel.dataFlow.value).hasSize(2)
            file.writeText("$header\nmalformed")
            assertThat(
                await(
                    viewModel.parseFile(uri, ';', "UTF-8", "النقل", "Parse retry", account)
                ).isFailure
            ).isTrue()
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
        file.writeText(
            "$header\n1\t0\t0\t \tقبض\t1\t2026-12-23\tباسم سارة حوالة من شخص /الاكسبرس 123"
        )
        try {
            prefHandler.putString(PrefKey.CSV_EXPORT_CATEGORY_SEPARATOR, ":")
            val category = statementCategoryPath(repository, child, ":")
            assertThat(category).isEqualTo("النقل:فرعي")
            assertThat(statementCategoryPath(repository, unsafe, ":")).isNull()
            val viewModel = CsvImportViewModel(application, SavedStateHandle())
            application.appComponent.inject(viewModel)
            val uri = Uri.fromFile(file)
            assertThat(
                await(
                    viewModel.parseFile(
                        uri,
                        ';',
                        "UTF-8",
                        category!!,
                        "Category statement",
                        account
                    )
                ).isSuccess
            ).isTrue()
            val config =
                AccountConfiguration(account, currencyContext.homeCurrencyString, AccountType.BANK)
            assertThat(
                await(
                    viewModel.importData(
                        viewModel.dataFlow.value.drop(1),
                        mapping,
                        QifDateFormat.EU,
                        false,
                        config,
                        uri,
                        ignoreExistingTransactions = true
                    )
                ).isSuccess
            ).isTrue()
            assertThat(
                repository.loadTransactions(account).single().categoryPath
            ).isEqualTo("النقل > فرعي")
        } finally {
            prefHandler.putString(PrefKey.CSV_EXPORT_CATEGORY_SEPARATOR, oldSeparator)
            file.delete()
        }
    }
}
