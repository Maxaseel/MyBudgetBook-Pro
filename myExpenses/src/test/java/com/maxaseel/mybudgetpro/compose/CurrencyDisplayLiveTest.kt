package com.maxaseel.mybudgetpro.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.AmountDisplay
import com.maxaseel.mybudgetpro.util.CurrencyFormatter
import com.maxaseel.mybudgetpro.util.formatter
import java.math.BigDecimal
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CurrencyDisplayLiveTest : BaseTestWithRepository() {
    @get:Rule val compose = createComposeRule()

    @Test fun changesUpdateVisibleAmountsWithoutChangingData() {
        val original = prefHandler.getString(PrefKey.AMOUNT_DISPLAY)
        val formatter = CurrencyFormatter(prefHandler, application)
        val unit = CurrencyUnit.DebugInstance
        val first = AmountDisplay("custom", ".", ",", 2, "OLD", parentheses = true)
        val second = AmountDisplay("custom", ",", ".", 0, "NEW", symbolOnRight = false)
        fun expected(display: AmountDisplay) =
            display.formatter(unit, application.wrappedContext).format(BigDecimal("-1234.56"))
        try {
            first.save(prefHandler)
            compose.setContent {
                CompositionLocalProvider(LocalCurrencyFormatter provides formatter) {
                    AmountText(-123456L, unit, Modifier.testTag("amount"))
                    SumDetails(Money(unit, 0), Money(unit, -123456L), Money(unit, 0), false)
                }
            }
            compose.onNodeWithTag("amount").assertTextEquals(expected(first))
            compose.onNodeWithText("⊖ ${expected(first)}").assertExists()
            compose.runOnIdle {
                second.save(prefHandler)
                formatter.invalidate(contentResolver)
            }
            compose.onNodeWithTag("amount").assertTextEquals(expected(second))
            compose.onNodeWithText("⊖ ${expected(second)}").assertExists()
        } finally {
            prefHandler.putString(PrefKey.AMOUNT_DISPLAY, original)
            formatter.invalidate(contentResolver)
        }
    }
}
