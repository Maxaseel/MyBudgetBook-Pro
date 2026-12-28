package com.maxaseel.mybudgetpro.fragment.preferences

import android.app.KeyguardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import androidx.annotation.Keep
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.distrib.DistributionHelper

@Keep
class PreferencesProtectionFragment : BasePreferenceFragment() {

    override val preferencesResId = R.xml.preferences_protection

    override fun setPreferencesFromResource(preferencesResId: Int, key: String?) {
        super.setPreferencesFromResource(preferencesResId, key)
        preferenceScreen.title = protectionTitle
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        setProtectionDependentsState()
        updateDelaySummary()

        requirePreference<Preference>(
            PrefKey.PROTECTION_DEVICE_LOCK_SCREEN
        ).onPreferenceChangeListener =
            Preference.OnPreferenceChangeListener { _, newValue ->
                !(newValue as Boolean) || if (!(
                        requireContext().getSystemService(
                            Context.KEYGUARD_SERVICE
                        ) as KeyguardManager
                        ).isKeyguardSecure
                ) {
                    preferenceActivity.showDeviceLockScreenWarning()
                    false
                } else if (prefHandler.getBoolean(PrefKey.PROTECTION_LEGACY, false)) {
                    showOnlyOneProtectionWarning(true)
                    false
                } else {
                    true
                }
            }

        requirePreference<Preference>(PrefKey.BIOMETRIC_UNLOCK).onPreferenceChangeListener =
            Preference.OnPreferenceChangeListener { _, newValue ->
                if (newValue as Boolean && BiometricManager.from(requireContext()).canAuthenticate(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG
                    ) != BiometricManager.BIOMETRIC_SUCCESS
                ) {
                    preferenceActivity.showDismissibleSnackBar(R.string.security_biometric_unavailable)
                    false
                } else {
                    if (!newValue) prefHandler.putBoolean(PrefKey.BIOMETRIC_UNLOCK_FIRST, false)
                    true
                }
            }

        requirePreference<Preference>(PrefKey.CRASHREPORT_ENABLED).summary =
            Utils.getTextWithAppName(
                context,
                R.string.crash_reports_user_info
            )

        requirePreference<PreferenceCategory>(PrefKey.CATEGORY_PRIVACY).isVisible =
            DistributionHelper.distribution.supportsTrackingAndCrashReporting

        with(requirePreference<PreferenceCategory>(PrefKey.CATEGORY_ADS)) {
            if (adHandlerFactory.isAdDisabled) {
                isVisible = false
            } else {
                lifecycleScope.launch {
                    requirePreference<Preference>(PrefKey.PERSONALIZED_AD_CONSENT).isVisible =
                        adHandlerFactory.isPrivacyOptionsRequired(requireActivity())
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val encryptInfoPref = requirePreference<Preference>(PrefKey.ENCRYPT_DATABASE_INFO)
        val encryptDatabase = prefHandler.encryptDatabase
        encryptInfoPref.isVisible = encryptDatabase
        if (encryptDatabase) {
            viewModel.getDatabaseInfo()
                .observe(viewLifecycleOwner) { (sqliteVersion, cipherVersion) ->
                    if (cipherVersion != null) {
                        encryptInfoPref.setIcon(R.drawable.ic_lock)
                        encryptInfoPref.title = getString(R.string.database_is_encrypted)
                        encryptInfoPref.summary =
                            getString(R.string.database_info_format, sqliteVersion, cipherVersion)
                    } else {
                        val errorColor =
                            ContextCompat.getColor(requireContext(), R.color.colorErrorDialog)
                        encryptInfoPref.setIcon(R.drawable.ic_warning)
                        encryptInfoPref.title = SpannableString("Database is not encrypted").apply {
                            setSpan(
                                ForegroundColorSpan(errorColor),
                                0,
                                length,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }
                    }
                }
        }
    }

    private fun setProtectionDependentsState() {
        val isLegacy = prefHandler.getBoolean(PrefKey.PROTECTION_LEGACY, false)
        val isProtected =
            isLegacy || prefHandler.getBoolean(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN, false)

        setEnabled(PrefKey.SECURITY_QUESTION, isLegacy)
        setEnabled(PrefKey.BIOMETRIC_UNLOCK, isLegacy)
        setEnabled(PrefKey.AUTO_CONFIRM_PASSWORD, isLegacy && !prefHandler.getBoolean(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN, false))
        setEnabled(PrefKey.PROTECTION_DELAY_SECONDS, isProtected)
        setEnabled(PrefKey.PROTECTION_ENABLE_ACCOUNT_WIDGET, isProtected)
        setEnabled(PrefKey.PROTECTION_ENABLE_TEMPLATE_WIDGET, isProtected)
        setEnabled(PrefKey.PROTECTION_ENABLE_DATA_ENTRY_FROM_WIDGET, isProtected)
        setEnabled(PrefKey.PROTECTION_ENABLE_BUDGET_WIDGET, isProtected)

    }

    private fun delayLabel(seconds: Int): String = when {
        seconds == 1 -> getString(R.string.security_delay_one_second)
        seconds == 60 -> getString(R.string.security_delay_one_minute)
        seconds >= 60 && seconds % 60 == 0 -> getString(R.string.security_delay_minutes, seconds / 60)
        else -> getString(R.string.security_delay_seconds, seconds)
    }

    private fun updateDelaySummary() {
        val seconds = prefHandler.getInt(PrefKey.PROTECTION_DELAY_SECONDS, 15)
        requirePreference<Preference>(PrefKey.PROTECTION_DELAY_SECONDS).summary = delayLabel(seconds)
    }

    private fun selectDelay() {
        val current = prefHandler.getInt(PrefKey.PROTECTION_DELAY_SECONDS, 15)
        val options = (listOf(1, 30, 60, 180, 300, 600, 900) + current).distinct().sorted()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.pref_protection_delay_seconds_title)
            .setSingleChoiceItems(options.map(::delayLabel).toTypedArray(), options.indexOf(current)) { dialog, which ->
                prefHandler.putInt(PrefKey.PROTECTION_DELAY_SECONDS, options[which])
                updateDelaySummary()
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun setEnabled(prefKey: PrefKey, enabled: Boolean) {
        requirePreference<Preference>(prefKey).isEnabled = enabled
    }

    override fun onPreferenceTreeClick(preference: Preference) = when {
        super.onPreferenceTreeClick(preference) -> true

        matches(preference, PrefKey.PROTECTION_DELAY_SECONDS) -> {
            selectDelay()
            true
        }

        matches(preference, PrefKey.PERSONALIZED_AD_CONSENT) -> {
            preferenceActivity.checkGdprConsent(true)
            true
        }

        matches(preference, PrefKey.NO_ADS) -> {
            preferenceActivity.contribFeatureRequested(ContribFeature.AD_FREE)
            true
        }

        else -> false
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        when (key) {
            getKey(PrefKey.PROTECTION_LEGACY), getKey(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN) ->
                setProtectionDependentsState()
            getKey(PrefKey.PROTECTION_DELAY_SECONDS) -> updateDelaySummary()
        }
    }
}
