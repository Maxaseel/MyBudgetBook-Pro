package com.maxaseel.mybudgetpro.compose

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import com.maxaseel.mybudgetpro.util.AppDesign
import com.maxaseel.mybudgetpro.util.DesignFont
import com.maxaseel.mybudgetpro.util.DesignPalette
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.util.getDateTimeFormatter

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val injector = context.injector
    val design = AppDesign.read(injector.prefHandler())
    val palette = design.palette(darkTheme)
    MaterialTheme(
        colorScheme = baseColorScheme(context, darkTheme, dynamicColor).withDesign(palette),
        typography = design.font.typography()
    ) {
        CompositionLocalProvider(
            LocalCurrencyFormatter provides injector.currencyFormatter(),
            LocalDateFormatter provides getDateTimeFormatter(context),
            LocalColors provides Colors(
                income = palette.income?.let(::Color) ?: colorResource(id = R.color.colorIncome),
                expense = palette.expense?.let(::Color) ?: colorResource(id = R.color.colorExpense),
                transfer = colorResource(id = R.color.colorTransfer)
            ),
            LocalTracker provides injector.tracker(),
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            LocalCurrencyContext provides injector.currencyContext()
        ) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium, content)
        }
    }
}


internal fun baseColorScheme(context: Context, darkTheme: Boolean, dynamicColor: Boolean = true): ColorScheme =
    when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }

private fun foreground(background: Color): Color =
    if (background.luminance() >= .179f) Color.Black else Color.White

private fun contrast(foreground: Color, background: Color): Float {
    val fg = foreground.compositeOver(background).luminance()
    val bg = background.luminance()
    return (maxOf(fg, bg) + .05f) / (minOf(fg, bg) + .05f)
}

internal fun ColorScheme.readableSecondaryText(): Color {
    fun minimumContrast(color: Color) = minOf(
        contrast(color, surface),
        contrast(color, surfaceVariant)
    )
    val original = onSurfaceVariant
    val target = onSurface
    val required = 7f
    if (minimumContrast(original) >= required) return original
    if (minimumContrast(target) <= minimumContrast(original)) return original
    if (minimumContrast(target) < required) return target
    var low = 0f
    var high = 1f
    repeat(16) {
        val mid = (low + high) / 2f
        if (minimumContrast(lerp(original, target, mid)) >= required) high = mid else low = mid
    }
    return lerp(original, target, high)
}

internal fun ColorScheme.withDesign(palette: DesignPalette): ColorScheme {
    val primary = palette.primary?.let(::Color)
    val secondary = palette.secondary?.let(::Color)
    val primaryContainer = primary?.let { lerp(surface, it, .30f) }
    val secondaryContainer = secondary?.let { lerp(surface, it, .30f) }
    return copy(
        onSurfaceVariant = readableSecondaryText(),
        primary = primary ?: this.primary,
        onPrimary = primary?.let(::foreground) ?: onPrimary,
        primaryContainer = primaryContainer ?: this.primaryContainer,
        onPrimaryContainer = primaryContainer?.let(::foreground) ?: onPrimaryContainer,
        secondary = secondary ?: this.secondary,
        onSecondary = secondary?.let(::foreground) ?: onSecondary,
        secondaryContainer = secondaryContainer ?: this.secondaryContainer,
        onSecondaryContainer = secondaryContainer?.let(::foreground) ?: onSecondaryContainer
    )
}

internal fun DesignFont.typography(): Typography {
    val base = Typography()
    val family = when (this) {
        DesignFont.System -> return base
        DesignFont.Sans -> FontFamily.SansSerif
        DesignFont.Serif -> FontFamily.Serif
        DesignFont.Monospace -> FontFamily.Monospace
    }
    return with(base) {
        copy(
            displayLarge = displayLarge.copy(fontFamily = family),
            displayMedium = displayMedium.copy(fontFamily = family),
            displaySmall = displaySmall.copy(fontFamily = family),
            headlineLarge = headlineLarge.copy(fontFamily = family),
            headlineMedium = headlineMedium.copy(fontFamily = family),
            headlineSmall = headlineSmall.copy(fontFamily = family),
            titleLarge = titleLarge.copy(fontFamily = family),
            titleMedium = titleMedium.copy(fontFamily = family),
            titleSmall = titleSmall.copy(fontFamily = family),
            bodyLarge = bodyLarge.copy(fontFamily = family),
            bodyMedium = bodyMedium.copy(fontFamily = family),
            bodySmall = bodySmall.copy(fontFamily = family),
            labelLarge = labelLarge.copy(fontFamily = family),
            labelMedium = labelMedium.copy(fontFamily = family),
            labelSmall = labelSmall.copy(fontFamily = family)
        )
    }
}
