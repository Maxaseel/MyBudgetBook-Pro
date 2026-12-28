package com.maxaseel.mybudgetpro.fragment.preferences

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.CallSuper
import androidx.annotation.XmlRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreferenceDialogFragment2
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.recyclerview.widget.RecyclerView
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.Help
import com.maxaseel.mybudgetpro.activity.PreferenceActivity
import com.maxaseel.mybudgetpro.dialog.HelpDialogFragment
import com.maxaseel.mybudgetpro.feature.FeatureManager
import com.maxaseel.mybudgetpro.fragment.TwoPanePreference
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.preference.CalendarListPreferenceDialogFragmentCompat
import com.maxaseel.mybudgetpro.preference.FontSizeDialogFragmentCompat
import com.maxaseel.mybudgetpro.preference.FontSizeDialogPreference
import com.maxaseel.mybudgetpro.preference.HeaderPreference
import com.maxaseel.mybudgetpro.preference.LegacyPasswordPreferenceDialogFragmentCompat
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefHandler.Companion.AUTOMATIC_EXCHANGE_RATE_DOWNLOAD_PREF_KEY_PREFIX
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.preference.PreferenceDataStore
import com.maxaseel.mybudgetpro.preference.SecurityQuestionDialogFragmentCompat
import com.maxaseel.mybudgetpro.preference.YearStartDialogFragmentCompat
import com.maxaseel.mybudgetpro.preference.YearStartPreference
import com.maxaseel.mybudgetpro.util.ICurrencyFormatter
import com.maxaseel.mybudgetpro.util.PermissionHelper.PermissionGroup
import com.maxaseel.mybudgetpro.util.ads.AdHandlerFactory
import com.maxaseel.mybudgetpro.util.licence.LicenceHandler
import com.maxaseel.mybudgetpro.util.tracking.Tracker
import com.maxaseel.mybudgetpro.viewmodel.SettingsViewModel

abstract class BasePreferenceFragment :
    PreferenceFragmentCompat(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    @Inject
    lateinit var featureManager: FeatureManager

    @Inject
    lateinit var prefHandler: PrefHandler

    @Inject
    lateinit var dataStore: DataStore<Preferences>

    @Inject
    lateinit var settings: SharedPreferences

    @Inject
    lateinit var preferenceDataStore: PreferenceDataStore

    @Inject
    lateinit var licenceHandler: LicenceHandler

    @Inject
    lateinit var adHandlerFactory: AdHandlerFactory

    @Inject
    lateinit var currencyFormatter: ICurrencyFormatter

    @get:XmlRes
    abstract val preferencesResId: Int

    @CallSuper
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(preferencesResId, rootKey)
        headerPreference?.title = preferenceScreen.title
    }

    override fun onCreateRecyclerView(
        inflater: LayoutInflater,
        parent: ViewGroup,
        savedInstanceState: Bundle?
    ): RecyclerView = super.onCreateRecyclerView(inflater, parent, savedInstanceState).apply {
        clipToPadding = false
        ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            v.updatePadding(
                top = systemBars.top,
                bottom = systemBars.bottom
            )
            insets
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (parentFragment as? TwoPanePreference)?.consumeSearchTarget(this)
    }

    internal fun highlightAndScrollToPreference(key: String, query: String) {
        val preference = findPreference<Preference>(key)
        if (preference == null && (key.startsWith(PRICE_HISTORY_SEARCH_PREFIX) ||
                key.startsWith(AUTOMATIC_EXCHANGE_RATE_DOWNLOAD_PREF_KEY_PREFIX))) {
            viewLifecycleOwner.lifecycleScope.launch {
                repeat(30) {
                    delay(100)
                    if (findPreference<Preference>(key) != null) {
                        highlightAndScrollToPreference(key, query)
                        return@launch
                    }
                }
                preferenceActivity.showSnackBar(R.string.settings_search_unavailable)
            }
            return
        }
        if (preference == null || !preference.isVisible) {
            preferenceActivity.showSnackBar(R.string.settings_search_unavailable)
            return
        }
        var parent: PreferenceGroup? = preference.parent
        while (parent != null) {
            if (!parent.isVisible) {
                preferenceActivity.showSnackBar(R.string.settings_search_unavailable)
                return
            }
            if (parent.initialExpandedChildrenCount != Int.MAX_VALUE) {
                parent.initialExpandedChildrenCount = Int.MAX_VALUE
            }
            parent = parent.parent
        }
        fun highlighted(text: CharSequence): CharSequence? {
            val result = SettingsSearchIndex.highlight(requireContext(), text, query)
            return result.takeIf {
                it is Spanned && it.getSpans(0, it.length, BackgroundColorSpan::class.java).isNotEmpty()
            }
        }
        preference.title?.let(::highlighted)?.let {
            // Preference compares text without spans, so replace the value to refresh the row.
            preference.title = null
            preference.title = it
        }
        if (preference.summaryProvider == null) {
            preference.summary?.let(::highlighted)?.let {
                preference.summary = null
                preference.summary = it
            }
        }
        scrollToPreference(preference)
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        headerPreference?.isVisible =
            !preferenceActivity.twoPanePreference.slidingPaneLayout.isSlideable
    }

    val headerPreference: HeaderPreference?
        get() = preferenceScreen.getPreference(0) as? HeaderPreference

    val preferenceActivity get() = requireActivity() as PreferenceActivity

    val viewModel: SettingsViewModel by viewModels()

    val storeInDatabaseChangeListener =
        Preference.OnPreferenceChangeListener { preference, newValue ->
            preferenceActivity.showSnackBarIndefinite(R.string.saving)
            viewModel.storeSetting(preference.key, newValue.toString())
                .observe(this@BasePreferenceFragment) { result ->
                    preferenceActivity.dismissSnackBar()
                    if (result) {
                        onPreferenceStoredInDatabase(preference, newValue)
                    } else {
                        preferenceActivity.showSnackBar("ERROR")
                    }
                }
            true
        }

    open fun onPreferenceStoredInDatabase(preference: Preference, value: Any) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        with(injector) {
            inject(this@BasePreferenceFragment)
            inject(viewModel)
        }
        super.onCreate(savedInstanceState)
        prefHandler.preparePreferenceFragment(this)
    }

    override fun onResume() {
        super.onResume()
        settings.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onPause() {
        super.onPause()
        settings.unregisterOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {}

    override fun onDisplayPreferenceDialog(preference: Preference) {
        val key = preference.key
        if (matches(preference, PrefKey.AUTO_BACKUP_CLOUD)) {
            if ((preference as ListPreference).entries.size == 1) {
                preferenceActivity.showSnackBar(R.string.no_sync_backends)
                return
            }
        }
        val fragment = when {
            preference is YearStartPreference -> YearStartDialogFragmentCompat.newInstance(key)

            preference is FontSizeDialogPreference -> FontSizeDialogFragmentCompat.newInstance(key)

            matches(preference, PrefKey.MANAGE_APP_DIR_FILES) ->
                MultiSelectListPreferenceDialogFragment2.newInstance(key)

            matches(preference, PrefKey.PROTECTION_LEGACY) -> {
                if (prefHandler.getBoolean(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN, false)) {
                    showOnlyOneProtectionWarning(false)
                    return
                } else {
                    LegacyPasswordPreferenceDialogFragmentCompat.newInstance(key)
                }
            }

            matches(preference, PrefKey.PLANNER_CALENDAR_ID) -> {
                if (PermissionGroup.CALENDAR.hasPermission(requireContext())) {
                    CalendarListPreferenceDialogFragmentCompat.newInstance(key)
                } else {
                    preferenceActivity.requestCalendarPermission()
                    return
                }
            }

            matches(
                preference,
                PrefKey.SECURITY_QUESTION
            ) -> SecurityQuestionDialogFragmentCompat.newInstance(key)

            else -> null
        }

        if (fragment != null) {
            fragment.setTargetFragment(this, 0)
            fragment.show(
                parentFragmentManager,
                "android.support.v7.preference.PreferenceFragment.DIALOG"
            )
        } else {
            super.onDisplayPreferenceDialog(preference)
        }
    }

    protected fun showOnlyOneProtectionWarning(legacyProtectionByPasswordIsActive: Boolean) {
        val lockScreen = getString(R.string.pref_protection_device_lock_screen_title)
        val passWord = getString(R.string.pref_protection_password_title)
        val formatArgs: Array<String> = if (legacyProtectionByPasswordIsActive) {
            arrayOf(
                lockScreen,
                passWord
            )
        } else {
            arrayOf(passWord, lockScreen)
        }
        //noinspection StringFormatMatches
        preferenceActivity.showSnackBar(
            getString(
                R.string.pref_warning_only_one_protection,
                *formatArgs
            )
        )
    }

    fun <T : Preference> findPreference(prefKey: PrefKey): T? =
        findPreference(getKey(prefKey))

    fun <T : Preference> requirePreference(prefKey: PrefKey): T = findPreference(prefKey)
        ?: throw IllegalStateException("Preference not found")

    fun matches(preference: Preference, vararg prefKey: PrefKey) =
        preference.key?.let { prefHandler.matches(it, *prefKey) } == true

    fun getKey(prefKey: PrefKey) = prefHandler.getKey(prefKey)

    open val helpExtra: CharSequence? = null

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        trackPreferenceClick(preference)
        if (matches(preference, PrefKey.HELP)) {
            preference.summary?.takeIf { it.isNotEmpty() }?.also {
                preferenceActivity.startActionView(it.toString())
            } ?: run {
                startActivity(
                    Intent(requireContext(), Help::class.java).apply {
                        putExtra(HelpDialogFragment.KEY_CONTEXT, preferenceScreen.key)
                        putExtra(
                            HelpDialogFragment.KEY_TITLE,
                            preferenceScreen.title
                        )
                        putExtra(HelpDialogFragment.KEY_EXTRA, helpExtra)
                    }
                )
            }
            return true
        }
        return super.onPreferenceTreeClick(preference)
    }

    private fun trackPreferenceClick(preference: Preference) {
        val bundle = Bundle()
        bundle.putString(Tracker.EVENT_PARAM_ITEM_ID, preference.key)
        preferenceActivity.logEvent(Tracker.EVENT_PREFERENCE_CLICK, bundle)
    }

    fun handleContrib(prefKey: PrefKey, feature: ContribFeature, preference: Preference) =
        if (matches(preference, prefKey)) {
            preferenceActivity.contribFeatureRequested(feature)
            true
        } else {
            false
        }

    open fun showPreference(prefKey: String) {
        findPreference<Preference>(prefKey)?.let { onDisplayPreferenceDialog(it) }
    }

    val ioTitle: String
        get() = getString(R.string.pref_category_title_import) + " / " +
            getString(R.string.pref_category_title_export)

    val backupRestoreTitle: String
        get() = getString(R.string.menu_backup) + " / " + getString(R.string.pref_restore_title)

    val protectionTitle: String
        get() = getString(R.string.security_settings_title) + " / " +
            getString(R.string.privacy_header)
}
