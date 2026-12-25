package com.maxaseel.mybudgetpro.model

import com.maxaseel.mybudgetpro.util.TextUtils.joinEnum

enum class BalanceType {
    CURRENT,
    TOTAL,
    CLEARED,
    RECONCILED,
    DELTA,
    VALUATION;

    companion object {
        val JOIN: String = joinEnum<BalanceType>()
    }
}
