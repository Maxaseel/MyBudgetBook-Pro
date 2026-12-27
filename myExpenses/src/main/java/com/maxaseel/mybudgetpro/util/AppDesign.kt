package com.maxaseel.mybudgetpro.util

import android.content.Context
import android.content.res.Configuration
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal enum class DesignFont { System, Sans, Serif, Monospace }

@Serializable
internal data class DesignPalette(
    val primary: Int? = null,
    val secondary: Int? = null,
    val expense: Int? = null,
    val income: Int? = null
)

@Serializable
internal data class AppDesign(
    val font: DesignFont = DesignFont.System,
    val light: DesignPalette = DesignPalette(),
    val dark: DesignPalette = DesignPalette()
) {
    fun palette(isDark: Boolean) = if (isDark) dark else light

    fun withPalette(isDark: Boolean, palette: DesignPalette) =
        if (isDark) copy(dark = palette) else copy(light = palette)

    fun encode(): String = Json.encodeToString(serializer(), this)

    companion object {
        fun decode(value: String?): AppDesign = value?.let {
            runCatching { Json.decodeFromString(serializer(), it) }.getOrNull()
        } ?: AppDesign()

        fun read(prefs: PrefHandler) = decode(prefs.getString(PrefKey.APP_DESIGN))
    }
}

internal fun Context.designPalette(): DesignPalette = AppDesign.read(injector.prefHandler())
    .palette(resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)

internal fun Context.designAmountColor(sign: Int): Int? = designPalette().let {
    when {
        sign > 0 -> it.income
        sign < 0 -> it.expense
        else -> null
    }
}
