package com.maxaseel.mybudgetpro.ui

import android.view.View
import androidx.annotation.ColorInt
import eltos.simpledialogfragment.color.ColorView
import com.maxaseel.mybudgetpro.databinding.ColorInputBinding

fun ColorInputBinding.bindListener(listener: View.OnClickListener) {
    ColorEdit.setOnClickListener(listener)
}

fun ColorInputBinding.setColor(@ColorInt color: Int) {
    ColorIndicator.setBackgroundColor(color)
    ColorIndicator.contentDescription = ColorView.colorToRGBString(color)
}
