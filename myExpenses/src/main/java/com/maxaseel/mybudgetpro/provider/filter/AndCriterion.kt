package com.maxaseel.mybudgetpro.provider.filter

import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import com.maxaseel.mybudgetpro.R

@Parcelize
@Serializable
@SerialName("and")
data class AndCriterion(override val criteria: Set<Criterion>) : ComplexCriterion() {
    @IgnoredOnParcel
    override val operator = "AND"

    @IgnoredOnParcel
    override val symbol = '∧'

    @IgnoredOnParcel
    override val description = R.string.and
}
