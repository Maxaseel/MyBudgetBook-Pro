package com.maxaseel.mybudgetpro.viewmodel.data

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import com.maxaseel.mybudgetpro.model.Money

@Parcelize
data class CategoryRef(
    val id: Long,
    val path: String
) : Parcelable

@Parcelize
data class CostLeg(
    val amount: Money,
    val category: CategoryRef? = null
) : Parcelable
