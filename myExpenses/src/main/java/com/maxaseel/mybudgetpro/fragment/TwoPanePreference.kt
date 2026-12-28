package com.maxaseel.mybudgetpro.fragment

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.core.view.doOnLayout
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceHeaderFragmentCompat
import androidx.preference.R
import androidx.slidingpanelayout.widget.SlidingPaneLayout
import com.maxaseel.mybudgetpro.activity.PreferenceActivity
import com.maxaseel.mybudgetpro.fragment.preferences.BasePreferenceFragment
import com.maxaseel.mybudgetpro.fragment.preferences.MainPreferenceFragment
import com.maxaseel.mybudgetpro.preference.PrefKey

class TwoPanePreference : PreferenceHeaderFragmentCompat() {

    private data class SearchTarget(val fragment: String, val key: String, val query: String)
    private var pendingSearchTarget: SearchTarget? = null
    private var openingSearchResult = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingSearchTarget = savedInstanceState?.getString(SEARCH_FRAGMENT)?.let { fragment ->
            val key = savedInstanceState.getString(SEARCH_KEY) ?: return@let null
            SearchTarget(fragment, key, savedInstanceState.getString(SEARCH_QUERY).orEmpty())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        pendingSearchTarget?.let {
            outState.putString(SEARCH_FRAGMENT, it.fragment)
            outState.putString(SEARCH_KEY, it.key)
            outState.putString(SEARCH_QUERY, it.query)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onCreatePreferenceHeader() = MainPreferenceFragment()

    private val initialScreen: String?
        get() = arguments?.getString(KEY_INITIAL_SCREEN)

    override fun selectInitialDetailPreference(headerFragment: PreferenceFragmentCompat) =
        if ((requireActivity() as PreferenceActivity).calledFromSystemSettings) {
            null
        } else {
            (
                initialScreen?.let {
                    headerFragment.preferenceScreen.findPreference(it)
                } ?: headerFragment.preferenceScreen.findPreference<Preference>("general")
                ?: super.selectInitialDetailPreference(headerFragment)
                )
                ?.also { (headerFragment as MainPreferenceFragment).highlightedKey = it.key }
        }

    @SuppressLint("MissingSuperCall")
    override fun onPreferenceStartFragment(
        caller: PreferenceFragmentCompat,
        pref: Preference
    ): Boolean {
        if (caller is MainPreferenceFragment && !openingSearchResult) pendingSearchTarget = null
        val started = if (headerFragment.isSlideable) {
            startFragment(caller, pref).also {
                if (it) {
                    requireActivity().title = pref.title
                    setHeaderFocusable(false)
                }
            }
        } else if (caller !is MainPreferenceFragment || headerFragment.highlightedKey != pref.key) {
            startFragment(caller, pref)
        } else {
            false
        }
        if (started && caller is MainPreferenceFragment) {
            caller.onLoadPreference(pref.key)
        }
        return true
    }

    internal fun openSearchResult(preference: Preference, key: String?, query: String) {
        val fragment = preference.fragment ?: return
        val detail = getDetailFragment<BasePreferenceFragment>()
        if (headerFragment.highlightedKey == preference.key && detail?.javaClass?.name == fragment &&
            (!headerFragment.isSlideable || preference.key != headerFragment.prefHandler.getKey(PrefKey.CATEGORY_SECURITY))
        ) {
            if (headerFragment.isSlideable) {
                requireActivity().title = preference.title
                setHeaderFocusable(false)
                slidingPaneLayout.openPane()
            }
            if (key != null) detail.highlightAndScrollToPreference(key, query)
            return
        }
        pendingSearchTarget = key?.let { SearchTarget(fragment, it, query) }
        openingSearchResult = true
        try {
            onPreferenceStartFragment(headerFragment, preference)
        } finally {
            openingSearchResult = false
        }
    }

    internal fun consumeSearchTarget(fragment: BasePreferenceFragment) {
        val target = pendingSearchTarget ?: return
        if (fragment.javaClass.name != target.fragment) return
        pendingSearchTarget = null
        fragment.highlightAndScrollToPreference(target.key, target.query)
    }

    private fun setHeaderFocusable(focusable: Boolean) {
        (headerFragment.view as? ViewGroup)?.descendantFocusability =
            if (focusable) ViewGroup.FOCUS_AFTER_DESCENDANTS else ViewGroup.FOCUS_BLOCK_DESCENDANTS
    }

    private fun startFragment(
        caller: PreferenceFragmentCompat,
        pref: Preference
    ) =
        (requireActivity() as PreferenceActivity).protectionCheck(pref) &&
            super.onPreferenceStartFragment(
                caller,
                pref
            )

    fun startPerformProtection() {
        val pref = headerFragment.requirePreference<Preference>(PrefKey.CATEGORY_SECURITY)
        super.onPreferenceStartFragment(headerFragment, pref)
        if (headerFragment.isSlideable) {
            requireActivity().title = pref.title
            setHeaderFocusable(false)
        }
        headerFragment.onLoadPreference(pref.key)
    }

    val headerFragment: MainPreferenceFragment
        get() = childFragmentManager.findFragmentById(
            R.id.preferences_header
        ) as MainPreferenceFragment

    inline fun <reified F : BasePreferenceFragment?> getDetailFragment(): F? = childFragmentManager
        .findFragmentById(R.id.preferences_detail) as? F

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        slidingPaneLayout.addPanelSlideListener(object :
            SlidingPaneLayout.SimplePanelSlideListener() {
            override fun onPanelClosed(panel: View) {
                activity?.setTitle(com.maxaseel.mybudgetpro.R.string.settings_label)
            }
        })

        slidingPaneLayout.doOnLayout {
            headerFragment.isSlideable = slidingPaneLayout.isSlideable
            if (slidingPaneLayout.isSlideable) {
                if (slidingPaneLayout.isOpen) {
                    ensureTitle()
                } else {
                    if (initialScreen != null) {
                        slidingPaneLayout.openPane()
                    }
                }
            }
        }
    }

    private fun ensureTitle() {
        getDetailFragment<BasePreferenceFragment>()?.let {
            requireActivity().title = it.preferenceScreen?.title
            it.headerPreference?.isVisible = false
        }
    }

    fun doHome(): Boolean =
        slidingPaneLayout.isSlideable && if (childFragmentManager.backStackEntryCount > 0) {
            childFragmentManager.popBackStackImmediate()
            ensureTitle()
            true
        } else {
            slidingPaneLayout.closePane().also {
                if (it) {
                    setHeaderFocusable(true)
                }
            }
        }

    companion object {
        const val KEY_INITIAL_SCREEN = "initialScreen"
        private const val SEARCH_FRAGMENT = "settingsSearchFragment"
        private const val SEARCH_KEY = "settingsSearchTarget"
        private const val SEARCH_QUERY = "settingsSearchQuery"
        fun newInstance(initialScreen: String?) = TwoPanePreference().apply {
            initialScreen?.let {
                arguments = Bundle().apply {
                    putString(KEY_INITIAL_SCREEN, it)
                }
            }
        }
    }
}
