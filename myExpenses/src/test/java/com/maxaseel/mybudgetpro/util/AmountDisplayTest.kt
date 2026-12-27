package com.maxaseel.mybudgetpro.util

import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Money
import java.math.BigDecimal
import java.util.Locale
import org.junit.Test

class AmountDisplayTest {
    private val dollars = CurrencyUnit("USD", "$", 2)

    @Test
    fun customFormattingDoesNotChangeStoredPrecision() {
        val amount = Money(dollars, -123456789L)
        val format = AmountDisplay("custom", ".", ",", 0, "USD", parentheses = true)
            .formatter(dollars, Locale.US, Locale.US)
        assertThat(format.format(amount.amountMajor)).isEqualTo("(1.234.568 USD)")
        assertThat(amount.amountMajor).isEqualTo(BigDecimal("-1234567.89"))
    }

    @Test
    fun systemAndCountryFormatsUseDifferentSeparatorsForTheSameAmount() {
        val amount = BigDecimal("1234.56")
        val system = AmountDisplay("system").formatter(dollars, Locale.US, Locale.GERMANY)
        val country = AmountDisplay("en-US").formatter(dollars, Locale.US, Locale.GERMANY)
        assertThat(system.format(amount)).contains("1.234,56")
        assertThat(country.format(amount)).contains("1,234.56")
    }
}
