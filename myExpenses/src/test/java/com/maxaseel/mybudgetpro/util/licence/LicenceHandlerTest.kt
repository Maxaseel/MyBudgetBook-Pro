@file:Suppress("JUnitMalformedDeclaration")

package com.maxaseel.mybudgetpro.util.licence

import com.google.android.vending.licensing.PreferenceObfuscator
import com.google.common.truth.Truth.assertThat
import junitparams.JUnitParamsRunner
import junitparams.Parameters
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.util.CurrencyFormatter
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler

@RunWith(JUnitParamsRunner::class)
class LicenceHandlerTest {
    private lateinit var licenceHandler: LicenceHandler

    @Before
    fun setUp() {
        licenceHandler = createHandler(false)
    }

    private fun createHandler(featuresAreFree: Boolean) =
        LicenceHandler(
            Mockito.mock(MyApplication::class.java),
            Mockito.mock(PreferenceObfuscator::class.java),
            Mockito.mock(CrashHandler::class.java),
            Mockito.mock(PrefHandler::class.java),
            Mockito.mock(Repository::class.java),
            Mockito.mock(CurrencyFormatter::class.java),
            featuresAreFree = featuresAreFree
        )

    @Test
    fun freeEditionGrantsEveryFeatureWithoutGrantingALicence() {
        val handler = createHandler(true)
        assertThat(handler.hasAnyLicence).isFalse()
        assertThat(handler.isEnabledFor(LicenceStatus.PROFESSIONAL)).isFalse()
        ContribFeature.entries.forEach { feature ->
            assertThat(handler.hasAccessTo(feature)).isTrue()
            assertThat(handler.hasTrialAccessTo(feature)).isTrue()
        }
    }

    @Test
    @Parameters(
        "null, CONTRIB, false",
        "null, EXTENDED, false",
        "null, PROFESSIONAL, false",
        "CONTRIB, CONTRIB, true",
        "CONTRIB, EXTENDED, false",
        "CONTRIB, PROFESSIONAL, false",
        "EXTENDED, CONTRIB, true",
        "EXTENDED, EXTENDED, true",
        "EXTENDED, PROFESSIONAL, false",
        "PROFESSIONAL, CONTRIB, true",
        "PROFESSIONAL, EXTENDED, true",
        "PROFESSIONAL, PROFESSIONAL, true"
    )
    fun isEnabledFor(hasStatus: String, requestedStatus: String, expected: Boolean) {
        licenceHandler.licenceStatus = parse(hasStatus)
        assertThat(licenceHandler.isEnabledFor(LicenceStatus.valueOf(requestedStatus)))
            .isEqualTo(expected)
    }

    @Test
    @Parameters("null, true", "CONTRIB, true", "EXTENDED, true", "PROFESSIONAL, false")
    fun isUpgradeable(hasStatus: String, expected: Boolean) {
        licenceHandler.licenceStatus = parse(hasStatus)
        assertThat(licenceHandler.isUpgradeable).isEqualTo(expected)
    }

    @Test
    @Parameters(
        "de, true",
        "ch, true",
        "gb, true",
        "GB, true",
        "us, false"
    )
    fun getPaymentOptionsForCountry(country: String, includesInvoice: Boolean) {
        val options = licenceHandler.getPaymentOptions(Package.Contrib, country)
        if (includesInvoice) {
            assertThat(options).containsExactly(
                com.maxaseel.mybudgetpro.R.string.donate_button_paypal,
                com.maxaseel.mybudgetpro.R.string.donate_button_invoice
            ).inOrder()
        } else {
            assertThat(options).containsExactly(
                com.maxaseel.mybudgetpro.R.string.donate_button_paypal
            )
        }
    }

    private fun parse(licenceStatus: String?) = licenceStatus
        .takeIf { it != "null" }
        ?.let { LicenceStatus.valueOf(it) }
}
