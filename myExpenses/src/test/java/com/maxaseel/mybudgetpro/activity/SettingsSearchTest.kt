package com.maxaseel.mybudgetpro.activity

import android.os.Looper
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.fragment.preferences.PreferencesProtectionFragment
import com.maxaseel.mybudgetpro.fragment.preferences.PreferencesCurrencyFragment
import com.maxaseel.mybudgetpro.fragment.preferences.PreferenceDataFragment
import com.maxaseel.mybudgetpro.fragment.preferences.GeneralPreferenceFragment
import com.maxaseel.mybudgetpro.fragment.preferences.priceHistoryPreferenceKey
import com.maxaseel.mybudgetpro.fragment.preferences.SettingsSearchEntry
import com.maxaseel.mybudgetpro.fragment.preferences.SettingsSearchIndex
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.preference.PrefHandler.Companion.AUTOMATIC_EXCHANGE_RATE_DOWNLOAD_PREF_KEY_PREFIX
import com.maxaseel.mybudgetpro.util.Utils
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

@RunWith(AndroidJUnit4::class)
class SettingsSearchTest : BaseTestWithRepository() {
    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(application)
        prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, false)
        prefHandler.putBoolean(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN, false)
        prefHandler.putBoolean(PrefKey.BLOCK_SCREENSHOTS, false)
        prefHandler.putString(PrefKey.SET_PASSWORD, Utils.md5("1234"))
        application.unlock()
    }

    @After
    fun tearDown() {
        prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, false)
        prefHandler.remove(PrefKey.BLOCK_SCREENSHOTS)
        application.unlock()
    }

    @Test
    fun arabicNormalizationAndHighlightMatchWithoutDiacritics() {
        val entry = SettingsSearchEntry("security", "lock", "الأَمَانُ والخصوصية", "الإعدادات")
        assertThat(SettingsSearchIndex.filter(listOf(entry), "الامان")).containsExactly(entry)
        val highlighted = SettingsSearchIndex.highlight(application, entry.title, "الامان") as Spanned
        val spans = highlighted.getSpans(0, highlighted.length, BackgroundColorSpan::class.java)
        assertThat(spans).hasLength(1)
        assertThat(highlighted.getSpanStart(spans[0])).isEqualTo(0)
        assertThat(highlighted.getSpanEnd(spans[0])).isGreaterThan(5)
        assertThat(SettingsSearchIndex.filter(listOf(entry), "unrelated")).isEmpty()
    }

    @Test
    fun indexCoversSettingsSectionsAndDesignOptions() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val header = activity.twoPanePreference.headerFragment
                val entries = SettingsSearchIndex.build(activity, prefHandler, header.preferenceScreen)
                val sections = entries.map { it.headerKey }.toSet()
                assertThat(sections).containsAtLeast("general", "input_preferences", "design_preferences",
                    prefHandler.getKey(PrefKey.CATEGORY_SECURITY), "currency_display", "data", "ui",
                    prefHandler.getKey(PrefKey.CATEGORY_IO), prefHandler.getKey(PrefKey.CATEGORY_BACKUP_RESTORE),
                    "ocr", "sync", "web_ui", "attach_picture", "print", "advanced")
                assertThat(entries.any { it.preferenceKey == prefHandler.getKey(PrefKey.IMPORT_CSV) }).isTrue()
                assertThat(entries.any { it.preferenceKey == prefHandler.getKey(PrefKey.BLOCK_SCREENSHOTS) }).isTrue()
                assertThat(entries.any { it.designTarget == "expense" }).isTrue()
                assertThat(entries.any { it.preferenceKey == "currency_preview_custom" }).isTrue()
                assertThat(entries.any { it.preferenceKey == "currency_preview_legacy" }).isTrue()
                assertThat(entries.count { it.preferenceKey?.startsWith("currency_preview_") == true }).isGreaterThan(10)
                assertThat(entries.mapNotNull { it.preferenceKey }).containsAtLeast(
                    "settings_search_manage_methods", "settings_search_print_layout", "settings_search_template_shortcut",
                    "settings_search_auto_backup_category", "settings_search_general_reset_category",
                    "settings_search_security_other_category", "settings_search_input_reset_category",
                    "settings_search_print_header_footer", "settings_search_print_margins"
                )
                assertThat(entries.any { it.headerKey == "feedback" }).isFalse()
            }
        }
    }

    @Test
    fun searchNavigatesToPreviouslyKeylessActionWithoutOpeningIt() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val title = activity.getString(R.string.pref_manage_methods_title)
                val results = search(activity, title)
                val match = (0 until results.preferenceCount).map(results::getPreference).first { it.title.toString() == title }
                match.performClick()
                activity.twoPanePreference.childFragmentManager.executePendingTransactions()
                val detail = activity.twoPanePreference.getDetailFragment<GeneralPreferenceFragment>()!!
                val target = detail.findPreference<Preference>("settings_search_manage_methods")!!
                assertThat(target.title).isInstanceOf(Spanned::class.java)
                assertThat(target.intent).isNotNull()
                assertThat(shadowOf(activity).nextStartedActivity).isNull()
            }
        }
    }

    private fun search(activity: PreferenceActivity, query: String): PreferenceCategory {
        shadowOf(Looper.getMainLooper()).idle()
        val input = activity.findViewById<EditText>(R.id.settings_search_input)
        assertThat(input).isNotNull()
        input.setText(query)
        return activity.twoPanePreference.headerFragment.preferenceScreen
            .findPreference<PreferenceCategory>("settings_search_results")!!
    }

    private fun PreferenceCategory.result(title: String, section: String): Preference =
        (0 until preferenceCount).map(::getPreference).first {
            it.title.toString() == title && it.summary.toString().contains(section)
        }

    @Test
    fun searchShowsHighlightedResultsAndRestoresHeadersWhenCleared() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val results = search(activity, "screenshot")
                val match = results.result(activity.getString(R.string.security_block_screenshots),
                    activity.getString(R.string.security_settings_title))
                assertThat(match.title).isInstanceOf(Spanned::class.java)
                val text = match.title as Spanned
                assertThat(text.getSpans(0, text.length, BackgroundColorSpan::class.java)).isNotEmpty()
                activity.findViewById<EditText>(R.id.settings_search_input).setText("zzzz-no-such-setting")
                assertThat(results.preferenceCount).isEqualTo(1)
                assertThat(results.getPreference(0).isSelectable).isFalse()
                activity.findViewById<EditText>(R.id.settings_search_input).setText("")
                assertThat(results.isVisible).isFalse()
                val general = activity.twoPanePreference.headerFragment.preferenceScreen
                    .findPreference<Preference>("general")!!
                assertThat(general.isVisible).isTrue()
            }
        }
    }

    @Test
    fun searchQueryAndResultsSurviveActivityRecreation() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> search(activity, "screenshot") }
            scenario.recreate()
            scenario.onActivity { activity ->
                shadowOf(Looper.getMainLooper()).idle()
                val input = activity.findViewById<EditText>(R.id.settings_search_input)
                assertThat(input.text.toString()).isEqualTo("screenshot")
                val results = activity.twoPanePreference.headerFragment.preferenceScreen
                    .findPreference<PreferenceCategory>("settings_search_results")!!
                assertThat(results.isVisible).isTrue()
                results.result(activity.getString(R.string.security_block_screenshots),
                    activity.getString(R.string.security_settings_title))
            }
        }
    }

    @Test
    fun searchResultRequiresPasswordAndThenHighlightsTheSetting() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, true)
                val results = search(activity, "screenshot")
                val match = results.result(activity.getString(R.string.security_block_screenshots),
                    activity.getString(R.string.security_settings_title))
                match.performClick()
                var dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertThat(dialog.isShowing).isTrue()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNull()
                dialog.cancel()
                shadowOf(Looper.getMainLooper()).idle()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNull()
                match.performClick()
                dialog = ShadowDialog.getLatestDialog() as AlertDialog
                dialog.findViewById<EditText>(R.id.password)!!.setText("incorrect")
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                assertThat(dialog.isShowing).isTrue()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()).isNull()
                dialog.findViewById<EditText>(R.id.password)!!.setText("1234")
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                activity.twoPanePreference.childFragmentManager.executePendingTransactions()
                val detail = activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()!!
                val target = detail.preferenceScreen.findPreference<Preference>(prefHandler.getKey(PrefKey.BLOCK_SCREENSHOTS))!!
                val title = target.title as Spanned
                assertThat(title.getSpans(0, title.length, BackgroundColorSpan::class.java)).isNotEmpty()
                assertThat(prefHandler.getBoolean(PrefKey.BLOCK_SCREENSHOTS, false)).isFalse()
            }
        }
    }

    @Test
    fun navigatingToCollapsedOptionExpandsItsGroup() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val title = activity.getString(R.string.widget_title_accounts)
                val results = search(activity, title)
                results.result(title, activity.getString(R.string.security_settings_title)).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                activity.twoPanePreference.childFragmentManager.executePendingTransactions()
                val detail = activity.twoPanePreference.getDetailFragment<PreferencesProtectionFragment>()!!
                val group = detail.preferenceScreen.findPreference<PreferenceGroup>("category_widgets")!!
                assertThat(group.initialExpandedChildrenCount).isEqualTo(Int.MAX_VALUE)
                val target = detail.preferenceScreen.findPreference<Preference>(prefHandler.getKey(PrefKey.PROTECTION_ENABLE_ACCOUNT_WIDGET))!!
                assertThat(target.title).isInstanceOf(Spanned::class.java)
            }
        }
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp")
    fun searchCanNavigateTwiceWithinAnOpenSecuritySectionOnTablet() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                shadowOf(Looper.getMainLooper()).idle()
                val twoPane = activity.twoPanePreference
                assertThat(twoPane.headerFragment.isSlideable).isFalse()
                prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, true)
                var results = search(activity, "screenshot")
                results.result(activity.getString(R.string.security_block_screenshots),
                    activity.getString(R.string.security_settings_title)).performClick()
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertThat(dialog.isShowing).isTrue()
                dialog.findViewById<EditText>(R.id.password)!!.setText("1234")
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                twoPane.childFragmentManager.executePendingTransactions()
                val detail = twoPane.getDetailFragment<PreferencesProtectionFragment>()!!
                val secondTitle = activity.getString(R.string.security_auto_confirm_password)
                results = search(activity, secondTitle)
                results.result(secondTitle, activity.getString(R.string.security_settings_title)).performClick()
                assertThat(twoPane.getDetailFragment<PreferencesProtectionFragment>()).isSameInstanceAs(detail)
                val target = detail.preferenceScreen.findPreference<Preference>(prefHandler.getKey(PrefKey.AUTO_CONFIRM_PASSWORD))!!
                assertThat(target.title).isInstanceOf(Spanned::class.java)
            }
        }
    }

    @Test
    fun designResultOpensTheMatchingDesignOption() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val title = activity.getString(R.string.design_primary_color)
                val results = search(activity, title)
                results.result(title, activity.getString(R.string.design_settings_title)).performClick()
                val intent = shadowOf(activity).nextStartedActivity
                assertThat(intent.component!!.className).isEqualTo(DesignActivity::class.java.name)
                assertThat(intent.getStringExtra(DesignActivity.SEARCH_TARGET)).isEqualTo("primary")
            }
        }
    }

    @Test
    fun dynamicallyGeneratedCurrencyOptionCanBeFoundWithoutChangingIt() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val before = prefHandler.getString(PrefKey.AMOUNT_DISPLAY, null)
                val title = activity.getString(R.string.currency_custom_format)
                val results = search(activity, title)
                results.result(title, activity.getString(R.string.currency)).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                activity.twoPanePreference.childFragmentManager.executePendingTransactions()
                val detail = activity.twoPanePreference.getDetailFragment<PreferencesCurrencyFragment>()!!
                val preference = detail.preferenceScreen.findPreference<Preference>("currency_preview_custom")!!
                assertThat(preference.title).isInstanceOf(Spanned::class.java)
                assertThat(prefHandler.getString(PrefKey.AMOUNT_DISPLAY, null)).isEqualTo(before)
            }
        }
    }

    @Test
    fun searchFindsAndNavigatesToDynamicPriceHistory() {
        val home = currencyContext.homeCurrencyString
        val foreign = if (home == "USD") "EUR" else "USD"
        insertAccount("Foreign currency", currency = foreign, dynamic = true)
        val title = currencyContext[foreign].description
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val results = search(activity, title)
                var match: Preference? = null
                var attempts = 0
                while (match == null && attempts++ < 100) {
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
                    match = (0 until results.preferenceCount).map(results::getPreference).firstOrNull {
                        it.title.toString() == title && it.summary.toString().contains(activity.getString(R.string.price_history))
                    }
                    if (match == null) Thread.sleep(10)
                }
                assertThat(match).isNotNull()
                match!!.performClick()
                activity.twoPanePreference.childFragmentManager.executePendingTransactions()
                val detail = activity.twoPanePreference.getDetailFragment<PreferenceDataFragment>()!!
                val key = priceHistoryPreferenceKey(foreign, home)
                var target: Preference? = null
                attempts = 0
                while (target?.title !is Spanned && attempts++ < 100) {
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
                    target = detail.preferenceScreen.findPreference(key)
                    if (target?.title !is Spanned) Thread.sleep(10)
                }
                assertThat(target).isNotNull()
                assertThat(target!!.title).isInstanceOf(Spanned::class.java)
            }
        }
    }

    @Test
    fun searchFindsDynamicExchangeRateOptionWithoutChangingIt() {
        val home = currencyContext.homeCurrencyString
        val foreign = if (home == "USD") "EUR" else "USD"
        insertAccount("Foreign exchange", currency = foreign, dynamic = true)
        val title = currencyContext[foreign].description
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val before = prefHandler.getBoolean(PrefKey.AUTOMATIC_EXCHANGE_RATE_DOWNLOAD, false)
                val pane = activity.twoPanePreference
                val header = pane.headerFragment
                val data = header.preferenceScreen.findPreference<Preference>("data")!!
                val key = AUTOMATIC_EXCHANGE_RATE_DOWNLOAD_PREF_KEY_PREFIX + foreign
                assertThat(prefHandler.getString(key)).isNull()
                pane.onPreferenceStartFragment(header, data)
                pane.childFragmentManager.executePendingTransactions()
                val detail = pane.getDetailFragment<PreferenceDataFragment>()!!
                var attempts = 0
                while (detail.findPreference<Preference>(priceHistoryPreferenceKey(foreign, home)) == null && attempts++ < 100) {
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
                    Thread.sleep(10)
                }
                assertThat(prefHandler.getString(key)).isNull()
                // Simulate the existing provider-selection event that creates these controls.
                detail.onSharedPreferenceChanged(detail.settings, prefHandler.getKey(PrefKey.EXCHANGE_RATE_PROVIDER))
                val savedValue = prefHandler.getString(key)
                pane.slidingPaneLayout.closePane()
                val results = search(activity, title)
                var match: Preference? = null
                attempts = 0
                while (match == null && attempts++ < 100) {
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
                    match = (0 until results.preferenceCount).map(results::getPreference).firstOrNull {
                        it.title.toString() == title && it.summary.toString().contains(
                            activity.getString(R.string.enable_automatic_daily_exchange_rate_download))
                    }
                    if (match == null) Thread.sleep(10)
                }
                assertThat(match).isNotNull()
                match!!.performClick()
                activity.twoPanePreference.childFragmentManager.executePendingTransactions()
                assertThat(activity.twoPanePreference.getDetailFragment<PreferenceDataFragment>()).isSameInstanceAs(detail)
                var target: Preference? = null
                attempts = 0
                while (target?.title !is Spanned && attempts++ < 100) {
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
                    target = detail.preferenceScreen.findPreference(key)
                    if (target?.title !is Spanned) Thread.sleep(10)
                }
                assertThat(target).isNotNull()
                assertThat(target!!.title).isInstanceOf(Spanned::class.java)
                assertThat(prefHandler.getBoolean(PrefKey.AUTOMATIC_EXCHANGE_RATE_DOWNLOAD, false)).isEqualTo(before)
                assertThat(prefHandler.getString(key)).isEqualTo(savedValue)
            }
        }
    }

    @Test
    @Config(qualifiers = "ar")
    fun arabicSearchFindsSecurityWithoutHamza() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val results = search(activity, "الامان")
                assertThat(results.preferenceCount).isGreaterThan(1)
                val title = activity.getString(R.string.security_block_screenshots)
                val match = results.result(title, activity.getString(R.string.security_settings_title))
                assertThat(match.summary).isInstanceOf(Spanned::class.java)
                val text = match.summary as Spanned
                assertThat(text.getSpans(0, text.length, BackgroundColorSpan::class.java)).isNotEmpty()
            }
        }
    }
}
