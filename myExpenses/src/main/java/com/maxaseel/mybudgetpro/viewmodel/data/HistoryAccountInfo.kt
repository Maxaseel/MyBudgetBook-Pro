package com.maxaseel.mybudgetpro.viewmodel.data

import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.model2.AccountInfoWithGrouping

data class HistoryAccountInfo(
    override val accountId: Long,
    val label: String,
    val currencyUnit: CurrencyUnit,
    val color: Int,
    val openingBalance: Money,
    override val grouping: Grouping,
    override val typeId: Long?,
    override val flagId: Long?,
    override val accountGrouping: AccountGrouping<*>?
) : AccountInfoWithGrouping {
    override val currency: String = currencyUnit.code
}
