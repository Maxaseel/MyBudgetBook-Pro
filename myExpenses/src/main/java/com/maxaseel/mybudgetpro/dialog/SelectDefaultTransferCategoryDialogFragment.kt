package com.maxaseel.mybudgetpro.dialog

import androidx.core.os.bundleOf
import androidx.fragment.app.setFragmentResult
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.provider.KEY_PATH
import com.maxaseel.mybudgetpro.viewmodel.data.Category

class SelectDefaultTransferCategoryDialogFragment : SelectCategoryBaseDialogFragment() {
    override val titleResId: Int
        get() = R.string.default_transfer_category

    override val withRoot: Int
        get() = R.string.unmapped

    override fun actionButtonLabel(selection: Category?) = getString(R.string.select)

    override fun onActionButtonClick(value: Category) {
        prefHandler.defaultTransferCategory = value.id
        setFragmentResult(
            SELECT_CATEGORY_REQUEST,
            bundleOf(
                KEY_PATH to if (value.id > 0) value.path else getString(withRoot)
            )
        )
    }

    companion object {
        const val SELECT_CATEGORY_REQUEST = "selectCategory"
    }
}
