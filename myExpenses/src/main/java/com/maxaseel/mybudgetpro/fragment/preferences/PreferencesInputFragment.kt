package com.maxaseel.mybudgetpro.fragment.preferences

import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.TwoStatePreference
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.provider.KEY_IS_PORTFOLIO
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_NONE
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.util.INPUT_WATCH_TAG
import com.maxaseel.mybudgetpro.util.InputMediaFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Keep
class PreferencesInputFragment : BasePreferenceFragment() {
    override val preferencesResId = R.xml.preferences_input
    private val chooseFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching { InputMediaFolder.remember(requireContext(), it) }
                .onSuccess { showFolder() }
                .onFailure { preferenceActivity.showSnackBar(R.string.input_media_folder_error) }
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        requirePreference<ListPreference>(PrefKey.INPUT_FREQUENCY).apply {
            entries = arrayOf(getString(R.string.settings_completion_alphabet), getString(R.string.input_completion_frequency))
            entryValues = arrayOf("alphabet", "frequency")
        }
        requirePreference<Preference>(PrefKey.INPUT_MEDIA_FOLDER).setOnPreferenceClickListener {
            chooseFolder.launch(InputMediaFolder.uri(requireContext()))
            true
        }
        findPreference<Preference>("input_reset")?.setOnPreferenceClickListener {
            MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.input_reset_title)
                .setMessage(R.string.general_reset_prompt)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.general_reset_action) { _, _ -> resetInput() }.show()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        showFolder()
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val defaults = withContext(Dispatchers.IO) {
                val resolver = context.contentResolver
                fun options(uri: android.net.Uri, label: String, selection: String? = null,
                    args: Array<String>? = null): List<Pair<String, String>> =
                    resolver.query(uri, arrayOf(KEY_ROWID, label), selection, args, null)?.use { cursor ->
                        buildList { while (cursor.moveToNext()) add(cursor.getString(0) to cursor.getString(1)) }
                    }.orEmpty()
                mapOf(
                    PrefKey.DEFAULT_TRANSACTION_ACCOUNT to options(TransactionProvider.ACCOUNTS_URI, KEY_LABEL,
                        "$KEY_SEALED = 0 AND $KEY_IS_PORTFOLIO = $PORTFOLIO_NONE AND $KEY_PARENTID IS NULL"),
                    PrefKey.DEFAULT_TRANSACTION_METHOD to options(TransactionProvider.METHODS_URI, KEY_LABEL),
                    PrefKey.DEFAULT_TRANSACTION_PERSON to options(TransactionProvider.PAYEES_URI, KEY_PAYEE_NAME, "$KEY_PARENTID IS NULL"),
                    PrefKey.INPUT_GROUP_DEFAULT to options(TransactionProvider.TAGS_URI, KEY_LABEL, "$KEY_LABEL != ?", arrayOf(INPUT_WATCH_TAG))
                )
            }
            defaults.forEach { (key, items) ->
                val defaultLabel = if (key == PrefKey.DEFAULT_TRANSACTION_ACCOUNT || key == PrefKey.DEFAULT_TRANSACTION_METHOD)
                    R.string.input_automatic else R.string.settings_not_assigned
                requirePreference<ListPreference>(key).apply {
                    entries = (listOf(getString(defaultLabel)) + items.map { it.second }).toTypedArray()
                    entryValues = (listOf("") + items.map { it.first }).toTypedArray()
                }
            }
        }
    }

    private fun showFolder() {
        requirePreference<Preference>(PrefKey.INPUT_MEDIA_FOLDER).summary =
            InputMediaFolder.uri(requireContext())?.let { uri ->
                runCatching { DocumentFile.fromTreeUri(requireContext(), uri)?.name }.getOrNull()
            }
                ?: getString(R.string.input_media_folder_choose)
    }

    private fun resetInput() {
        listOf(PrefKey.INPUT_FREQUENCY to "alphabet", PrefKey.AUTO_FILL_ACCOUNT to "aggregate",
            PrefKey.DEFAULT_TRANSACTION_ACCOUNT to "", PrefKey.DEFAULT_TRANSACTION_METHOD to "",
            PrefKey.DEFAULT_TRANSACTION_PERSON to "", PrefKey.INPUT_GROUP_DEFAULT to "").forEach { (key, value) ->
            requirePreference<ListPreference>(key).value = value
        }
        listOf(PrefKey.INPUT_PAYMENT, PrefKey.INPUT_PERSON, PrefKey.INPUT_CLEARING, PrefKey.AUTO_FILL_AMOUNT,
            PrefKey.AUTO_FILL_CATEGORY, PrefKey.AUTO_FILL_COMMENT, PrefKey.AUTO_FILL_METHOD,
            PrefKey.AUTO_FILL_DEBT, PrefKey.AUTO_FILL_FOCUS).forEach { requirePreference<TwoStatePreference>(it).isChecked = true }
        listOf(PrefKey.AUTO_FILL_SWITCH, PrefKey.PERSON_AUTOCOMPLETE_CONTAINS, PrefKey.INPUT_GROUP,
            PrefKey.INPUT_WATCH, PrefKey.INPUT_CLEARED_DEFAULT, PrefKey.INPUT_CLEARED_BALANCE).forEach {
            requirePreference<TwoStatePreference>(it).isChecked = false
        }
        prefHandler.putString(PrefKey.INPUT_MEDIA_FOLDER, null)
        showFolder()
    }
}
