package com.maxaseel.mybudgetpro.preference

import android.content.Context
import android.util.AttributeSet
import androidx.preference.Preference
import com.maxaseel.mybudgetpro.R

class HeaderPreference(
    context: Context,
    attrs: AttributeSet
) : Preference(context, attrs) {
    init {
        layoutResource = R.layout.preference_header
        isVisible = false
    }
}
