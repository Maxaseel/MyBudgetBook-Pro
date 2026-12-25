package com.maxaseel.mybudgetpro.export

import com.maxaseel.mybudgetpro.db2.FLAG_NEUTRAL
import com.maxaseel.mybudgetpro.db2.asCategoryType

data class CategoryInfo(val name: String, val type: Byte = FLAG_NEUTRAL) {
    constructor(name: String, income: Boolean) : this(name, income.asCategoryType)
}
