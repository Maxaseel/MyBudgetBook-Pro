package com.maxaseel.mybudgetpro.activity

import android.app.Activity
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.dialog.DialogUtils
import com.maxaseel.mybudgetpro.fragment.preferences.PreferencesProtectionFragment
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.Utils
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class SecuritySettingsBackTest : BaseTestWithRepository() {
    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(application)
        prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, false)
        prefHandler.putBoolean(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN, false)
        prefHandler.putString(PrefKey.SET_PASSWORD, Utils.md5("1234"))
        prefHandler.putString(PrefKey.SECURITY_QUESTION, "")
        application.unlock()
    }

    @After fun tearDown() {
        prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, false)
        prefHandler.putBoolean(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN, false)
        prefHandler.putString(PrefKey.SECURITY_QUESTION, "")
        application.unlock()
    }

    private fun openSecurity(activity: PreferenceActivity) {
        val twoPane = activity.twoPanePreference
        val header = twoPane.headerFragment
        val pref = header.preferenceScreen.findPreference<Preference>(prefHandler.getKey(PrefKey.CATEGORY_SECURITY))!!
        twoPane.onPreferenceStartFragment(header, pref)
    }

    private fun passwordDialog() = ShadowDialog.getLatestDialog() as AlertDialog

    private fun enter(dialog: AlertDialog, value: String) {
        dialog.findViewById<EditText>(R.id.password)!!.setText(value)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
    }

    private fun requestAppUnlock(activity: PreferenceActivity) {
        val method = BaseActivity::class.java.getDeclaredMethod(
            "confirmCredentials", Int::class.javaPrimitiveType,
            DialogUtils.PasswordDialogUnlockedCallback::class.java,
            Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType
        )
        method.isAccessible = true
        method.invoke(activity, CONFIRM_DEVICE_CREDENTIALS_UNLOCK_REQUEST, null, true, true)
    }

    private fun deliverDeviceResult(activity: PreferenceActivity, result: Int) {
        val method = PreferenceActivity::class.java.getDeclaredMethod(
            "onActivityResult", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Intent::class.java
        )
        method.isAccessible = true
        method.invoke(activity, CONFIRM_DEVICE_CREDENTIALS_MANAGE_PROTECTION_SETTINGS_REQUEST, result, null)
    }

    @Test fun backCancelsSettingsAuthenticationWithoutLeavingTheApp() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, true)
                openSecurity(activity)
                val dialog = passwordDialog()
                dialog.findViewById<EditText>(R.id.password)!!.setText("partial")
                dialog.onBackPressed()
                shadowOf(Looper.getMainLooper()).idle()
                assertThat(dialog.isShowing).isFalse()
                assertThat(shadowOf(activity).isTaskMovedToBack).isFalse()
                assertThat(activity.isFinishing).isFalse()
                assertThat(application.isLocked).isFalse()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNull()
                assertThat(prefHandler.getBoolean(PrefKey.PROTECTION_LEGACY, false)).isTrue()

                openSecurity(activity)
                val next = passwordDialog()
                assertThat(next.findViewById<EditText>(R.id.password)!!.text.toString()).isEmpty()
                next.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertThat(next.isShowing).isFalse()
                assertThat(shadowOf(activity).isTaskMovedToBack).isFalse()
            }
        }
    }

    @Test fun wrongPasswordStaysOutsideSecuritySettingsAndCorrectPasswordOpensThem() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, true)
                openSecurity(activity)
                val dialog = passwordDialog()
                enter(dialog, "incorrect")
                assertThat(dialog.isShowing).isTrue()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNull()
                enter(dialog, "1234")
                activity.twoPanePreference.childFragmentManager.executePendingTransactions()
                assertThat(dialog.isShowing).isFalse()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNotNull()
                assertThat(prefHandler.getBoolean(PrefKey.PROTECTION_LEGACY, false)).isTrue()
            }
        }
    }

    @Test fun appLockReplacesSettingsPromptAndStillMovesTaskBackOnCancel() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, true)
                openSecurity(activity)
                val settingsDialog = passwordDialog()
                requestAppUnlock(activity)
                val lockDialog = passwordDialog()
                assertThat(settingsDialog.isShowing).isFalse()
                assertThat(lockDialog).isNotSameInstanceAs(settingsDialog)
                assertThat(application.isLocked).isTrue()
                assertThat(activity.findViewById<View>(android.R.id.content).visibility).isEqualTo(View.GONE)
                enter(lockDialog, "incorrect")
                assertThat(lockDialog.isShowing).isTrue()
                assertThat(application.isLocked).isTrue()
                lockDialog.onBackPressed()
                shadowOf(Looper.getMainLooper()).idle()
                assertThat(shadowOf(activity).isTaskMovedToBack).isTrue()
                assertThat(application.isLocked).isTrue()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNull()
            }
        }
    }

    @Test fun lockedAppCannotReplaceTheUnlockPromptWithSettingsConfirmation() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, true)
                requestAppUnlock(activity)
                val dialog = passwordDialog()
                openSecurity(activity)
                assertThat(passwordDialog()).isSameInstanceAs(dialog)
                assertThat(dialog.isShowing).isTrue()
                assertThat(application.isLocked).isTrue()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNull()
                enter(dialog, "1234")
                assertThat(application.isLocked).isFalse()
                assertThat(activity.findViewById<View>(android.R.id.content).visibility).isEqualTo(View.VISIBLE)
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNull()
            }
        }
    }

    @Test fun securityAnswerStillRecoversTheAppUnlockDialog() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                prefHandler.putString(PrefKey.SECURITY_QUESTION, "Question")
                prefHandler.putString(PrefKey.SECURITY_ANSWER, Utils.md5("answer"))
                prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, true)
                requestAppUnlock(activity)
                val dialog = passwordDialog()
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
                enter(dialog, "answer")
                assertThat(dialog.isShowing).isFalse()
                assertThat(application.isLocked).isFalse()
                assertThat(prefHandler.getBoolean(PrefKey.PROTECTION_LEGACY, false)).isFalse()
            }
        }
    }

    @Test fun cancelledDeviceCredentialDoesNotOpenSettingsOrUnlockApp() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                application.lock()
                deliverDeviceResult(activity, Activity.RESULT_CANCELED)
                shadowOf(Looper.getMainLooper()).idle()
                assertThat(application.isLocked).isTrue()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNull()
            }
        }
    }

    @Test fun successfulDeviceCredentialOpensSecuritySettings() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                prefHandler.putBoolean(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN, true)
                deliverDeviceResult(activity, Activity.RESULT_OK)
                activity.twoPanePreference.childFragmentManager.executePendingTransactions()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNotNull()
                assertThat(application.isLocked).isFalse()
            }
        }
    }
}
