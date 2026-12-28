package com.maxaseel.mybudgetpro.preference

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ScreenshotProtectionTest {
    private lateinit var preferences: PrefHandlerImpl

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = app.getSharedPreferences("screenshot_protection_test", Context.MODE_PRIVATE)
        store.edit().clear().commit()
        preferences = PrefHandlerImpl(app, store)
    }

    @Test
    fun biometricRequiresAnEnabledAppPassword() {
        preferences.putBoolean(PrefKey.BIOMETRIC_UNLOCK, true)
        assertThat(preferences.isBiometricUnlockEnabled).isFalse()
        preferences.putBoolean(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN, true)
        assertThat(preferences.isBiometricUnlockEnabled).isFalse()
        preferences.putBoolean(PrefKey.PROTECTION_LEGACY, true)
        assertThat(preferences.isBiometricUnlockEnabled).isTrue()
        preferences.putBoolean(PrefKey.PROTECTION_LEGACY, false)
        assertThat(preferences.isBiometricUnlockEnabled).isFalse()
    }

    @Test
    fun independentSettingBlocksUnprotectedWindow() {
        assertThat(preferences.shouldSecureWindow).isFalse()
        preferences.putBoolean(PrefKey.BLOCK_SCREENSHOTS, true)
        assertThat(preferences.shouldSecureWindow).isTrue()
        preferences.putBoolean(PrefKey.BLOCK_SCREENSHOTS, false)
        assertThat(preferences.shouldSecureWindow).isFalse()
    }

    @Test
    fun appLockDoesNotImplicitlyBlockScreenshots() {
        for (lock in listOf(PrefKey.PROTECTION_LEGACY, PrefKey.PROTECTION_DEVICE_LOCK_SCREEN)) {
            preferences.putBoolean(lock, true)
            assertThat(preferences.isProtected).isTrue()
            assertThat(preferences.shouldSecureWindow).isFalse()
            preferences.putBoolean(PrefKey.BLOCK_SCREENSHOTS, true)
            assertThat(preferences.shouldSecureWindow).isTrue()
            preferences.putBoolean(lock, false)
            assertThat(preferences.shouldSecureWindow).isTrue()
            preferences.putBoolean(PrefKey.BLOCK_SCREENSHOTS, false)
        }
    }
}
