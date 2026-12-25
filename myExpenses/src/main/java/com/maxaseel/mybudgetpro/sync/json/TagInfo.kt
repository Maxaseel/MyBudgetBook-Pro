package com.maxaseel.mybudgetpro.sync.json

import kotlinx.serialization.Serializable

@Serializable
data class TagInfo(val label: String, val color: Int? = null)
