package com.maxaseel.mybudgetpro.fragment.preferences

import android.content.ActivityNotFoundException
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.res.ResourcesCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.MultiSelectListPreference
import androidx.preference.MultiSelectListPreferenceDialogFragment2
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroupAdapter
import androidx.preference.PreferenceScreen
import androidx.preference.PreferenceViewHolder
import com.evernote.android.state.State
import com.evernote.android.state.StateSaver
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.DesignActivity
import com.maxaseel.mybudgetpro.dialog.ConfirmationDialogFragment
import com.maxaseel.mybudgetpro.dialog.MoreInfoDialogFragment
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.preference.PopupMenuPreference
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.preference.PrefHandler.Companion.AUTOMATIC_EXCHANGE_RATE_DOWNLOAD_PREF_KEY_PREFIX
import com.maxaseel.mybudgetpro.util.AppDirHelper
import com.maxaseel.mybudgetpro.viewmodel.SettingsViewModel
import com.maxaseel.mybudgetpro.viewmodel.CurrencyViewModel
import kotlinx.coroutines.launch

class MainPreferenceFragment :
    BasePreferenceFragment(),
    MultiSelectListPreferenceDialogFragment2.OnClickListener {

    lateinit var adapter: PreferenceGroupAdapter
    private var searchQuery = ""
    private var searchInput: EditText? = null
    private lateinit var searchEntries: List<SettingsSearchEntry>
    private lateinit var baseSearchEntries: List<SettingsSearchEntry>
    private val searchCurrencies: CurrencyViewModel by viewModels()
    private lateinit var results: PreferenceCategory
    private var hiddenPreferences: MutableMap<Preference, Boolean>? = null

    var isSlideable: Boolean = true
        set(value) {
            field = value
            val preferenceAdapterPosition = highlightedKey?.let {
                adapter.getPreferenceAdapterPosition(
                    it
                )
            }
            if (!value) {
                view?.setBackgroundColor(
                    ResourcesCompat.getColor(
                        resources,
                        R.color.settings_two_pane_background_color,
                        null
                    )
                )

                if (preferenceAdapterPosition != null && preferenceAdapterPosition >= 0) {
                    adapter.notifyItemChanged(preferenceAdapterPosition)
                }
            }
        }

    @State
    var highlightedKey: String? = null

    fun onLoadPreference(key: String) {
        val oldPosition = highlightedKey?.let { adapter.getPreferenceAdapterPosition(it) }
        val newPosition = adapter.getPreferenceAdapterPosition(key)
        highlightedKey = key
        if (oldPosition != null && oldPosition >= 0) {
            adapter.notifyItemChanged(oldPosition)
        }
        if (newPosition >= 0) adapter.notifyItemChanged(newPosition)
    }

    override fun overrideTheme() = R.style.MyPreferenceHeaderTheme

    override fun onCreate(savedInstanceState: Bundle?) {
        searchQuery = savedInstanceState?.getString(SEARCH_QUERY).orEmpty()
        super.onCreate(savedInstanceState)
        injector.inject(searchCurrencies)
        savedInstanceState?.let {
            StateSaver.restoreInstanceState(this, it)
        }
        viewModel.appDirInfo.observe(this) { result ->
            val pref = requirePreference<Preference>(PrefKey.APP_DIR)
            result.onSuccess { appDirInfo ->
                pref.summary = if (appDirInfo.isWriteable) {
                    appDirInfo.displayName
                } else {
                    getString(R.string.app_dir_not_accessible, appDirInfo.documentFile.uri)
                }
            }.onFailure {
                pref.setSummary(R.string.io_error_appdir_null)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadAppDirInfo()
        viewModel.loadAppData()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                searchCurrencies.usedCurrencies.collect { pairs ->
                    val section = preferenceScreen.findPreference<Preference>("data")?.title?.toString().orEmpty()
                    val home = searchCurrencies.currencyContext.homeCurrencyString
                    val dynamic = pairs.map { (commodity, base) ->
                        val title = if (base.code == home) commodity.description else "${commodity.description} (${base.code})"
                        SettingsSearchEntry("data", priceHistoryPreferenceKey(commodity.code, base.code), title,
                            section, getString(R.string.price_history))
                    }.distinctBy { it.preferenceKey }
                    searchEntries = baseSearchEntries + dynamic
                    if (searchQuery.isNotBlank()) updateSearchResults(searchQuery)
                }
            }
        }
    }

    override fun onDestroyView() {
        searchInput = null
        super.onDestroyView()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(SEARCH_QUERY, searchQuery)
        super.onSaveInstanceState(outState)
        StateSaver.saveInstanceState(this, outState)
    }

    override val preferencesResId = R.xml.preference_headers

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        requirePreference<Preference>(PrefKey.CATEGORY_IO).title = ioTitle
        requirePreference<Preference>(PrefKey.CATEGORY_BACKUP_RESTORE).title = backupRestoreTitle
        requirePreference<Preference>(PrefKey.CATEGORY_SECURITY).title = protectionTitle
        baseSearchEntries = SettingsSearchIndex.build(requireContext(), prefHandler, preferenceScreen)
        searchEntries = baseSearchEntries
        results = PreferenceCategory(requireContext()).apply {
            key = "settings_search_results"
            setTitle(R.string.settings_search_results)
            order = 1
            isVisible = false
        }
        preferenceScreen.addPreference(results)
        if (searchQuery.isNotBlank()) updateSearchResults(searchQuery)
        viewModel.appData.observe(this) { fileInfos ->
            with(requirePreference<MultiSelectListPreference>(PrefKey.MANAGE_APP_DIR_FILES)) {
                if (fileInfos.isEmpty()) {
                    isVisible = false
                } else {
                    isVisible = true
                    entries = fileInfos.map { it.format(requireContext()) }.toTypedArray()
                    entryValues = fileInfos.map { it.name }.toTypedArray()
                }
                hiddenPreferences?.let {
                    it[this] = isVisible
                    isVisible = false
                    if (searchQuery.isNotBlank()) updateSearchResults(searchQuery)
                }
            }
        }

        loadAppDirSummary()
    }

    // MultiSelectListPreferenceDialogFragmentWithNeutralAction
    override fun onClick(preference: String, values: Set<String>, which: Int) {
        if (values.isNotEmpty() && preference == prefHandler.getKey(PrefKey.MANAGE_APP_DIR_FILES)) {
            if (which == DialogInterface.BUTTON_NEGATIVE) {
                ConfirmationDialogFragment.newInstance(
                    Bundle().apply {
                        putStringArray(
                            PreferencesBackupRestoreFragment.KEY_CHECKED_FILES,
                            values.toTypedArray()
                        )
                        putString(
                            ConfirmationDialogFragment.KEY_MESSAGE,
                            resources.getQuantityString(
                                R.plurals.delete_files_confirmation_message,
                                values.size,
                                values.size
                            )
                        )
                        putInt(
                            ConfirmationDialogFragment.KEY_COMMAND_POSITIVE,
                            R.id.DELETE_FILES_COMMAND
                        )
                        putInt(
                            ConfirmationDialogFragment.KEY_POSITIVE_BUTTON_LABEL,
                            R.string.menu_delete
                        )
                    }
                )
                    .show(parentFragmentManager, "CONFIRM_DELETE")
            } else if (which == DialogInterface.BUTTON_POSITIVE) {
                val appDir = viewModel.appDirInfo.value?.getOrThrow()!!
                startActivity(
                    Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = "text/plain"
                        val arrayList = ArrayList(
                            values.mapNotNull { file ->
                                appDir.documentFile.findFile(file)?.uri?.let {
                                    AppDirHelper.ensureContentUri(it, requireContext())
                                }
                            }
                        )
                        putParcelableArrayListExtra(
                            Intent.EXTRA_STREAM,
                            arrayList
                        )
                        flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                    }
                )
            }
        }
    }

    override fun onCreateAdapter(preferenceScreen: PreferenceScreen) =
        object : PreferenceGroupAdapter(preferenceScreen) {

            override fun onBindViewHolder(holder: PreferenceViewHolder, position: Int) {
                super.onBindViewHolder(holder, position)
                if (getItem(position)?.key == SEARCH_KEY) {
                    val input = holder.itemView.findViewById<EditText>(R.id.settings_search_input)
                    searchInput = input
                    (input.getTag(R.id.settings_search_input) as? TextWatcher)?.let(input::removeTextChangedListener)
                    if (input.text.toString() != searchQuery) {
                        input.setText(searchQuery)
                        input.setSelection(input.length())
                    }
                    input.setTag(R.id.settings_search_input, input.doAfterTextChanged {
                        updateSearchResults(it?.toString().orEmpty())
                    })
                }
                if (!isSlideable && getItem(position)?.key == highlightedKey) {
                    holder.itemView.setBackgroundColor(
                        ResourcesCompat.getColor(resources, R.color.activatedBackground, null)
                    )
                }
            }
        }.also {
            adapter = it
        }

    private fun updateSearchResults(query: String) {
        searchQuery = query
        if (!::results.isInitialized || !::searchEntries.isInitialized) return
        val active = query.isNotBlank()
        if (active && hiddenPreferences == null) {
            hiddenPreferences = (0 until preferenceScreen.preferenceCount)
                .map { preferenceScreen.getPreference(it) }
                .filter { it.key != SEARCH_KEY && it !== results }
                .associateWith { it.isVisible }.toMutableMap()
        }
        if (!active) {
            hiddenPreferences?.forEach { (preference, visible) -> preference.isVisible = visible }
            hiddenPreferences = null
            results.isVisible = false
            results.removeAll()
            return
        }
        hiddenPreferences?.keys?.forEach { it.isVisible = false }
        results.removeAll()
        val matches = SettingsSearchIndex.filter(searchEntries + currentAutomaticCurrencyEntries(), query).filter { entry ->
            if (entry.preferenceKey != null || entry.designTarget != null) true else {
                val header = preferenceScreen.findPreference<Preference>(entry.headerKey)
                header != null && (hiddenPreferences?.get(header) ?: header.isVisible)
            }
        }
        if (matches.isEmpty()) {
            results.addPreference(Preference(requireContext()).apply {
                setTitle(R.string.settings_search_no_results)
                isSelectable = false
            })
        } else {
            matches.forEachIndexed { index, entry ->
                results.addPreference(Preference(requireContext()).apply {
                    key = "settings_search_result_$index"
                    title = SettingsSearchIndex.highlight(context, entry.title, query)
                    val detail = listOfNotNull(entry.section, entry.description?.takeIf { it != entry.title })
                        .joinToString(" · ")
                    summary = SettingsSearchIndex.highlight(context, detail, query)
                    setOnPreferenceClickListener {
                        openSearchResult(entry, query)
                        true
                    }
                })
            }
        }
        results.isVisible = true
    }

    private fun currentAutomaticCurrencyEntries(): List<SettingsSearchEntry> {
        if (highlightedKey != "data") return emptyList()
        val detail = preferenceActivity.twoPanePreference.getDetailFragment<PreferenceDataFragment>() ?: return emptyList()
        val currencies = detail.findPreference<PreferenceCategory>(prefHandler.getKey(PrefKey.CATEGORY_CURRENCIES))
            ?: return emptyList()
        val section = preferenceScreen.findPreference<Preference>("data")?.title?.toString().orEmpty()
        return (0 until currencies.preferenceCount).mapNotNull { index ->
            val preference = currencies.getPreference(index)
            val key = preference.key?.takeIf { it.startsWith(AUTOMATIC_EXCHANGE_RATE_DOWNLOAD_PREF_KEY_PREFIX) }
                ?: return@mapNotNull null
            val title = preference.title?.toString() ?: return@mapNotNull null
            if (!preference.isVisible || !currencies.isVisible) return@mapNotNull null
            SettingsSearchEntry("data", key, title, section, getString(R.string.enable_automatic_daily_exchange_rate_download))
        }
    }

    private fun openSearchResult(entry: SettingsSearchEntry, query: String) {
        if (entry.designTarget != null) {
            startActivity(Intent(requireContext(), DesignActivity::class.java).apply {
                putExtra(DesignActivity.SEARCH_TARGET, entry.designTarget)
                putExtra(DesignActivity.SEARCH_QUERY, query)
            })
            return
        }
        val preference = preferenceScreen.findPreference<Preference>(entry.headerKey)
        if (preference == null) {
            preferenceActivity.showSnackBar(R.string.settings_search_unavailable)
        } else if (preference.fragment == null) {
            searchInput?.setText("") ?: updateSearchResults("")
            highlightAndScrollToPreference(entry.headerKey, query)
        } else {
            preferenceActivity.twoPanePreference.openSearchResult(preference, entry.preferenceKey, query)
        }
    }

    companion object {
        private const val SEARCH_KEY = "settings_search"
        private const val SEARCH_QUERY = "settingsSearchQuery"
    }

    override fun onPreferenceTreeClick(preference: Preference) = when {
        matches(preference, PrefKey.MORE_INFO_DIALOG) -> {
            MoreInfoDialogFragment().show(parentFragmentManager, "MORE_INFO")
            true
        }

        matches(preference, PrefKey.APP_DIR) -> {
            val appDirInfo = viewModel.appDirInfo.value?.getOrNull()
            if (appDirInfo?.isDefault == false) {
                (preference as PopupMenuPreference).showPopupMenu(
                    listOf(
                        getString(R.string.checkbox_is_default),
                        getString(R.string.select)
                    )
                ) {
                    when (it.itemId) {
                        0 -> {
                            prefHandler.putString(PrefKey.APP_DIR, null)
                            loadAppDirSummary()
                            viewModel.loadAppData()
                            true
                        }

                        1 -> {
                            pickAppDir(appDirInfo)
                            true
                        }

                        else -> false
                    }
                }
            } else {
                pickAppDir(appDirInfo)
            }
            true
        }

        super.onPreferenceTreeClick(preference) -> true

        else -> false
    }

    private fun loadAppDirSummary() {
        viewModel.loadAppDirInfo()
    }

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        if (it != null) {
            requireContext().contentResolver.takePersistableUriPermission(
                it,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            prefHandler.putString(PrefKey.APP_DIR, it.toString())
            loadAppDirSummary()
        }
    }

    private fun pickAppDir(appDirInfo: SettingsViewModel.AppDirInfo?) {
        try {
            pickFolder.launch(appDirInfo?.documentFile?.uri)
        } catch (_: ActivityNotFoundException) {
            preferenceActivity.showSnackBar(
                "Could not open directory picker. This feature may not be supported on your device."
            )
        }
    }
}
