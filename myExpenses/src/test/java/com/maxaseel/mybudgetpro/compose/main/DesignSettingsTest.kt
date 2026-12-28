package com.maxaseel.mybudgetpro.compose.main

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.compose.typography
import com.maxaseel.mybudgetpro.compose.withDesign
import com.maxaseel.mybudgetpro.util.AppDesign
import com.maxaseel.mybudgetpro.util.DesignFont
import com.maxaseel.mybudgetpro.util.DesignPalette
import org.junit.Test

class DesignSettingsTest {
    @Test fun savedPalettesRemainIndependentAndApplyContrastAndFont() {
        val original = AppDesign(DesignFont.Monospace,
            light = DesignPalette(primary = 0xFF101010.toInt(), income = 0xFF234C23.toInt()),
            dark = DesignPalette(primary = -1, secondary = 0xFF0088CC.toInt()))
        val restored = AppDesign.decode(original.encode())
        assertThat(restored).isEqualTo(original)
        val light = lightColorScheme().withDesign(restored.palette(false))
        val dark = darkColorScheme().withDesign(restored.palette(true))
        assertThat(light.primary).isEqualTo(Color(0xFF101010))
        assertThat(light.onPrimary).isEqualTo(Color.White)
        assertThat(dark.primary).isEqualTo(Color.White)
        assertThat(dark.onPrimary).isEqualTo(Color.Black)
        assertThat(dark.secondary).isEqualTo(Color(0xFF0088CC))
        assertThat(restored.font.typography().bodyMedium.fontFamily).isEqualTo(FontFamily.Monospace)
    }
    @Test fun secondaryTextHasStrongerContrastInLightAndDarkSchemes() {
        listOf(
            lightColorScheme(surface = Color.White, surfaceVariant = Color(0xFFF4F4F4),
                onSurface = Color.Black, onSurfaceVariant = Color(0xFF999999)),
            darkColorScheme(surface = Color.Black, surfaceVariant = Color(0xFF202020),
                onSurface = Color.White, onSurfaceVariant = Color(0xFF777777))
        ).forEach { base ->
            val adjusted = base.withDesign(DesignPalette())
            assertThat(contrast(adjusted.onSurfaceVariant, base.surface)).isAtLeast(6.99f)
            assertThat(contrast(adjusted.onSurfaceVariant, base.surfaceVariant)).isAtLeast(6.99f)
            assertThat(adjusted.primary).isEqualTo(base.primary)
        }
    }

    @Test fun highContrastSecondaryTextRemainsUnchanged() {
        val base = lightColorScheme(
            surface = Color.White, surfaceVariant = Color.White,
            onSurface = Color.Black, onSurfaceVariant = Color.Black
        )
        assertThat(base.withDesign(DesignPalette()).onSurfaceVariant).isEqualTo(Color.Black)
    }

    private fun contrast(foreground: Color, background: Color): Float {
        val a = foreground.luminance()
        val b = background.luminance()
        return (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
    }

}
