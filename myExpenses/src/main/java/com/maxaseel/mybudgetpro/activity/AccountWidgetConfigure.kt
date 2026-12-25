package com.maxaseel.mybudgetpro.activity

import android.os.Bundle
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.databinding.AccountWidgetConfigureBinding
import com.maxaseel.mybudgetpro.dialog.SortUtilityDialogFragment
import com.maxaseel.mybudgetpro.fragment.AccountWidgetConfigurationFragment
import com.maxaseel.mybudgetpro.widget.AccountWidget

class AccountWidgetConfigure : BaseWidgetConfigure(), SortUtilityDialogFragment.OnConfirmListener {
    private lateinit var binding: AccountWidgetConfigureBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) return
        binding = AccountWidgetConfigureBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setResult(RESULT_CANCELED)
        binding.btnApply.setOnClickListener { apply(AccountWidget::class.java) }
    }

    override fun onSortOrderConfirmed(sortedIds: LongArray) {
        (
            supportFragmentManager.findFragmentById(
                R.id.widget_configuration
            ) as AccountWidgetConfigurationFragment
            )
            .onSortOrderConfirmed(sortedIds)
    }
}
