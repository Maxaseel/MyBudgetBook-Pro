package com.maxaseel.mybudgetpro.activity

import android.graphics.Color
import androidx.appcompat.app.AppCompatDelegate
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReadabilityThemeTest : BaseTestWithRepository() {
    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(application)
        application.unlock()
    }

    @After fun tearDown() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
    }

    @Test fun enabledSecondaryTextIsMoreOpaqueThanDisabledInBothModes() {
        listOf(AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES).forEach { mode ->
            AppCompatDelegate.setDefaultNightMode(mode)
            ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val attrs = activity.obtainStyledAttributes(intArrayOf(android.R.attr.textColorSecondary))
                    try {
                        val colors = requireNotNull(attrs.getColorStateList(0))
                        val enabled = colors.getColorForState(intArrayOf(android.R.attr.state_enabled), colors.defaultColor)
                        val disabled = colors.getColorForState(intArrayOf(-android.R.attr.state_enabled), colors.defaultColor)
                        assertThat(Color.alpha(enabled)).isAtLeast(220)
                        assertThat(Color.alpha(disabled)).isLessThan(Color.alpha(enabled))
                    } finally {
                        attrs.recycle()
                    }
                }
            }
        }
    }
}
