package com.maxaseel.mybudgetpro.util

import android.content.Context
import android.content.res.Resources
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Presentation only: fraction digits here never change the currency's stored minor units. */
@Serializable
internal data class AmountDisplay(
    val mode: String = "app",
    val grouping: String = ",",
    val decimal: String = ".",
    val digits: Int = 2,
    val symbol: String = "",
    val symbolOnRight: Boolean = true,
    val parentheses: Boolean = false
) {
    fun save(preferences: PrefHandler) =
        preferences.putString(PrefKey.AMOUNT_DISPLAY, Json.encodeToString(serializer(), this))

    fun locale(appLocale: Locale, systemLocale: Locale): Locale = when (mode) {
        "system" -> systemLocale
        "app", "custom" -> appLocale
        else -> Locale.forLanguageTag(mode)
    }

    fun formatter(unit: CurrencyUnit, appLocale: Locale, systemLocale: Locale): DecimalFormat {
        val locale = locale(appLocale, systemLocale)
        if (mode != "custom") {
            return (NumberFormat.getCurrencyInstance(locale) as DecimalFormat).apply {
                val currency = runCatching { Currency.getInstance(unit.code) }.getOrNull()
                if (currency != null) this.currency = currency
                decimalFormatSymbols = decimalFormatSymbols.apply {
                    currencySymbol = currency?.getSymbol(locale) ?: unit.symbol
                }
                minimumFractionDigits = unit.fractionDigits
                maximumFractionDigits = unit.fractionDigits
            }
        }
        require(decimal.singleOrNull() != null && (grouping.isEmpty() || grouping.singleOrNull() != null) &&
            grouping != decimal && digits in 0..6)
        return DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(locale)).apply {
            decimalFormatSymbols = decimalFormatSymbols.apply {
                decimalSeparator = decimal.single()
                monetaryDecimalSeparator = decimal.single()
                if (grouping.isNotEmpty()) groupingSeparator = grouping.single()
                minusSign = '−'
            }
            isGroupingUsed = grouping.isNotEmpty()
            maximumFractionDigits = digits
            minimumFractionDigits = digits
            positivePrefix = if (!symbolOnRight && symbol.isNotEmpty()) "$symbol " else ""
            positiveSuffix = if (symbolOnRight && symbol.isNotEmpty()) " $symbol" else ""
            negativePrefix = (if (parentheses) "(" else "−") + positivePrefix
            negativeSuffix = positiveSuffix + if (parentheses) ")" else ""
        }
    }

    companion object {
        fun read(preferences: PrefHandler): AmountDisplay? =
            preferences.getString(PrefKey.AMOUNT_DISPLAY)?.let {
                runCatching { Json.decodeFromString(serializer(), it) }.getOrNull()
            }
    }
}


internal fun Context.amountDisplay(): AmountDisplay? = AmountDisplay.read(injector.prefHandler())

internal fun AmountDisplay.formatter(unit: CurrencyUnit, context: Context): DecimalFormat =
    formatter(unit, context.resources.configuration.locales[0], Resources.getSystem().configuration.locales[0])
