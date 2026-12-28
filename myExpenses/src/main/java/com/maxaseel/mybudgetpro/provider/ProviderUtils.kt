package com.maxaseel.mybudgetpro.provider

import android.os.Bundle
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions.TYPE_SPLIT
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions.TYPE_TRANSFER
import com.maxaseel.mybudgetpro.db2.CategoryHelper
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.db2.findAnyOpen
import com.maxaseel.mybudgetpro.db2.findAnyOpenByCurrency
import com.maxaseel.mybudgetpro.db2.findAnyOpenByLabel
import com.maxaseel.mybudgetpro.db2.findPaymentMethod
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.model.Money.Companion.buildWithMicros
import com.maxaseel.mybudgetpro.model.generateUuid
import com.maxaseel.mybudgetpro.ui.DisplayParty
import com.maxaseel.mybudgetpro.util.epoch2LocalDateTime
import com.maxaseel.mybudgetpro.viewmodel.data.TransactionEditData
import com.maxaseel.mybudgetpro.viewmodel.data.TransferEditData

object ProviderUtils {
    // TODO add tags to contract
    fun buildFromExtras(
        repository: Repository,
        extras: Bundle
    ): TransactionEditData? = (
        extras.getString(Transactions.ACCOUNT_LABEL)
            ?.takeIf { it.isNotEmpty() }
            ?.let { repository.findAnyOpenByLabel(it) }
            ?: extras.getString(Transactions.CURRENCY)
                ?.let { repository.findAnyOpenByCurrency(it) }
            ?: repository.findAnyOpen()
        )
        ?.let { repository.loadAccount(it) }
        ?.let { account ->
            val currencyUnit = repository.currencyContext[account.currency]
            val operationType = extras.getInt(Transactions.OPERATION_TYPE)
            if (operationType ==
                TYPE_SPLIT
            ) {
                throw NotImplementedError("Split transactions not yet implemented")
            }
            val categoryLabel = extras.getString(Transactions.CATEGORY_LABEL)
            val catId = categoryLabel?.let {
                val categoryToId: MutableMap<String, Long> = mutableMapOf()
                CategoryHelper.insert(repository, categoryLabel, categoryToId, false)
                categoryToId[categoryLabel]
            }
            TransactionEditData(
                accountId = account.id,
                transferEditData = if (operationType == TYPE_TRANSFER) {
                    TransferEditData(
                        transferAccountId =
                            extras.getString(Transactions.TRANSFER_ACCOUNT_LABEL)
                                ?.takeIf { it.isNotEmpty() }
                                ?.let { repository.findAnyOpenByLabel(it) }
                                ?.takeIf { it != -1L }
                                ?: 0L
                    )
                } else {
                    null
                },
                amount = buildWithMicros(
                    currencyUnit,
                    extras.getLong(Transactions.AMOUNT_MICROS)
                ),
                date = epoch2LocalDateTime(extras.getLong(Transactions.DATE)),
                party = extras.getString(Transactions.PAYEE_NAME)
                    ?.takeIf { it.isNotEmpty() }
                    ?.let {
                        DisplayParty(null, it)
                    },
                categoryId = catId,
                categoryPath = if (catId != null) categoryLabel else null,
                comment = extras.getString(Transactions.COMMENT)
                    ?.takeIf { it.isNotEmpty() },
                comment2 = extras.getString(Transactions.COMMENT_2)?.takeIf { it.isNotEmpty() },
                comment3 = extras.getString(Transactions.COMMENT_3)?.takeIf { it.isNotEmpty() },
                methodId = extras.getString(Transactions.METHOD_LABEL)
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { repository.findPaymentMethod(it) },
                referenceNumber = extras.getString(Transactions.REFERENCE_NUMBER)
                    ?.takeIf { it.isNotEmpty() },
                uuid = generateUuid()
            )
        }
}
