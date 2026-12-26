package com.maxaseel.mybudgetpro.fragment.preferences

import android.os.Bundle
import androidx.annotation.Keep
import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.provider.KEY_IS_PORTFOLIO
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_NONE
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Keep
class GeneralPreferenceFragment : BasePreferenceFragment() {
    override val preferencesResId = R.xml.preferences_general

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            val context = requireContext().applicationContext
            val choices = withContext(Dispatchers.IO) {
                fun query(uri: android.net.Uri, label: String, selection: String? = null): List<Pair<String, String>> =
                    context.contentResolver.query(uri, arrayOf(KEY_ROWID, label), selection, null, null)?.use { cursor ->
                        buildList {
                            while (cursor.moveToNext()) add(cursor.getString(0) to cursor.getString(1))
                        }
                    }.orEmpty()
                listOf(
                    query(TransactionProvider.ACCOUNTS_URI, KEY_LABEL,
                        "$KEY_SEALED = 0 AND $KEY_IS_PORTFOLIO = $PORTFOLIO_NONE AND $KEY_PARENTID IS NULL"),
                    query(TransactionProvider.METHODS_URI, KEY_LABEL),
                    query(TransactionProvider.PAYEES_URI, KEY_PAYEE_NAME, "$KEY_PARENTID IS NULL")
                )
            }
            if (!isAdded) return@launch
            listOf("general_default_account", "general_default_method", "general_default_person")
                .zip(choices).forEach { (key, items) ->
                    findPreference<ListPreference>(key)?.apply {
                        entries = (listOf(getString(R.string.settings_not_assigned)) + items.map { it.second }).toTypedArray()
                        entryValues = (listOf("") + items.map { it.first }).toTypedArray()
                    }
                }
        }
    }
}
