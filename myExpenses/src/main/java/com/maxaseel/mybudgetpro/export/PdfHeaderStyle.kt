package com.maxaseel.mybudgetpro.export

import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import androidx.core.graphics.ColorUtils

data class PdfHeaderStyle(val color: Int = DEFAULT_COLOR, val fontSizePt: Int = DEFAULT_FONT_SIZE) {
    init {
        require(Color.alpha(color) == 255)
        require(fontSizePt in MIN_FONT_SIZE..MAX_FONT_SIZE)
    }

    fun styledText(text: String, baseFontSizePt: Float): CharSequence =
        SpannableString(text).apply {
            if (isNotEmpty()) {
                val textColor = if (ColorUtils.calculateLuminance(color) > 0.179) Color.BLACK else Color.WHITE
                setSpan(ForegroundColorSpan(textColor), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(RelativeSizeSpan(fontSizePt / baseFontSizePt), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

    companion object {
        const val DEFAULT_COLOR: Int = -4926745 // #B4D2E7
        const val DEFAULT_FONT_SIZE = 12
        const val MIN_FONT_SIZE = 6
        const val MAX_FONT_SIZE = 24
    }
}
