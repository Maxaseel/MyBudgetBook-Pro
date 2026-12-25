package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.liveData
import java.io.BufferedReader
import java.io.InputStreamReader
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.export.qif.QifBufferedReader
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.export.qif.QifParser
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.provider.TransactionProvider

class QifImportViewModel(application: Application) : ImportDataViewModel(application) {

    override val format = "QIF"

    fun importData(
        uri: Uri,
        qifDateFormat: QifDateFormat,
        accountId: Long,
        currencyUnit: CurrencyUnit,
        withTransactions: Boolean,
        withCategories: Boolean,
        withParties: Boolean,
        encoding: String?,
        autoFillCategories: Boolean
    ): LiveData<Result<Unit>> = liveData(context = coroutineContext()) {
        emit(
            runCatching {
                QifBufferedReader(
                    BufferedReader(
                        InputStreamReader(
                            contentResolver.openInputStream(uri),
                            encoding
                        )
                    )
                ).use {
                    val parser = QifParser(it, qifDateFormat, currencyUnit)
                    parser.parse()
                    publishProgress(
                        getString(
                            R.string.qif_parse_result,
                            parser.accounts.size.toString(),
                            parser.categories.size.toString(),
                            parser.payees.size.toString()
                        )
                    )
                    contentResolver.call(
                        TransactionProvider.DUAL_URI,
                        TransactionProvider.METHOD_BULK_START,
                        null,
                        null
                    )
                    try {
                        doImport(
                            parser,
                            withParties,
                            withCategories,
                            withTransactions,
                            accountId,
                            currencyUnit,
                            uri,
                            autoFillCategories
                        )
                    } finally {
                        contentResolver.call(
                            TransactionProvider.DUAL_URI,
                            TransactionProvider.METHOD_BULK_END,
                            null,
                            null
                        )
                    }
                }
            }
        )
    }

    private suspend fun doImport(
        parser: QifParser,
        withParties: Boolean,
        withCategories: Boolean,
        withTransactions: Boolean,
        accountId: Long,
        currencyUnit: CurrencyUnit,
        uri: Uri,
        autoFillCategories: Boolean
    ) {
        if (withParties) {
            val totalParties = insertPayees(parser.payees)
            publishProgress(
                getQuantityString(
                    R.plurals.import_parties_result,
                    totalParties,
                    totalParties
                )
            )
        }
        if (withCategories) {
            val totalCategories = insertCategories(parser.categories, true)
            publishProgress(
                getQuantityString(
                    R.plurals.import_categories_result,
                    totalCategories,
                    totalCategories
                )
            )
        }
        if (withTransactions) {
            if (accountId == 0L) {
                val importedAccounts = insertAccounts(parser.accounts, currencyUnit, uri)
                publishProgress(
                    getQuantityString(
                        R.plurals.import_accounts_result,
                        importedAccounts,
                        importedAccounts
                    )
                )
            } else {
                if (parser.accounts.size > 1) {
                    publishProgress(
                        getString(R.string.qif_parse_failure_found_multiple_accounts, format) +
                            " " +
                            getString(
                                R.string.qif_parse_failure_found_multiple_accounts_cannot_merge
                            )
                    )
                    return
                }
                if (parser.accounts.isEmpty()) {
                    return
                }
                accountTitleToAccount[parser.accounts[0].memo] = repository.loadAccount(accountId)
                    ?: throw Exception(
                        "Exception during QIF import. Did not get instance from DB for id $accountId"
                    )
            }
            insertTransactions(parser.accounts, currencyUnit, autoFillCategories)
        }
    }
}
