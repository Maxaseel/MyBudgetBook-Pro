package com.maxaseel.mybudgetpro.preference

import android.content.Context
import android.util.AttributeSet
import java.text.DecimalFormat
import java.text.NumberFormat
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.safeMessage

class NumberFormatPreference(context: Context, attrs: AttributeSet) :
    LocalizedFormatEditTextPreference(context, attrs) {
    override fun getDefaultValue(): String? =
        (
            NumberFormat.getCurrencyInstance(
                Utils.localeFromContext(context)
            ) as DecimalFormat
            ).toLocalizedPattern()

    override fun validate(newValue: String) = try {
        DecimalFormat().applyLocalizedPattern(newValue)
        null
    } catch (e: IllegalArgumentException) {
        context.getString(R.string.number_format_illegal) + " (${e.safeMessage})"
    }
}
