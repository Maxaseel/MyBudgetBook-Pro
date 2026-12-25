package com.maxaseel.mybudgetpro.preference

import android.content.Context
import android.util.AttributeSet
import java.text.SimpleDateFormat
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.validateDateFormat

class DateFormatPreference(context: Context, attrs: AttributeSet) :
    LocalizedFormatEditTextPreference(context, attrs) {
    override fun getDefaultValue(): String? =
        (Utils.getFrameworkDateFormatSafe(context) as? SimpleDateFormat)?.toPattern()

    override fun validate(newValue: String) = validateDateFormat(context, newValue)
}
