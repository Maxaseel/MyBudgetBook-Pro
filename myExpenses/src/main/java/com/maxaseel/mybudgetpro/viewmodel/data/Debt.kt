package com.maxaseel.mybudgetpro.viewmodel.data

import android.content.ContentValues
import java.time.LocalDate
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_DESCRIPTION
import com.maxaseel.mybudgetpro.provider.KEY_EQUIVALENT_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PAYEEID
import com.maxaseel.mybudgetpro.util.toEpoch

data class Debt(
    val id: Long,
    val label: String,
    val description: String,
    val payeeId: Long,
    val amount: Long,
    val currency: CurrencyUnit,
    val date: Long,
    val equivalentAmount: Long? = null
) {
    constructor(
        id: Long,
        label: String,
        description: String,
        payeeId: Long,
        amount: Long,
        currency: CurrencyUnit,
        date: LocalDate,
        equivalentAmount: Long?
    ) : this(
        id,
        label,
        description,
        payeeId,
        amount,
        currency,
        date.toEpoch(),
        equivalentAmount = equivalentAmount
    )

    fun toContentValues() = ContentValues().apply {
        put(KEY_LABEL, label)
        put(KEY_DESCRIPTION, description)
        put(KEY_AMOUNT, amount)
        put(KEY_CURRENCY, currency.code)
        put(KEY_DATE, date)
        if (id == 0L) {
            // the link between debt and payeeId should not be altered
            put(KEY_PAYEEID, payeeId)
        }
        equivalentAmount?.let {
            put(KEY_EQUIVALENT_AMOUNT, it)
        }
    }
}
