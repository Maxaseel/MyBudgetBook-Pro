package com.maxaseel.mybudgetpro.model2

import android.net.Uri
import com.maxaseel.mybudgetpro.model.AccountFlag
import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider
import com.maxaseel.mybudgetpro.provider.DataBaseAccount
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.appendQueryParameter
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.isAggregate
import com.maxaseel.mybudgetpro.provider.DataBaseAccount.Companion.isHomeAggregate
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.viewmodel.data.Transaction2

interface IAccount {
    val accountId: Long
    val currency: String

    val queryParameter: Pair<String, String>?
        get() = if (accountId != DataBaseAccount.HOME_AGGREGATE_ID) {
            if (accountId < 0) {
                KEY_CURRENCY to currency
            } else {
                KEY_ACCOUNTID to accountId.toString()
            }
        } else {
            null
        }
}

interface AccountInfoWithGrouping : IAccount {
    val grouping: Grouping
    val typeId: Long?
    val flagId: Long?
    val accountGrouping: AccountGrouping<*>?

    val isHomeAggregate get() = isAggregate &&
        (isHomeAggregate(accountId) || accountGrouping == AccountGrouping.NONE)

    val isAggregate get() = isAggregate(accountId)

    fun groupingQuery(filter: Criterion?): Triple<Uri.Builder, String?, Array<String>?> {
        if (accountId == 0L) return groupingQueryV2(filter)
        val selection = filter?.getSelectionForParts()
        val args = filter?.getSelectionArgs(true)
        return Triple(
            BaseTransactionProvider.groupingUriBuilder(grouping).apply {
                queryParameter?.let {
                    appendQueryParameter(it.first, it.second)
                }
            },
            selection,
            args
        )
    }

    override val queryParameter: Pair<String, String>?
        get() = if (accountId != 0L) {
            super.queryParameter
        } else {
            DataBaseAccount.queryParameter(accountId, currency, typeId, flagId, accountGrouping)
        }

    fun groupingQueryV2(filter: Criterion?): Triple<Uri.Builder, String?, Array<String>?> {
        val selection = filter?.getSelectionForParts()
        val args = filter?.getSelectionArgs(true)
        return Triple(
            BaseTransactionProvider.groupingUriBuilder(grouping).apply {
                appendQueryParameter(accountId, currency, typeId, flagId, accountGrouping)
            },
            selection,
            args
        )
    }

    // Pair of Uri / projection
    fun loadingInfo(prefHandler: PrefHandler): Pair<Uri, Array<String>> =
        uriBuilderForTransactionList(extended = true).build() to Transaction2.projection(
            isAggregate,
            grouping,
            prefHandler
        )

    fun uriBuilderForTransactionList(
        extended: Boolean
    ) = DataBaseAccount.uriBuilderForTransactionList(
        accountId = accountId,
        currency = currency,
        type = typeId,
        flag = flagId,
        accountGrouping = accountGrouping,
        shortenComment = true,
        extended = extended
    )
}

interface AccountWithGroupingKey {
    val currencyUnit: CurrencyUnit
    val flag: AccountFlag
    val type: AccountType
}
