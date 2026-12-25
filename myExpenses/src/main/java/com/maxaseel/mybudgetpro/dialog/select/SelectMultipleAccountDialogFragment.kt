package com.maxaseel.mybudgetpro.dialog.select

import android.net.Uri
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.AccountCriterion
import com.maxaseel.mybudgetpro.provider.filter.KEY_CRITERION

class SelectMultipleAccountDialogFragment :
    SelectFilterDialog<AccountCriterion>(false, AccountCriterion::class.java) {
    override fun makeCriteria(label: String, vararg ids: Long) = AccountCriterion(label, *ids)
    override val uri: Uri = TransactionProvider.ACCOUNTS_BASE_URI
    override val column: String = KEY_LABEL

    override val dialogTitle: Int
        get() = R.string.search_account
    override val selection: String
        get() = "$KEY_PARENTID IS NULL" +
            if (currencyFromArguments == null) "" else " AND $KEY_CURRENCY = ?"
    override val selectionArgs: Array<String>?
        get() = currencyFromArguments?.let { arrayOf(it) }
    private val currencyFromArguments: String?
        get() = requireArguments().getString(KEY_CURRENCY)

    companion object {
        fun newInstance(
            requestKey: String,
            currencyCode: String?,
            criterion: AccountCriterion?
        ) =
            SelectMultipleAccountDialogFragment().apply {
                arguments = configureArguments(requestKey).apply {
                    currencyCode?.let {
                        putString(KEY_CURRENCY, it)
                    }
                    putParcelable(KEY_CRITERION, criterion)
                }
            }
    }
}
