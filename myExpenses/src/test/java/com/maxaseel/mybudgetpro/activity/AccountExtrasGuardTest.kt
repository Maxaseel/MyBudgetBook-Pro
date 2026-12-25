package com.maxaseel.mybudgetpro.activity

import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import com.maxaseel.mybudgetpro.dialog.HelpDialogFragment
import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.model.KEY_ACCOUNT_GROUPING
import com.maxaseel.mybudgetpro.model.KEY_ACCOUNT_GROUPING_GROUP
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.viewmodel.hasAccountExtras

@RunWith(AndroidJUnit4::class)
class AccountExtrasGuardTest {

    private val targetContext
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun hasAccountExtrasValidatesRequiredKeys() {
        assertThat(Bundle().hasAccountExtras()).isFalse()
        assertThat(Bundle().apply { putString("unrelated", "value") }.hasAccountExtras()).isFalse()
        assertThat(
            Bundle().apply {
                putString(KEY_ACCOUNT_GROUPING, AccountGrouping.NONE.name)
            }.hasAccountExtras()
        ).isFalse()
        assertThat(
            Bundle().apply {
                putString(KEY_ACCOUNT_GROUPING, AccountGrouping.NONE.name)
                putString(KEY_ACCOUNT_GROUPING_GROUP, "")
            }.hasAccountExtras()
        ).isFalse()

        assertThat(
            Bundle().apply { putLong(KEY_ACCOUNTID, 1L) }.hasAccountExtras()
        ).isTrue()
        assertThat(
            Bundle().apply {
                putString(KEY_ACCOUNT_GROUPING, AccountGrouping.NONE.name)
                putString(KEY_ACCOUNT_GROUPING_GROUP, "Unit")
            }.hasAccountExtras()
        ).isTrue()
    }

    @Test
    fun distributionActivityFinishesWithoutExtras() {
        ActivityScenario.launch<DistributionActivity>(
            Intent(targetContext, DistributionActivity::class.java)
        ).use { scenario ->
            assertThat(scenario.state).isEqualTo(Lifecycle.State.DESTROYED)
        }
    }

    @Test
    fun distributionActivityFinishesWithIncompleteExtras() {
        ActivityScenario.launch<DistributionActivity>(
            Intent(targetContext, DistributionActivity::class.java).apply {
                putExtra(KEY_ACCOUNT_GROUPING, AccountGrouping.NONE.name)
            }
        ).use { scenario ->
            assertThat(scenario.state).isEqualTo(Lifecycle.State.DESTROYED)
        }
    }

    @Test
    fun historyActivityFinishesWithoutExtras() {
        ActivityScenario.launch<HistoryActivity>(
            Intent(targetContext, HistoryActivity::class.java)
        ).use { scenario ->
            assertThat(scenario.state).isEqualTo(Lifecycle.State.DESTROYED)
        }
    }

    @Test
    fun historyActivityFinishesWithIncompleteExtras() {
        ActivityScenario.launch<HistoryActivity>(
            Intent(targetContext, HistoryActivity::class.java).apply {
                putExtra(KEY_ACCOUNT_GROUPING, AccountGrouping.NONE.name)
            }
        ).use { scenario ->
            assertThat(scenario.state).isEqualTo(Lifecycle.State.DESTROYED)
        }
    }

    @Test
    fun helpActivityFinishesWithoutExtras() {
        ActivityScenario.launch<Help>(
            Intent(targetContext, Help::class.java)
        ).use { scenario ->
            assertThat(scenario.state).isEqualTo(Lifecycle.State.DESTROYED)
        }
    }

    @Test
    fun helpActivityFinishesWithoutContextExtra() {
        ActivityScenario.launch<Help>(
            Intent(targetContext, Help::class.java).apply {
                putExtra(HelpDialogFragment.KEY_VARIANT, "someVariant")
            }
        ).use { scenario ->
            assertThat(scenario.state).isEqualTo(Lifecycle.State.DESTROYED)
        }
    }
}
