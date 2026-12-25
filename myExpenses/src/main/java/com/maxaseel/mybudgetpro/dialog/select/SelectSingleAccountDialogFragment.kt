package com.maxaseel.mybudgetpro.dialog.select

import android.net.Uri
import com.maxaseel.mybudgetpro.activity.RemapHandler.Companion.MAP_ACCOUNT_REQUEST
import com.maxaseel.mybudgetpro.provider.KEY_IS_PORTFOLIO
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_NONE
import com.maxaseel.mybudgetpro.provider.TABLE_ACCOUNTS
import com.maxaseel.mybudgetpro.provider.TransactionProvider

open class SelectSingleAccountDialogFragment : SelectSingleDialogFragment() {
    open val withPortfolio = false
    override val uri: Uri = TransactionProvider.ACCOUNTS_URI
    override val column: String = KEY_LABEL
    override val selection: String
        get() = listOfNotNull(
            "$KEY_SEALED = 0",
            "$KEY_PARENTID IS NULL",
            if (withPortfolio) null else "$KEY_IS_PORTFOLIO = $PORTFOLIO_NONE",
            arguments?.getLongArray(KEY_EXCLUDED_IDS)?.let {
                "$TABLE_ACCOUNTS.$KEY_ROWID NOT IN (${it.joinToString()})"
            }
        ).joinToString(" AND ")

    companion object {
        const val KEY_EXCLUDED_IDS = "excludedIds"
        fun newInstance(dialogTitle: Int, emptyMessage: Int, excludedIds: List<Long>) =
            SelectSingleAccountDialogFragment().apply {
                arguments =
                    buildArguments(dialogTitle, emptyMessage, MAP_ACCOUNT_REQUEST, excludedIds)
            }

        internal fun buildArguments(
            dialogTitle: Int,
            emptyMessage: Int? = null,
            requestKey: String,
            excludedIds: List<Long>
        ) = buildArguments(dialogTitle, emptyMessage, requestKey).apply {
            putLongArray(KEY_EXCLUDED_IDS, excludedIds.toLongArray())
        }
    }
}
