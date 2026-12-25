package com.maxaseel.mybudgetpro.util

import android.content.Context
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.mockito.ArgumentMatchers
import org.mockito.Mockito
import org.mockito.Mockito.mock
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.util.TextUtils.appendCurrencyDescription
import com.maxaseel.mybudgetpro.util.TextUtils.appendCurrencySymbol
import com.maxaseel.mybudgetpro.util.TextUtils.concatResStrings
import com.maxaseel.mybudgetpro.util.TextUtils.formatQifCategory
import com.maxaseel.mybudgetpro.util.TextUtils.joinEnum

internal class TextUtilsTest {
    @Suppress("unused")
    enum class TestEnum {
        One, Two, Three
    }

    private val ctx = mock(Context::class.java).also {
        Mockito.`when`(
            it.getString(
                ArgumentMatchers.eq(R.string.Main_1)
            )
        ).thenReturn("Main1")
        Mockito.`when`(
            it.getString(
                ArgumentMatchers.eq(R.string.Main_2)
            )
        ).thenReturn("Main2")
    }
    private val currency = CurrencyUnit("EUR", "€", 2, "Euro")

    @Test
    fun joinEnum() {
        assertThat(joinEnum<TestEnum>()).isEqualTo("'One','Two','Three'")
    }

    @Test
    fun concatResStrings() {
        assertThat(
            concatResStrings(
                ctx,
                R.string.Main_1,
                R.string.Main_2
            )
        ).isEqualTo("Main1 Main2")
    }

    @Test
    fun appendCurrencySymbol() {
        assertThat(appendCurrencySymbol(ctx, R.string.Main_1, currency)).isEqualTo("Main1 (€)")
    }

    @Test
    fun appendCurrencyDescription() {
        assertThat(
            appendCurrencyDescription(
                ctx,
                R.string.Main_1,
                currency
            )
        ).isEqualTo("Main1 (Euro)")
    }

    @Test
    fun formatQifCategory() {
        assertThat(formatQifCategory("Main", "Sub")).isEqualTo("Main:Sub")
    }

/*    @Test
    fun getDisplayNameForScript() {
        arrayOf("CN", "HK", "TW").forEach {
        //arrayOf("ar", "bg", "ca", "cs", "da", "de", "el", "es", "eu", "fr", "hr", "hu", "it", "iw", "ja", "km", "kn", "ko", "ms", "pl", "pt", "ro", "ru", "si", "ta", "te", "tr", "uk", "vi").forEach {
            val locale= Locale("zh", it)
            //val locale = Locale(it)
            println()
            println(it)
            println()
            arrayOf("Latn", "Han", "Deva", "Jpan", "Kore").forEach {
                println(
                    "<string name=\"title_mlkit_${it.lowercase(Locale.ROOT)}\">ML Kit ${
                        getDisplayNameForScript(
                            locale,
                            it
                        )
                    }</string>"
                )
            }
        }
    }*/
}