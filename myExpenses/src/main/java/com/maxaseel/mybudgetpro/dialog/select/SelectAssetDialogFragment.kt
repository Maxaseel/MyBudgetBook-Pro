package com.maxaseel.mybudgetpro.dialog.select

import android.net.Uri
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.provider.KEY_IS_PORTFOLIO
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_ASSET
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.AssetCriterion
import com.maxaseel.mybudgetpro.provider.filter.KEY_CRITERION

class SelectAssetDialogFragment :
    SelectFilterDialog<AssetCriterion>(false, AssetCriterion::class.java) {
    override fun makeCriteria(label: String, vararg ids: Long) = AssetCriterion(label, *ids)
    override val uri: Uri = TransactionProvider.ACCOUNTS_BASE_URI
    override val column: String = KEY_LABEL

    override val dialogTitle: Int
        get() = R.string.search_asset
    override val selection: String
        get() = "$KEY_PARENTID = ? AND $KEY_IS_PORTFOLIO = $PORTFOLIO_ASSET"
    override val selectionArgs: Array<String>
        get() = arrayOf(requireArguments().getLong(KEY_PARENTID).toString())

    companion object {
        fun newInstance(
            requestKey: String,
            portfolioId: Long,
            criterion: AssetCriterion?
        ) =
            SelectAssetDialogFragment().apply {
                arguments = configureArguments(requestKey).apply {
                    putLong(KEY_PARENTID, portfolioId)
                    putParcelable(KEY_CRITERION, criterion)
                }
            }
    }
}
