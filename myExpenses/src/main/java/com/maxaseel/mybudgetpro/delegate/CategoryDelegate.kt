package com.maxaseel.mybudgetpro.delegate

import android.os.Bundle
import android.text.TextUtils
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions.TYPE_TRANSACTION
import com.maxaseel.mybudgetpro.databinding.DateEditBinding
import com.maxaseel.mybudgetpro.databinding.MethodRowBinding
import com.maxaseel.mybudgetpro.databinding.OneExpenseBinding
import com.maxaseel.mybudgetpro.db2.entities.Recurrence
import com.maxaseel.mybudgetpro.preference.shouldStartAutoFillWithFocus
import com.maxaseel.mybudgetpro.viewmodel.TransactionEditViewModel
import com.maxaseel.mybudgetpro.viewmodel.data.TransactionEditData

class CategoryDelegate(
    viewBinding: OneExpenseBinding,
    dateEditBinding: DateEditBinding,
    methodRowBinding: MethodRowBinding,
    isTemplate: Boolean
) : MainDelegate(
    viewBinding,
    dateEditBinding,
    methodRowBinding,
    isTemplate
) {

    override val operationType = TYPE_TRANSACTION

    override fun bind(
        transaction: TransactionEditData?,
        withTypeSpinner: Boolean,
        savedInstanceState: Bundle?,
        recurrence: Recurrence?,
        withAutoFill: Boolean
    ) {
        super.bind(
            transaction,
            withTypeSpinner,
            savedInstanceState,
            recurrence,
            withAutoFill
        )
        if (isSplitPart) {
            hideRowsSpecificToMain()
        }

        addCurrencyToInput(
            viewBinding.EquivalentAmountLabel,
            viewBinding.EquivalentAmount,
            homeCurrency,
            R.string.menu_equivalent_amount
        )

        viewBinding.EquivalentAmount.setFractionDigits(homeCurrency.fractionDigits)
    }

    override fun configureType() {
        super.configureType()
        setCategoryButton()
    }

    override fun populateFields(transaction: TransactionEditData, withAutoFill: Boolean) {
        super.populateFields(transaction, withAutoFill)
        if (withAutoFill && !isTemplate && !isSplitPart &&
            shouldStartAutoFillWithFocus(prefHandler)
        ) {
            viewBinding.Payee.requestFocus()
        }
    }

    fun autoFill(data: TransactionEditViewModel.AutoFillData) {
        var typeHasChanged = false
        if (catId == null && data.catId != null && data.label != null) {
            catId = data.catId
            label = data.label
            categoryIcon = data.icon
            setCategoryButton()
        }
        if (TextUtils.isEmpty(viewBinding.Comment.text.toString()) && data.comment != null) {
            viewBinding.Comment.setText(data.comment)
        }
        if (TextUtils.isEmpty(viewBinding.Comment2.text.toString()) && data.comment2 != null) {
            viewBinding.Comment2.setText(data.comment2)
        }
        if (TextUtils.isEmpty(viewBinding.Comment3.text.toString()) && data.comment3 != null) {
            viewBinding.Comment3.setText(data.comment3)
        }

        if (viewBinding.Amount.getAmount(
                showToUser = false
            ) == null && data.amount != null
        ) {
            val beforeType = isIncome
            fillAmount(data.amount.amountMajor)
            configureType()
            typeHasChanged = beforeType != isIncome
        }
        if (methodId == null && data.methodId != null) {
            methodId = data.methodId
            // if type has changed, we need to wait for methods to be reloaded,
            // method is then selected in onLoadFinished
            if (!typeHasChanged) {
                setMethodSelection()
            }
        }
        if (data.accountId != null && data.accountId != accountId) {
            val oldAccount = mAccounts.firstOrNull { it.id == accountId }
            val newAccount = mAccounts.firstOrNull { it.id == data.accountId }
            if (oldAccount != null && newAccount != null) {
                accountSpinner.setSelection(accountAdapter.getPosition(newAccount.id))
                updateAccount(newAccount, newAccount.currency.code != oldAccount.currency.code)
                host.color = newAccount.color
                host.maybeApplyContentColor()
            }
        }
        if (data.debtId != null) {
            debtId = data.debtId
            updateUiWithDebt()
        }
    }
}
