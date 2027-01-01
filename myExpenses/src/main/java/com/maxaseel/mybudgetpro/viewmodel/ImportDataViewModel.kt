package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import android.net.Uri
import android.text.TextUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.AutoFillInfo
import com.maxaseel.mybudgetpro.db2.CategoryHelper
import com.maxaseel.mybudgetpro.db2.RepositoryTransaction
import com.maxaseel.mybudgetpro.db2.countAccounts
import com.maxaseel.mybudgetpro.db2.createAccount
import com.maxaseel.mybudgetpro.db2.createParty
import com.maxaseel.mybudgetpro.db2.createTransaction
import com.maxaseel.mybudgetpro.db2.entities.Transaction
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.db2.findAnyOpenByLabel
import com.maxaseel.mybudgetpro.db2.findParty
import com.maxaseel.mybudgetpro.db2.findPaymentMethod
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.db2.saveTagsForTransaction
import com.maxaseel.mybudgetpro.dialog.getDisplayName
import com.maxaseel.mybudgetpro.export.CategoryInfo
import com.maxaseel.mybudgetpro.export.qif.QifUtils.reduceTransfers
import com.maxaseel.mybudgetpro.io.ImportAccount
import com.maxaseel.mybudgetpro.io.ImportTransaction
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.model.ContribFeatureNotAvailableException
import com.maxaseel.mybudgetpro.model.CrStatus.Companion.fromQifName
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.model.PreDefinedPaymentMethod
import com.maxaseel.mybudgetpro.model.generateUuid
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.util.io.FileUtils

data class ImportResult(val label: String, val successCount: Int, val skippedCount: Int = 0)

abstract class ImportDataViewModel(application: Application) :
    ContentResolvingAndroidViewModel(application) {
    val accountTitleToAccount: MutableMap<String, Account> = mutableMapOf()
    private val payeeToId: MutableMap<String, Long> = mutableMapOf()
    private val autoFillCache: MutableMap<Long, AutoFillInfo> = mutableMapOf()
    private val categoryToId: MutableMap<String, Long> = mutableMapOf()
    val tagToId: MutableMap<String, Long> = mutableMapOf()
    abstract val format: String
    private val publishProgressInternal: MutableSharedFlow<String?> = MutableSharedFlow()
    val publishProgress: SharedFlow<String?> = publishProgressInternal

    protected fun clearImportState() {
        accountTitleToAccount.clear()
        payeeToId.clear()
        autoFillCache.clear()
        categoryToId.clear()
        tagToId.clear()
    }

    suspend fun publishProgress(string: String) {
        publishProgressInternal.emit(string)
    }

    private fun getDefaultAccountName(uri: Uri): String {
        var displayName = contentResolver.getDisplayName(uri)
        if (FileUtils.getExtension(displayName).equals("qif", ignoreCase = true)) {
            displayName = displayName.take(displayName.lastIndexOf('.'))
        }
        return displayName.replace('-', ' ').replace('_', ' ')
    }

    fun insertAccounts(accounts: List<ImportAccount>, currencyUnit: CurrencyUnit, uri: Uri): Int {
        val nrOfAccounts = repository.countAccounts()
        val hasUnlimitedAccounts = getApplication<MyApplication>().appComponent.licenceHandler()
            .hasAccessTo(ContribFeature.ACCOUNTS_UNLIMITED)
        var importCount = 0
        for (account: ImportAccount in accounts) {
            val dbAccountId =
                if (TextUtils.isEmpty(
                        account.memo
                    )
                ) {
                    null
                } else {
                    repository.findAnyOpenByLabel(account.memo)
                }
            val dbAccount = if (dbAccountId != null) {
                repository.loadAccount(dbAccountId) ?: throw Exception(
                    "Exception during QIF import. Did not get instance from DB for id " +
                        dbAccountId
                )
            } else {
                val accountType = account.type?.let {
                    repository.findAccountType(it)
                } ?: throw IllegalArgumentException("Account type is null")
                account.toAccount(currencyUnit, accountType).let {
                    importCount++
                    if (!hasUnlimitedAccounts &&
                        nrOfAccounts + importCount > ContribFeature.FREE_ACCOUNTS
                    ) {
                        throw ContribFeatureNotAvailableException(
                            localizedContext.getString(
                                R.string.qif_parse_failure_found_multiple_accounts,
                                format
                            ) + " " +
                                ContribFeature.ACCOUNTS_UNLIMITED.trialInfo(
                                    localizedContext
                                ) +
                                ContribFeature.ACCOUNTS_UNLIMITED.upgradeInfo(
                                    localizedContext,
                                    false
                                )
                        )
                    }
                    repository.createAccount(
                        if (it.label.isEmpty()) it.copy(label = getDefaultAccountName(uri)) else it
                    )
                }
            }
            accountTitleToAccount[account.memo] = dbAccount
        }
        return importCount
    }

    suspend fun insertTransactions(
        accounts: List<ImportAccount>,
        currencyUnit: CurrencyUnit,
        autofill: Boolean,
        skipExisting: Boolean = false,
        mappedFields: Set<Int> = emptySet(),
        useAccountCurrency: Boolean = false,
        onInserted: (Long) -> Unit = {}
    ) = reduceTransfers(accounts).map { (_, memo, _, _, transactions) ->
        accountTitleToAccount[memo]?.let {
            val (successCount, skippedCount) = insertTransactions(
                it, if (useAccountCurrency) currencyContext[it.currency] else currencyUnit,
                transactions, autofill, skipExisting, mappedFields, onInserted
            )
            publishProgress(
                getQuantityString(
                    R.plurals.import_transactions_result,
                    successCount,
                    successCount,
                    it.label
                )
            )
            ImportResult(it.label, successCount, skippedCount)
        }
    }

    fun insertPayees(payees: Set<String>): Int {
        var count = 0
        for (payee in payees) {
            (
                repository.findParty(payee) ?: repository.createParty(payee)
                    ?.also { count++ }?.id
                )?.let {
                payeeToId[payee] = it
            }
        }
        return count
    }

    fun insertCategories(
        categories: Set<CategoryInfo>,
        stripQifCategoryClass: Boolean,
        categorySeparator: String = ":"
    ) =
        categories.sumOf {
            CategoryHelper.insert(
                repository,
                it.name,
                categoryToId,
                stripQifCategoryClass,
                it.type,
                categorySeparator
            )
        }

    fun ImportTransaction.toTransaction(
        a: Account,
        currencyUnit: CurrencyUnit,
        autofill: Boolean
    ): RepositoryTransaction {
        val transferAccount = if (isTransfer) findToAccount() else null
        val payeeId = payee?.let { payeeToId[it] }
        val date = date.time / 1000
        val uuid = generateUuid()
        return RepositoryTransaction(
            data = Transaction(
                date = date,
                comment = memo,
                comment2 = memo2,
                comment3 = memo3,
                crStatus = fromQifName(status),
                referenceNumber = number,
                amount = Money.buildWithMajor(currencyUnit, amount).getOrThrow().amountMinor,
                accountId = a.id,
                categoryId = if (isSplit) {
                    SPLIT_CATID
                } else {
                    findCategory(payeeId, autofill)
                },
                payeeId = payeeId,
                transferAccountId = transferAccount?.id,
                methodId = findMethod(),
                uuid = uuid

            ),
            transferPeer = if (transferAccount != null && toAmount != null) {
                Transaction(
                    date = date,
                    comment = memo,
                    comment2 = memo2,
                    comment3 = memo3,
                    amount = Money.buildWithMajor(
                        currencyContext[transferAccount.currency],
                        toAmount
                    ).getOrThrow().amountMinor,
                    accountId = transferAccount.id,
                    transferAccountId = a.id,
                    uuid = uuid
                )
            } else {
                null
            },
            splitParts = splits?.map {
                it.toTransaction(a, currencyUnit, autofill)
            }
        )
    }

    private fun insertTransactions(
        account: Account,
        currencyUnit: CurrencyUnit,
        transactions: List<ImportTransaction>,
        autofill: Boolean,
        skipExisting: Boolean,
        mappedFields: Set<Int>,
        onInserted: (Long) -> Unit
    ): Pair<Int, Int> {
        val existing = if (skipExisting) CsvDuplicateIndex(contentResolver, repository, account.id, mappedFields) else null
        var inserted = 0
        var skipped = 0
        for (transaction in transactions) {
            if (transaction.splits != null && transaction.splits.sumOf { it.amount }
                    .compareTo(transaction.amount) != 0
            ) {
                throw InvalidDataException("Sum of splits must equal parent amount.")
            }
            val toInsert = transaction.toTransaction(account, currencyUnit, autofill)
            val tagIds = transaction.tags.orEmpty().mapNotNull { tag -> tagToId[tag] }
            if (existing?.contains(toInsert, tagIds, transaction) == true) {
                skipped++
                continue
            }
            val t = repository.createTransaction(toInsert)
            inserted++

            if (transaction.tags != null) {
                repository.saveTagsForTransaction(
                    tagIds.toLongArray(),
                    t.id
                )
            }
            existing?.add(t.data.copy(tagList = tagIds))
            onInserted(t.id)
        }
        return inserted to skipped
    }

    private fun ImportTransaction.findToAccount() = accountTitleToAccount[toAccount]

    private fun ImportTransaction.findCategory(payeeId: Long?, autofill: Boolean) =
        categoryToId[category] ?: when {
            autofill -> payeeId?.let {
                (
                    autoFillCache[it] ?: repository.autoFill(it)
                        ?.apply { autoFillCache[it] = this }
                    )?.categoryId
            }

            isTransfer -> prefHandler.defaultTransferCategory

            else -> null
        }

    private fun ImportTransaction.findMethod() = method?.let { label ->
        PreDefinedPaymentMethod.entries.find { localizedContext.getString(it.resId) == label }?.name
            ?: label
    }?.let {
        repository.findPaymentMethod(it)
    }
}

class InvalidDataException(message: String) : Exception(message)
