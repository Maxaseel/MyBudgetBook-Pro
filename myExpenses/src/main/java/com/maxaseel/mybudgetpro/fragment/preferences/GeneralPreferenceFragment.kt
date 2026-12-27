package com.maxaseel.mybudgetpro.fragment.preferences

import android.os.Bundle
import androidx.annotation.Keep
import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import android.view.ViewGroup
import android.view.Gravity
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.maxaseel.mybudgetpro.compose.main.DashboardFooterAmount
import com.maxaseel.mybudgetpro.compose.main.DashboardPreferences
import com.maxaseel.mybudgetpro.compose.main.DashboardTab
import com.maxaseel.mybudgetpro.compose.main.dashboardTabChoices
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.Utils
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

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        updateStartChoices()
        requirePreference<Preference>(PrefKey.DASHBOARD_TABS).setOnPreferenceClickListener {
            configureTabs()
            true
        }
        listOf(PrefKey.DASHBOARD_FOOTER_LEFT, PrefKey.DASHBOARD_FOOTER_RIGHT).forEach { key ->
            requirePreference<ListPreference>(key).apply {
                val choices = DashboardFooterAmount.entries.filter {
                    key == PrefKey.DASHBOARD_FOOTER_RIGHT || it != DashboardFooterAmount.Empty
                }
                entries = choices.map { getString(it.label) }.toTypedArray()
                entryValues = choices.map { it.name }.toTypedArray()
            }
        }
        requirePreference<ListPreference>(PrefKey.GROUP_MONTH_STARTS).apply {
            entries = (1..31).map { Utils.toLocalizedString(it) }.toTypedArray()
            entryValues = (1..31).map(Int::toString).toTypedArray()
        }
        findPreference<Preference>("general_reset_settings")?.setOnPreferenceClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.general_reset_settings)
                .setMessage(R.string.general_reset_prompt)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.general_reset_action) { _, _ -> resetGeneral() }
                .show()
            true
        }
    }

    private fun updateStartChoices() {
        val display = DashboardPreferences.read(prefHandler)
        requirePreference<ListPreference>(PrefKey.DASHBOARD_START_TAB).apply {
            entries = display.tabs.map { getString(it.label) }.toTypedArray()
            entryValues = display.tabs.map { it.name }.toTypedArray()
            // Without an explicit choice, respect the existing startup setting.
            isPersistent = false
            value = display.start.name
            setOnPreferenceChangeListener { _, selected ->
                prefHandler.putString(PrefKey.DASHBOARD_START_TAB, selected as String)
                true
            }
        }
    }

    private fun resetGeneral() {
        prefHandler.putString(PrefKey.DASHBOARD_TABS, null)
        prefHandler.putString(PrefKey.DASHBOARD_START_TAB, null)
        prefHandler.putBoolean(PrefKey.DASHBOARD_TAB_ICONS, true)
        requirePreference<SwitchPreferenceCompat>(PrefKey.DASHBOARD_SCROLL_TOOLBAR).isChecked = false
        requirePreference<SwitchPreferenceCompat>(PrefKey.DASHBOARD_CONFIRM_EXIT).isChecked = false
        requirePreference<ListPreference>(PrefKey.DASHBOARD_FOOTER_LEFT).value = DashboardFooterAmount.CashFlow.name
        requirePreference<ListPreference>(PrefKey.DASHBOARD_FOOTER_RIGHT).value = DashboardFooterAmount.Balance.name
        requirePreference<ListPreference>(PrefKey.GROUP_MONTH_STARTS).value = "1"
        findPreference<SwitchPreferenceCompat>(getString(R.string.pref_auto_fill_key))?.isChecked = false
        findPreference<SwitchPreferenceCompat>("general_person_search_contains")?.isChecked = false
        listOf("general_default_account", "general_default_method", "general_default_person").forEach {
            findPreference<ListPreference>(it)?.value = ""
        }
        updateStartChoices()
    }

    private fun configureTabs() {
        val context = requireContext()
        val density = resources.displayMetrics.density
        val choices = dashboardTabChoices(prefHandler.getString(PrefKey.DASHBOARD_TABS)).toMutableList()
        val inset = (16 * density).toInt()
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(inset, inset / 2, inset, 0)
        }
        val icons = CheckBox(context).apply {
            setText(R.string.general_show_tab_icons)
            isChecked = prefHandler.getBoolean(PrefKey.DASHBOARD_TAB_ICONS, true)
        }
        root.addView(icons)
        root.addView(TextView(context).apply { setText(R.string.general_reorder_tabs) })
        val list = RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
            isNestedScrollingEnabled = true
        }
        val listHeight = minOf((8 * 64 * density).toInt(), resources.displayMetrics.heightPixels / 2)
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, listHeight))
        class RowHolder(row: LinearLayout, val check: CheckBox) : RecyclerView.ViewHolder(row)
        val adapter = object : RecyclerView.Adapter<RowHolder>() {
            fun move(from: Int, to: Int): Boolean {
                if (from !in choices.indices || to !in choices.indices || from == to) return false
                choices.add(to, choices.removeAt(from))
                notifyItemMoved(from, to)
                return true
            }

            override fun getItemCount() = choices.size
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowHolder {
                val check = CheckBox(context)
                val row = LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = (64 * density).toInt()
                    layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    addView(check, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    addView(TextView(context).apply { text = "≡"; textSize = 22f; setPadding(inset, 0, inset, 0) })
                }
                return RowHolder(row, check).also { holder ->
                    ViewCompat.addAccessibilityAction(row, getString(R.string.general_tab_up)) { _, _ ->
                        val index = holder.bindingAdapterPosition
                        move(index, index - 1)
                    }
                    ViewCompat.addAccessibilityAction(row, getString(R.string.general_tab_down)) { _, _ ->
                        val index = holder.bindingAdapterPosition
                        move(index, index + 1)
                    }
                }
            }

            override fun onBindViewHolder(holder: RowHolder, position: Int) {
                val choice = choices[position]
                holder.check.apply {
                    setOnCheckedChangeListener(null)
                    text = getString(choice.tab.label)
                    contentDescription = getString(choice.tab.label) + ", " + getString(R.string.general_show_tab)
                    isChecked = choice.visible
                    isEnabled = choice.tab != DashboardTab.Transactions
                    setOnCheckedChangeListener { _, checked ->
                        val index = holder.bindingAdapterPosition
                        if (index in choices.indices) choices[index] = choices[index].copy(visible = checked)
                    }
                }
            }
        }
        list.adapter = adapter
        val helper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder): Boolean =
                adapter.move(viewHolder.bindingAdapterPosition, target.bindingAdapterPosition)
            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit
        })
        helper.attachToRecyclerView(list)
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.general_configure_tabs)
            .setView(root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.currency_save) { _, _ ->
                prefHandler.putBoolean(PrefKey.DASHBOARD_TAB_ICONS, icons.isChecked)
                prefHandler.putString(PrefKey.DASHBOARD_TABS, choices.joinToString(",") {
                    (if (it.visible) "" else "!") + it.tab.name
                })
                updateStartChoices()
            }
            .show()
    }

    override fun onResume() {
        super.onResume()
        findPreference<Preference>("general_completion_link")?.setSummary(
            if (prefHandler.getString(PrefKey.INPUT_FREQUENCY) == "frequency") R.string.input_completion_frequency
            else R.string.settings_completion_alphabet
        )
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
