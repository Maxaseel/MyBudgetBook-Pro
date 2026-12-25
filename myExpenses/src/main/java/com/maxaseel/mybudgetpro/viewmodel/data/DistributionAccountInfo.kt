package com.maxaseel.mybudgetpro.viewmodel.data

import android.content.Context
import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model2.AccountInfoWithGrouping

interface DistributionAccountInfo : AccountInfoWithGrouping {
    fun label(context: Context, currencyContext: CurrencyContext): String
    val color: Int
    override val grouping: Grouping
    override val typeId: Long?
    override val flagId: Long?
    override val accountGrouping: AccountGrouping<*>?
}
