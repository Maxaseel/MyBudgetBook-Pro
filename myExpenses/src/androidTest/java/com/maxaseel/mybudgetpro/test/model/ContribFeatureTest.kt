package com.maxaseel.mybudgetpro.test.model

import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import org.junit.Test
import com.maxaseel.mybudgetpro.TestApp
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.testutils.MockLicenceHandler
import com.maxaseel.mybudgetpro.util.licence.LicenceHandler

class ContribFeatureTest {

    @Test
    fun testRecordUsage() {
        val feature = ContribFeature.DISTRIBUTION
        val application =
            InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as TestApp
        val licenceHandler = application.licenceHandler as MockLicenceHandler
        assertThat(licenceHandler.usagesLeft(feature)).isTrue()
        application.advanceClock(Duration.ofDays(LicenceHandler.TRIAL_DURATION_DAYS))
        assertThat(licenceHandler.usagesLeft(feature)).isTrue()
        licenceHandler.recordUsage(feature)
        assertThat(licenceHandler.usagesLeft(feature)).isTrue()
        application.advanceClock(Duration.ofDays(LicenceHandler.TRIAL_DURATION_DAYS))
        assertThat(licenceHandler.usagesLeft(feature)).isFalse()
    }
}
