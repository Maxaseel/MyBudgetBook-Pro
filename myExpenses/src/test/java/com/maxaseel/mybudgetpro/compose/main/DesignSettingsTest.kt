package com.maxaseel.mybudgetpro.compose.main

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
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
}
