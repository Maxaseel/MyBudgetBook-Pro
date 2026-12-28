package com.maxaseel.mybudgetpro.feature

import androidx.preference.Preference
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.activity.PreferenceActivity
import com.maxaseel.mybudgetpro.di.FeatureModule
import com.maxaseel.mybudgetpro.dialog.MenuItem
import com.maxaseel.mybudgetpro.dialog.MenuItem.MenuContext
import com.maxaseel.mybudgetpro.dialog.name
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.licence.AddOnPackage
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemovedBankingTest : BaseTestWithRepository() {
    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(application)
        application.unlock()
    }

    @Test fun oldMenuSettingsKeepOtherActions() {
        val saved = "${MenuItem.Search.name},MenuItem_FinTsSync,${MenuItem.Sync.name}"
        assertThat(MenuItem.mapper.fromPreference(saved)).containsExactly(
            MenuItem.Search, MenuItem.Sync
        ).inOrder()
        assertThat(MenuItem.all(MenuContext.V2Transactions).map { it.name })
            .doesNotContain("MenuItem_FinTsSync")
    }

    @Test fun settingsHaveNoBankingEntry() {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val header = activity.twoPanePreference.headerFragment
                val entry = header.preferenceScreen.findPreference<Preference>(
                    prefHandler.getKey(PrefKey.BANKING_FINTS)
                )
                assertThat(entry).isNull()
            }
        }
    }

    @Test fun bankingCannotBeLoadedOrPurchased() {
        assertThat(FeatureModule().provideBankingFeature()).isNull()
        assertThat(AddOnPackage.values.map { it.feature }).doesNotContain(ContribFeature.BANKING)
    }
}
