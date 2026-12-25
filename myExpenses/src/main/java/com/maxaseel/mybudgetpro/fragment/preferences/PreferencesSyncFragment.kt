package com.maxaseel.mybudgetpro.fragment.preferences

import android.os.Bundle
import androidx.annotation.Keep
import androidx.preference.Preference
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.sync.BackendService
import com.maxaseel.mybudgetpro.util.TextUtils
import com.maxaseel.mybudgetpro.util.localizedQuote

@Keep
class PreferencesSyncFragment : BasePreferenceFragment() {

    override val preferencesResId = R.xml.preferences_sync

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)

        findPreference<Preference>("disclaimer")?.let {
            if (licenceHandler.hasAccessTo(ContribFeature.SYNCHRONIZATION)) {
                it.isVisible = false
            } else {
                it.summary = ContribFeature.SYNCHRONIZATION.fullInfo(requireContext())
            }
        }

        requirePreference<Preference>(PrefKey.MANAGE_SYNC_BACKENDS).summary = getString(
            R.string.pref_manage_sync_backends_summary,
            BackendService.allAvailable(requireContext()).joinToString { it.label }
        )

        requirePreference<Preference>(PrefKey.SYNC_NOTIFICATION).onPreferenceChangeListener =
            storeInDatabaseChangeListener

        requirePreference<Preference>(PrefKey.SYNC_WIFI_ONLY).onPreferenceChangeListener =
            storeInDatabaseChangeListener

        requirePreference<Preference>(PrefKey.SYNC_NOW_ALL).summary =
            getString(
                R.string.pref_sync_now_all_summary,
                preferenceActivity.localizedQuote(getString(R.string.menu_sync_now))
            )
        requirePreference<Preference>(PrefKey.SYNC_FREQUCENCY).summary =
            TextUtils.concatResStrings(
                requireContext(),
                R.string.pref_sync_frequency_summary,
                R.string.pref_sync_frequency_summary_0
            )
    }
}
