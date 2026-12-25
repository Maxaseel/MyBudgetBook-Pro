package com.maxaseel.mybudgetpro.dialog

import androidx.compose.runtime.Composable
import com.maxaseel.mybudgetpro.compose.IconSelector

interface OnIconSelectedListener {
    fun onIconSelected(icon: String)
}

class IconSelectorDialogFragment : ComposeBaseDialogFragment2() {

    override val fullScreenIfNotLarge = true

    @Composable
    override fun BuildContent() {
        IconSelector(onIconSelected = {
            (activity as? OnIconSelectedListener)?.onIconSelected(it)
            dismiss()
        })
    }
}
