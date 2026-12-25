package com.maxaseel.mybudgetpro.test.screenshots

import androidx.test.filters.LargeTest
import org.junit.Test
import com.maxaseel.mybudgetpro.testutils.TestMain
import com.maxaseel.mybudgetpro.testutils.getBooleanInstrumentationArgument
import com.maxaseel.mybudgetpro.testutils.getInstrumentationArgument

/**
 * When not run from ScreenGrab, it runs with device locale
 */
@LargeTest
class ScreenGrabTest : TestMain(null) {

    override val shouldTakeScreenShot = getBooleanInstrumentationArgument("screenshots")

    @Test
    fun mkScreenshots() {
        val scenario = getInstrumentationArgument("scenario", "1")
        runScenario(scenario)
    }
}
