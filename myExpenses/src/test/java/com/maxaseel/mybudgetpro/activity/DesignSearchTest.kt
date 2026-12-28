package com.maxaseel.mybudgetpro.activity

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.preference.PrefKey
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DesignSearchTest : BaseTestWithRepository() {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(application)
        prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, false)
        prefHandler.putBoolean(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN, false)
        application.unlock()
    }

    @Test
    fun opensAndScrollsToRequestedDesignSetting() {
        val intent = Intent(application, DesignActivity::class.java)
            .putExtra(DesignActivity.SEARCH_TARGET, "expense")
            .putExtra(DesignActivity.SEARCH_QUERY, "Expense")
        ActivityScenario.launch<DesignActivity>(intent).use {
            composeRule.onNodeWithTag("settings_search_design_target_expense").assertIsDisplayed()
        }
    }
}
