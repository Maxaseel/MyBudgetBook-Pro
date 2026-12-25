package com.maxaseel.mybudgetpro.dialog.select

import android.content.DialogInterface
import android.os.Bundle
import android.text.TextUtils
import androidx.appcompat.app.AlertDialog
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.addToSelection
import com.maxaseel.mybudgetpro.dialog.confirmFilter
import com.maxaseel.mybudgetpro.provider.filter.IdCriterion
import com.maxaseel.mybudgetpro.provider.filter.NULL_ITEM_ID
import com.maxaseel.mybudgetpro.provider.filter.criterion

abstract class SelectFilterDialog<T : IdCriterion>(
    withNullItem: Boolean,
    private val typeParameterClass: Class<T>
) :
    SelectMultipleDialogFragment(withNullItem) {
    protected abstract fun makeCriteria(label: String, vararg ids: Long): T

    override fun onCreateDialog(savedInstanceState: Bundle?): AlertDialog {
        arguments?.criterion(typeParameterClass)?.let { criterion ->
            if (criterion.values.isEmpty()) {
                dataViewModel.selectionState.addToSelection(NULL_ITEM_ID)
            } else {
                criterion.values.forEach {
                    dataViewModel.selectionState.addToSelection(it)
                }
            }
        }
        return super.onCreateDialog(savedInstanceState)
    }

    override fun onResult(labelList: List<String>, itemIds: LongArray, which: Int) =
        if (itemIds.size == 1 || itemIds.indexOf(NULL_ITEM_ID) == -1) {
            parentFragmentManager.confirmFilter(
                requestKey,
                makeCriteria(TextUtils.join(",", labelList), *itemIds)
            )
            true
        } else {
            showSnackBar(R.string.unmapped_filter_only_single)
            false
        }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        parentFragmentManager.confirmFilter(requestKey, null)
    }
}
