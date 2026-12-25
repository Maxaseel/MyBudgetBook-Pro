/*   This file is part of My Expenses.
 *   My Expenses is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU General Public License as published by
 *   the Free Software Foundation, either version 3 of the License, or
 *   (at your option) any later version.
 *
 *   My Expenses is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU General Public License for more details.
 *
 *   You should have received a copy of the GNU General Public License
 *   along with My Expenses.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.maxaseel.mybudgetpro.activity

import android.content.Intent
import android.view.ViewGroup
import android.widget.TextView
import com.maxaseel.mybudgetpro.databinding.TagRowBinding
import com.maxaseel.mybudgetpro.fragment.TagList.Companion.KEY_TAG_LIST
import com.maxaseel.mybudgetpro.provider.KEY_COLOR
import com.maxaseel.mybudgetpro.provider.filter.KEY_SELECTION
import com.maxaseel.mybudgetpro.ui.AmountInput
import com.maxaseel.mybudgetpro.ui.ExchangeRateEdit
import com.maxaseel.mybudgetpro.viewmodel.TagBaseViewModel
import com.maxaseel.mybudgetpro.viewmodel.TagHandlingViewModel
import com.maxaseel.mybudgetpro.viewmodel.data.Tag

abstract class AmountActivity<T : TagHandlingViewModel> : EditActivity() {
    abstract val amountLabel: TextView
    abstract val amountRow: ViewGroup
    abstract val exchangeRateRow: ViewGroup
    abstract val amountInput: AmountInput
    abstract val exchangeRateEdit: ExchangeRateEdit
    lateinit var viewModel: T

    /**
     * @return true for income, false for expense
     */
    protected val isIncome: Boolean
        get() = amountInput.type

    protected open fun onTypeChanged(isChecked: Boolean) {
        setDirty()
        configureType()
    }

    protected open fun configureType() {}

    protected fun validateAmountInput(showToUser: Boolean) = amountInput.getAmount(showToUser)

    open fun setupListeners() {
        amountInput.addTextChangedListener(this)
        amountInput.setTypeChangedListener { isChecked: Boolean -> onTypeChanged(isChecked) }
    }

    fun TagRowBinding.bindListener() {
        TagSelection.setOnClickListener {
            val i = Intent(this@AmountActivity, ManageTags::class.java).apply {
                forwardDataEntryFromWidget(this)
                viewModel.tagsLiveData.value?.let { tagList ->
                    putExtra(KEY_SELECTION, tagList.map { it.id }.toLongArray())
                }
                putExtra(KEY_COLOR, color)
            }
            startActivityForResult(i, SELECT_TAGS_REQUEST)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        data?.getLongArrayExtra(TagBaseViewModel.KEY_DELETED_IDS)?.let {
            handleDeletedTagIds(it)
        }
        when (requestCode) {
            SELECT_TAGS_REQUEST -> data?.also {
                if (resultCode == RESULT_OK) {
                    (data.getParcelableArrayListExtra<Tag>(KEY_TAG_LIST))?.let {
                        viewModel.updateTags(it, true)
                        setDirty()
                    }
                }
            }
        }
    }

    open fun handleDeletedTagIds(ids: LongArray) {
        viewModel.removeTags(*ids)
    }
}
