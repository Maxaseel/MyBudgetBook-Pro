package com.maxaseel.mybudgetpro.dialog.select

import android.net.Uri
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.localizedLabelForPaymentMethod
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.KEY_CRITERION
import com.maxaseel.mybudgetpro.provider.filter.MethodCriterion
import com.maxaseel.mybudgetpro.provider.filter.NULL_ITEM_ID

class SelectMethodsAllDialogFragment :
    SelectFilterDialog<MethodCriterion>(true, MethodCriterion::class.java) {
    override fun makeCriteria(label: String, vararg ids: Long) =
        if (ids.size == 1 && ids[0] == NULL_ITEM_ID) {
            MethodCriterion()
        } else {
            MethodCriterion(
                label,
                *ids
            )
        }

    override val uri: Uri = TransactionProvider.METHODS_URI

    override val column: String
        get() = localizedLabelForPaymentMethod(requireContext(), KEY_LABEL)

    override val dialogTitle: Int = R.string.search_method

    companion object {
        fun newInstance(requestKey: String, methodCriterion: MethodCriterion?) =
            SelectMethodsAllDialogFragment().apply {
                arguments = configureArguments(requestKey).apply {
                    putParcelable(KEY_CRITERION, methodCriterion)
                }
            }
    }
}
