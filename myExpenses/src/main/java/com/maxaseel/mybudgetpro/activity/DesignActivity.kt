package com.maxaseel.mybudgetpro.activity

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.baseColorScheme
import com.maxaseel.mybudgetpro.compose.typography
import com.maxaseel.mybudgetpro.compose.withDesign
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.util.AppDesign
import com.maxaseel.mybudgetpro.util.DesignFont
import com.maxaseel.mybudgetpro.util.DesignPalette
import com.maxaseel.mybudgetpro.util.ui.setNightMode
import java.util.Locale

class DesignActivity : BaseActivity() {
    override fun onCurrencySelectionChanged(currencyUnit: CurrencyUnit) = Unit

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = prefHandler.uiMode(this) ?: "system"
        val systemDark = (android.content.res.Resources.getSystem().configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val design = AppDesign.read(prefHandler)
        setContent {
            DesignEditor(design, mode, systemDark, intent.getStringExtra(SEARCH_TARGET), onClose = ::finish) { updated, selectedMode ->
                prefHandler.putString(PrefKey.APP_DESIGN, updated.encode())
                prefHandler.putString(PrefKey.UI_THEME, selectedMode)
                setNightMode(prefHandler, this)
                finish()
            }
        }
    }

    private enum class ColorSlot(val label: Int) {
        Primary(R.string.design_primary_color), Secondary(R.string.design_secondary_color),
        Expense(R.string.expense), Income(R.string.income);

        fun read(palette: DesignPalette) = when (this) {
            Primary -> palette.primary
            Secondary -> palette.secondary
            Expense -> palette.expense
            Income -> palette.income
        }
        fun write(palette: DesignPalette, argb: Int?) = when (this) {
            Primary -> palette.copy(primary = argb)
            Secondary -> palette.copy(secondary = argb)
            Expense -> palette.copy(expense = argb)
            Income -> palette.copy(income = argb)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun DesignEditor(
        initial: AppDesign,
        mode: String,
        systemDark: Boolean,
        searchTarget: String?,
        onClose: () -> Unit,
        onSave: (AppDesign, String) -> Unit
    ) {
        val context = LocalContext.current
        var encoded by rememberSaveable { mutableStateOf(initial.encode()) }
        val design = AppDesign.decode(encoded)
        var automatic by rememberSaveable { mutableStateOf(mode != "light" && mode != "dark") }
        var dark by rememberSaveable { mutableStateOf(mode == "dark" || (automatic && systemDark)) }
        var fontsOpen by rememberSaveable { mutableStateOf(false) }
        var selectedSlot by rememberSaveable { mutableStateOf<String?>(null) }
        var hex by rememberSaveable { mutableStateOf("") }
        val palette = design.palette(dark)
        val baseScheme = baseColorScheme(context, dark)
        fun color(slot: ColorSlot): Int = slot.read(palette) ?: when (slot) {
            ColorSlot.Primary -> baseScheme.primary.toArgb()
            ColorSlot.Secondary -> baseScheme.secondary.toArgb()
            ColorSlot.Expense -> ContextCompat.getColor(context,
                if (dark) R.color.colorExpenseLight else R.color.colorExpenseDark)
            ColorSlot.Income -> ContextCompat.getColor(context,
                if (dark) R.color.colorIncomeLight else R.color.colorIncomeDark)
        }
        fun setColor(slot: ColorSlot, argb: Int?) {
            encoded = design.withPalette(dark, slot.write(palette, argb)).encode()
            selectedSlot = null
        }
        fun fontTitle(font: DesignFont) = when (font) {
            DesignFont.System -> R.string.design_font_system
            DesignFont.Sans -> R.string.design_font_sans
            DesignFont.Serif -> R.string.design_font_serif
            DesignFont.Monospace -> R.string.design_font_monospace
        }
        SideEffect {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
        MaterialTheme(colorScheme = baseScheme.withDesign(palette), typography = design.font.typography()) {
            val searchRequester = remember { BringIntoViewRequester() }
            val searchColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            val searchOutline = MaterialTheme.colorScheme.primary
            fun Modifier.searchTarget(key: String): Modifier = if (searchTarget == key) {
                bringIntoViewRequester(searchRequester).testTag("settings_search_design_target_$key").background(searchColor)
                    .border(2.dp, searchOutline, RoundedCornerShape(4.dp))
            } else this
            LaunchedEffect(searchTarget) {
                if (searchTarget != null && searchTarget != "design") {
                    withFrameNanos { }
                    searchRequester.bringIntoView()
                }
            }
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(R.string.design_settings_title)) },
                        navigationIcon = {
                            IconButton(onClick = onClose) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.menu_close))
                            }
                        },
                        actions = {
                            IconButton(onClick = onClose) {
                                Icon(Icons.Default.Close, stringResource(R.string.design_collapse))
                            }
                        }
                    )
                },
                bottomBar = {
                    Button(
                        onClick = { onSave(design, if (automatic) "system" else if (dark) "dark" else "light") },
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { Text(stringResource(R.string.currency_save)) }
                }
            ) { padding ->
                Column(
                    Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(stringResource(R.string.design_font_label), Modifier.searchTarget("font"), style = MaterialTheme.typography.labelLarge)
                    Box {
                        OutlinedButton(onClick = { fontsOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(fontTitle(design.font)))
                        }
                        DropdownMenu(expanded = fontsOpen, onDismissRequest = { fontsOpen = false }) {
                            DesignFont.entries.forEach { font ->
                                DropdownMenuItem(text = { Text(stringResource(fontTitle(font))) }, onClick = {
                                    encoded = design.copy(font = font).encode()
                                    fontsOpen = false
                                })
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().searchTarget("automatic"), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(automatic, onCheckedChange = { automatic = it; if (it) dark = systemDark })
                        Text(stringResource(R.string.design_automatic_mode),
                            Modifier.weight(1f).clickable { automatic = !automatic; if (automatic) dark = systemDark })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to R.string.pref_ui_theme_light, true to R.string.pref_ui_theme_dark).forEach { (value, label) ->
                            if (value == dark) {
                                Button(onClick = { dark = value }, modifier = Modifier.weight(1f).searchTarget(if (value) "dark" else "light")) { Text(stringResource(label)) }
                            } else {
                                OutlinedButton(onClick = { dark = value }, modifier = Modifier.weight(1f).searchTarget(if (value) "dark" else "light")) { Text(stringResource(label)) }
                            }
                        }
                    }
                    if (automatic) Text(stringResource(R.string.design_preview_only), style = MaterialTheme.typography.bodySmall)
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ColorSlot.entries.chunked(2).forEach { slots ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    slots.forEach { slot ->
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f).searchTarget(slot.name.lowercase(Locale.ROOT)),
                                            onClick = {
                                                hex = String.format(Locale.ROOT, "#%06X", color(slot) and 0xffffff)
                                                selectedSlot = slot.name
                                            }
                                        ) {
                                            Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Box(Modifier.size(42.dp).background(Color(color(slot)), CircleShape)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                                                Text(stringResource(slot.label), Modifier.padding(top = 8.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            selectedSlot?.let { name ->
                val slot = ColorSlot.valueOf(name)
                val value = hex.trim().removePrefix("#")
                val valid = value.length == 6 && value.all { it in "0123456789abcdefABCDEF" }
                AlertDialog(
                    onDismissRequest = { selectedSlot = null },
                    title = { Text(stringResource(slot.label)) },
                    text = {
                        Column {
                            OutlinedTextField(value = hex, onValueChange = { hex = it }, singleLine = true,
                                label = { Text(stringResource(R.string.design_custom_color)) },
                                isError = !valid)
                            if (!valid) Text(stringResource(R.string.design_color_invalid))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                listOf(0xFF4058A8, 0xFF0D766E, 0xFFE84D55, 0xFF398A46, 0xFF353535, 0xFFFFFFFF)
                                    .forEach { color ->
                                        val preset = String.format(Locale.ROOT, "#%06X", color.toInt() and 0xffffff)
                                        IconButton(onClick = { hex = preset }) {
                                            Box(Modifier.size(22.dp).background(Color(color.toInt()), CircleShape)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                                .semantics { contentDescription = preset })
                                        }
                                    }
                            }
                            TextButton(onClick = { setColor(slot, null) }) { Text(stringResource(R.string.design_reset_color)) }
                        }
                    },
                    confirmButton = {
                        TextButton(enabled = valid, onClick = { setColor(slot, value.toInt(16) or 0xFF000000.toInt()) }) {
                            Text(stringResource(android.R.string.ok))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { selectedSlot = null }) { Text(stringResource(android.R.string.cancel)) }
                    }
                )
            }
        }
    }

    companion object {
        const val SEARCH_TARGET = "settingsSearchDesignTarget"
        const val SEARCH_QUERY = "settingsSearchQuery"
    }
}
