package com.maxaseel.mybudgetpro.fragment.preferences

import android.content.res.Resources
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.annotation.Keep
import androidx.core.widget.doAfterTextChanged
import androidx.preference.CheckBoxPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.util.AmountDisplay
import java.math.BigDecimal
import java.text.Collator
import java.util.Currency
import java.util.Locale

internal fun currencyDisplayChoices(context: android.content.Context): List<Pair<String, String>> {
    val appLocale = context.resources.configuration.locales[0]
    val systemLocale = Resources.getSystem().configuration.locales[0]
    val collator = Collator.getInstance(appLocale)
    val countries = Locale.getAvailableLocales().asSequence()
        .filter { it.country.length == 2 && it.variant.isEmpty() && it.extensionKeys.isEmpty() }
        .filter { runCatching { Currency.getInstance(it)?.defaultFractionDigits ?: -1 }.getOrDefault(-1) >= 0 }
        .sortedWith(compareBy<Locale> { it.language != appLocale.language }.thenBy { it.toLanguageTag() })
        .distinctBy { it.country }
        .sortedWith { left, right -> collator.compare(left.getDisplayCountry(appLocale), right.getDisplayCountry(appLocale)) }
        .map { it.toLanguageTag() to it.getDisplayCountry(appLocale) }
        .toList()
    return listOf(
        "system" to context.getString(R.string.currency_system_format, systemLocale.getDisplayName(appLocale)),
        "app" to context.getString(R.string.currency_app_format, appLocale.getDisplayName(appLocale)),
        "custom" to context.getString(R.string.currency_custom_format)
    ) + countries
}

@Keep
class PreferencesCurrencyFragment : BasePreferenceFragment() {
    override val preferencesResId = R.xml.preferences_currency
    private val appLocale get() = resources.configuration.locales[0]
    private val systemLocale get() = Resources.getSystem().configuration.locales[0]
    private val homeUnit get() = requireContext().injector.currencyContext().homeCurrencyUnit
    private val sample = BigDecimal("-1234.56")

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        populate()
    }

    private fun populate() {
        while (preferenceScreen.preferenceCount > 1) {
            preferenceScreen.removePreference(preferenceScreen.getPreference(1))
        }
        val context = requireContext()
        val saved = AmountDisplay.read(prefHandler)
        fun add(titleText: String, display: AmountDisplay, category: PreferenceCategory? = null) {
            val locale = display.locale(appLocale, systemLocale)
            val unit = if (display.mode == "custom") homeUnit else runCatching {
                CurrencyUnit(Currency.getInstance(locale))
            }.getOrDefault(homeUnit).takeIf { it.fractionDigits >= 0 } ?: homeUnit
            val choice = CheckBoxPreference(context).apply {
                key = "currency_preview_" + display.mode
                title = titleText
                isPersistent = false
                isChecked = saved?.mode == display.mode
                if (display.mode != "custom" || saved?.mode == "custom") {
                    summary = display.formatter(unit, appLocale, systemLocale).format(sample)
                }
                setOnPreferenceChangeListener { _, _ -> false }
                setOnPreferenceClickListener {
                    if (display.mode == "custom") edit(display) else select(display)
                    true
                }
            }
            (category ?: preferenceScreen).addPreference(choice)
        }
        val choices = currencyDisplayChoices(context)
        add(choices[0].second, AmountDisplay("system"))
        add(choices[1].second, AmountDisplay())
        add(choices[2].second, saved?.takeIf { it.mode == "custom" }
            ?: AmountDisplay(mode = "custom", digits = homeUnit.fractionDigits.coerceIn(0, 6), symbol = homeUnit.symbol))
        preferenceScreen.addPreference(Preference(context).apply {
            key = "currency_preview_legacy"
            title = getString(R.string.currency_use_legacy)
            summary = getString(R.string.currency_use_legacy_summary)
            setOnPreferenceClickListener {
                prefHandler.putString(com.maxaseel.mybudgetpro.preference.PrefKey.AMOUNT_DISPLAY, null)
                refresh()
                true
            }
        })
        val countries = PreferenceCategory(context).apply { setTitle(R.string.currency_countries) }
        preferenceScreen.addPreference(countries)
        choices.drop(3).forEach { (mode, title) -> add(title, AmountDisplay(mode), countries) }
    }

    private fun refresh() {
        currencyFormatter.invalidate(requireContext().contentResolver)
        populate()
    }

    private fun select(display: AmountDisplay) {
        display.save(prefHandler)
        refresh()
    }

    private fun edit(initial: AmountDisplay) {
        val context = requireContext()
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val inset = (resources.displayMetrics.density * 24).toInt()
            setPaddingRelative(inset, inset / 2, inset, 0)
        }
        val preview = TextView(context).apply {
            textSize = 22f
            gravity = android.view.Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_LTR
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        content.addView(preview)
        fun choices(label: Int, options: List<String>, selected: Int): Spinner {
            val spinner = Spinner(context).apply {
                id = View.generateViewId()
                adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, options)
                setSelection(selected.coerceAtLeast(0))
            }
            content.addView(TextView(context).apply { setText(label); labelFor = spinner.id })
            content.addView(spinner)
            return spinner
        }
        val groups = listOf(",", ".", "٬", " ", "")
        val decimals = listOf(".", ",", "٫")
        val grouping = choices(R.string.currency_grouping, groups.take(3) +
            listOf(getString(R.string.currency_space), getString(R.string.currency_no_grouping)), groups.indexOf(initial.grouping))
        val decimal = choices(R.string.currency_decimal, decimals, decimals.indexOf(initial.decimal))
        val digits = choices(R.string.currency_digits, (0..6).map(Int::toString), initial.digits)
        val symbol = EditText(context).apply {
            setHint(R.string.currency_custom_symbol_hint)
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT
            filters = arrayOf(android.text.InputFilter.LengthFilter(16))
            setText(initial.symbol)
        }
        content.addView(symbol)
        val position = choices(R.string.currency_symbol_position,
            listOf(getString(R.string.currency_left), getString(R.string.currency_right)),
            if (initial.symbolOnRight) 1 else 0)
        val negative = CheckBox(context).apply {
            setText(R.string.currency_negative_parentheses)
            isChecked = initial.parentheses
        }
        content.addView(negative)
        fun current() = AmountDisplay("custom", groups[grouping.selectedItemPosition],
            decimals[decimal.selectedItemPosition], digits.selectedItemPosition, symbol.text.toString().trim(),
            position.selectedItemPosition == 1, negative.isChecked)
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.currency_custom_format)
            .setView(ScrollView(context).apply { addView(content) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.currency_save) { _, _ -> select(current()) }
            .create()
        fun update() {
            val display = current()
            val valid = display.grouping != display.decimal
            preview.text = if (valid) display.formatter(homeUnit, appLocale, systemLocale).format(sample)
                else getString(R.string.currency_distinct_separators)
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)?.isEnabled = valid
        }
        val listener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = update()
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        listOf(grouping, decimal, digits, position).forEach { it.onItemSelectedListener = listener }
        symbol.doAfterTextChanged { update() }
        negative.setOnCheckedChangeListener { _, _ -> update() }
        dialog.setOnShowListener { update() }
        dialog.show()
    }
}
