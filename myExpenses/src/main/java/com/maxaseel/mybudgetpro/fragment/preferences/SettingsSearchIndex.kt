package com.maxaseel.mybudgetpro.fragment.preferences

import android.content.Context
import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.util.TypedValue
import androidx.annotation.XmlRes
import androidx.core.graphics.ColorUtils
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.CommodityType
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import java.text.Normalizer
import org.xmlpull.v1.XmlPullParser

internal data class SettingsSearchEntry(
    val headerKey: String,
    val preferenceKey: String?,
    val title: String,
    val section: String,
    val description: String? = null,
    val designTarget: String? = null
)

internal const val PRICE_HISTORY_SEARCH_PREFIX = "settings_price_history_"
internal fun priceHistoryPreferenceKey(commodity: String, base: String) =
    "$PRICE_HISTORY_SEARCH_PREFIX${commodity.length}_${commodity}_$base"

internal object SettingsSearchIndex {
    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    private data class Section(val key: String, @XmlRes val resources: List<Int>)

    fun build(context: Context, handler: PrefHandler, headers: PreferenceScreen): List<SettingsSearchEntry> {
        val sections = listOf(
            Section("general", listOf(R.xml.preferences_general)),
            Section("input_preferences", listOf(R.xml.preferences_input)),
            Section(handler.getKey(PrefKey.CATEGORY_SECURITY), listOf(R.xml.preferences_protection)),
            Section("currency_display", listOf(R.xml.preferences_currency)),
            Section("data", listOf(R.xml.preferences_data)),
            Section("ui", listOf(R.xml.preferences_ui)),
            Section(handler.getKey(PrefKey.CATEGORY_IO), listOf(R.xml.preferences_io, R.xml.preferences_include_share)),
            Section(handler.getKey(PrefKey.CATEGORY_BACKUP_RESTORE), listOf(R.xml.preferences_backup_restore, R.xml.preferences_include_share)),
            Section("ocr", listOf(R.xml.preferences_ocr)),
            Section("sync", listOf(R.xml.preferences_sync)),
            Section("web_ui", listOf(R.xml.preferences_web_ui)),
            Section("attach_picture", listOf(R.xml.preferences_attach_picture)),
            Section("print", listOf(R.xml.preferences_print)),
            Section("advanced", listOf(R.xml.preferences_advanced))
        )
        val entries = mutableListOf<SettingsSearchEntry>()
        sections.forEach { section ->
            val header = headers.findPreference<Preference>(section.key) ?: return@forEach
            if (!header.isVisible) return@forEach
            val sectionTitle = header.title?.toString().orEmpty()
            if (sectionTitle.isNotBlank()) entries += SettingsSearchEntry(section.key, null, sectionTitle, sectionTitle)
            section.resources.forEach { resource ->
                context.resources.getXml(resource).use { parser ->
                    while (parser.next() != XmlPullParser.END_DOCUMENT) {
                        if (parser.eventType != XmlPullParser.START_TAG || parser.depth == 1) continue
                        val key = parser.stringAttribute(context, "key") ?: continue
                        val title = dynamicTitle(context, handler, key)
                            ?: parser.stringAttribute(context, "title")
                            ?: parser.stringAttribute(context, "summary")
                            ?: continue
                        if (title.isBlank()) continue
                        val summary = parser.stringAttribute(context, "summary")
                        entries += SettingsSearchEntry(section.key, key, title, sectionTitle, summary)
                    }
                }
            }
        }
        headers.findPreference<Preference>("currency_display")?.takeIf { it.isVisible }?.let { header ->
            val section = header.title.toString()
            currencyDisplayChoices(context).forEach { (mode, title) ->
                entries += SettingsSearchEntry(header.key, "currency_preview_$mode", title, section)
            }
            entries += SettingsSearchEntry(header.key, "currency_preview_legacy",
                context.getString(R.string.currency_use_legacy), section)
        }
        headers.findPreference<Preference>("design_preferences")?.takeIf { it.isVisible }?.let { header ->
            val title = header.title.toString()
            entries += SettingsSearchEntry(header.key, null, title, title, designTarget = "design")
            designLabels.forEach { (key, label) ->
                entries += SettingsSearchEntry(header.key, null, context.getString(label), title, designTarget = key)
            }
        }
        for (index in 0 until headers.preferenceCount) {
            val preference = headers.getPreference(index)
            if (preference.key != null && preference.fragment == null &&
                preference.intent == null && preference.title != null && preference.key != "settings_search" &&
                sections.none { it.key == preference.key }
            ) {
                entries += SettingsSearchEntry(preference.key, null, preference.title.toString(),
                    context.getString(R.string.settings_label))
            }
        }
        return entries.distinctBy { Triple(it.headerKey, it.preferenceKey, it.designTarget) }
    }

    private fun XmlPullParser.stringAttribute(context: Context, name: String): String? {
        val parser = this as android.content.res.XmlResourceParser
        val id = parser.getAttributeResourceValue(ANDROID_NS, name, 0)
        if (id != 0) return runCatching { context.getString(id) }.getOrNull()
        return parser.getAttributeValue(ANDROID_NS, name)?.takeUnless { it.startsWith("?") || it.startsWith("@") }
    }

    private fun dynamicTitle(context: Context, handler: PrefHandler, key: String): String? = when (key) {
        handler.getKey(PrefKey.IMPORT_QIF) -> context.getString(R.string.pref_import_title, "QIF")
        handler.getKey(PrefKey.IMPORT_CSV) -> context.getString(R.string.pref_import_title, "CSV")
        handler.getKey(PrefKey.CSV_EXPORT) -> context.getString(R.string.export_to_format, "CSV")
        handler.getKey(PrefKey.CSV_EXPORT_ORIGINAL_EQUIVALENT_AMOUNTS) ->
            context.getString(R.string.menu_original_amount) + " / " + context.getString(R.string.menu_equivalent_amount)
        handler.getKey(PrefKey.SYNC_NOW_ALL) -> context.getString(R.string.menu_sync_now)
        handler.getKey(PrefKey.MANAGE_CURRENCIES) -> CommodityType.title(context.resources)
        handler.getKey(PrefKey.UI_ITEM_RENDERER_LEGACY) ->
            context.getString(R.string.style) + " : " + context.getString(R.string.compact)
        handler.getKey(PrefKey.CUSTOM_DATE_FORMAT_NEW_TRANSACTION_LIST) ->
            context.getString(R.string.date_format) + " (" + context.getString(R.string.help_MyExpenses_title) + ")"
        else -> null
    }

    private val designLabels: List<Pair<String, Int>> = listOf(
        "font" to R.string.design_font_label,
        "automatic" to R.string.design_automatic_mode,
        "light" to R.string.pref_ui_theme_light,
        "dark" to R.string.pref_ui_theme_dark,
        "primary" to R.string.design_primary_color,
        "secondary" to R.string.design_secondary_color,
        "expense" to R.string.expense,
        "income" to R.string.income
    )

    fun filter(entries: List<SettingsSearchEntry>, query: String): List<SettingsSearchEntry> {
        val needle = normalized(query).value.trim()
        if (needle.isEmpty()) return emptyList()
        return entries.filter { entry ->
            listOfNotNull(entry.title, entry.description, entry.section).any { normalized(it).value.contains(needle) }
        }
    }

    fun highlight(context: Context, text: CharSequence, query: String): CharSequence {
        val source = text.toString()
        val normalizedSource = normalized(source)
        val needle = normalized(query).value.trim()
        if (needle.isEmpty()) return text
        val colorValue = TypedValue()
        val color = if (context.theme.resolveAttribute(android.R.attr.colorAccent, colorValue, true)) {
            if (colorValue.resourceId != 0) runCatching { context.getColor(colorValue.resourceId) }.getOrDefault(colorValue.data)
            else colorValue.data
        } else Color.YELLOW
        val result = SpannableString(text)
        var from = 0
        while (from <= normalizedSource.value.length - needle.length) {
            val index = normalizedSource.value.indexOf(needle, from)
            if (index < 0) break
            result.setSpan(BackgroundColorSpan(ColorUtils.setAlphaComponent(color, 96)),
                normalizedSource.originalIndices[index], normalizedSource.originalIndices[index + needle.length - 1] + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            from = index + needle.length
        }
        return result
    }

    private data class Normalized(val value: String, val originalIndices: List<Int>)

    private fun normalized(text: String): Normalized {
        val value = StringBuilder()
        val indices = mutableListOf<Int>()
        text.forEachIndexed { index, char ->
            val decomposed = Normalizer.normalize(char.toString(), Normalizer.Form.NFKD)
            decomposed.forEach { part ->
                val type = Character.getType(part)
                if (type != Character.NON_SPACING_MARK.toInt() && type != Character.COMBINING_SPACING_MARK.toInt() && part != '\u0640') {
                    val normalized = when (part) {
                        'ى' -> 'ي'
                        'ة' -> 'ه'
                        in '٠'..'٩' -> '0' + (part - '٠')
                        in '۰'..'۹' -> '0' + (part - '۰')
                        else -> part.lowercaseChar()
                    }
                    value.append(normalized)
                    indices += index
                }
            }
        }
        return Normalized(value.toString(), indices)
    }
}
