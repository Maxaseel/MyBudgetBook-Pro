package com.maxaseel.mybudgetpro.activity

import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDialog
import androidx.biometric.BiometricPrompt
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.Utils
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.robolectric.Robolectric
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class BiometricUnlockTest : BaseTestWithRepository() {

    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(application)
        resetProtection()
        prefHandler.putString(PrefKey.SET_PASSWORD, Utils.md5("1234"))
    }

    @After fun tearDown() {
        resetProtection()
    }

    private fun resetProtection() {
        listOf(
            PrefKey.PROTECTION_LEGACY, PrefKey.PROTECTION_DEVICE_LOCK_SCREEN,
            PrefKey.BIOMETRIC_UNLOCK, PrefKey.BIOMETRIC_UNLOCK_FIRST,
            PrefKey.AUTO_CONFIRM_PASSWORD, PrefKey.SECURITY_QUESTION, PrefKey.SECURITY_ANSWER
        ).forEach { prefHandler.remove(it) }
        application.unlock()
    }

    @Test fun onlyCorrectPasswordSavesOptInAndNextLockStartsBiometricsWithoutPasswordForm() {
        withUnlockActivity { activity ->
            activity.requestUnlock()
            val password = latestDialog()
            val window = password.window!!
            assertThat(window.attributes.width).isEqualTo(WindowManager.LayoutParams.MATCH_PARENT)
            assertThat(window.attributes.height).isEqualTo(WindowManager.LayoutParams.MATCH_PARENT)
            password.findViewById<CheckBox>(R.id.biometric_future)!!.isChecked = true
            assertThat(password.findViewById<View>(R.id.biometric_unlock)!!.visibility).isEqualTo(View.GONE)

            enter(password, "1111")
            assertThat(application.isLocked).isTrue()
            assertThat(prefersBiometric()).isFalse()
            enter(password, "1234")
            assertThat(application.isLocked).isFalse()
            assertThat(prefersBiometric()).isTrue()

            activity.requestUnlock()
            assertThat(application.isLocked).isTrue()
            assertThat(password.isShowing).isFalse()
            assertThat(activity.attempts).hasSize(1)
            activity.attempts.single().onAuthenticationSucceeded(
                mock(BiometricPrompt.AuthenticationResult::class.java)
            )
            assertThat(application.isLocked).isFalse()
        }
    }

    @Test fun nativeCancellationShowsPasswordRecoveryAndRetryWithoutChangingOptIn() {
        withUnlockActivity { activity ->
            prefHandler.putBoolean(PrefKey.BIOMETRIC_UNLOCK_FIRST, true)
            prefHandler.putString(PrefKey.SECURITY_QUESTION, "Recovery question")
            activity.requestUnlock()
            val first = activity.attempts.single()
            first.onAuthenticationError(BiometricPrompt.ERROR_USER_CANCELED, "Canceled")

            val fallback = latestDialog()
            assertThat(fallback.isShowing).isTrue()
            assertThat(prefersBiometric()).isTrue()
            assertThat(application.isLocked).isTrue()
            fallback.findViewById<View>(R.id.unlock_forgot_password)!!.performClick()
            assertThat(fallback.findViewById<CheckBox>(R.id.biometric_future)!!.visibility).isEqualTo(View.GONE)
            fallback.findViewById<View>(R.id.unlock_forgot_password)!!.performClick()

            val retry = fallback.findViewById<View>(R.id.biometric_unlock)!!
            assertThat(retry.visibility).isEqualTo(View.VISIBLE)
            retry.performClick()
            assertThat(activity.attempts).hasSize(2)
            assertThat(fallback.isShowing).isFalse()
            // A late result from the canceled attempt cannot unlock the second attempt.
            first.onAuthenticationSucceeded(mock(BiometricPrompt.AuthenticationResult::class.java))
            assertThat(application.isLocked).isTrue()
            activity.attempts.last().onAuthenticationError(BiometricPrompt.ERROR_NEGATIVE_BUTTON, "Password")
            val secondFallback = latestDialog()
            secondFallback.findViewById<CheckBox>(R.id.biometric_future)!!.isChecked = false
            enter(secondFallback, "1234")
            assertThat(application.isLocked).isFalse()
            assertThat(prefersBiometric()).isFalse()
        }
    }

    @Test fun unavailableBiometricsKeepsPasswordUnlockAvailable() {
        withUnlockActivity { activity ->
            prefHandler.putBoolean(PrefKey.BIOMETRIC_UNLOCK_FIRST, true)
            activity.biometricAvailable = false
            activity.requestUnlock()
            assertThat(activity.attempts).isEmpty()
            val password = latestDialog()
            assertThat(password.isShowing).isTrue()
            assertThat(password.findViewById<View>(R.id.biometric_future)).isNull()
            password.findViewById<EditText>(R.id.password)!!.setText("1234")
            (password as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            assertThat(application.isLocked).isFalse()
        }
    }

    private fun prefersBiometric() = prefHandler.getBoolean(PrefKey.BIOMETRIC_UNLOCK_FIRST, false)

    private fun latestDialog() = ShadowDialog.getLatestDialog() as AppCompatDialog

    private fun enter(dialog: AppCompatDialog, password: String) {
        dialog.findViewById<EditText>(R.id.password)!!.setText(password)
        dialog.findViewById<View>(R.id.unlock_confirm)!!.performClick()
    }

    private fun withUnlockActivity(test: (TestActivity) -> Unit) {
        Robolectric.buildActivity(TestActivity::class.java).setup().use { controller ->
            prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, true)
            prefHandler.putBoolean(PrefKey.BIOMETRIC_UNLOCK, true)
            test(controller.get())
        }
    }

    class TestActivity : BaseActivity() {
        var biometricAvailable = true
        val attempts = mutableListOf<BiometricPrompt.AuthenticationCallback>()
        override fun onCurrencySelectionChanged(currencyUnit: CurrencyUnit) = Unit

        override fun onCreate(savedInstanceState: Bundle?) {
            setTheme(R.style.MyTheme)
            super.onCreate(savedInstanceState)
        }

        fun requestUnlock() = confirmCredentials(CONFIRM_DEVICE_CREDENTIALS_UNLOCK_REQUEST)

        override fun canUseBiometricUnlock() = biometricAvailable && prefHandler.isBiometricUnlockEnabled

        override fun startBiometricAuthentication(callback: BiometricPrompt.AuthenticationCallback) {
            attempts += callback
        }
    }
}
