package com.maxaseel.mybudgetpro.test.espresso

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.test.runTest
import org.junit.Test
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.deleteAccount
import com.maxaseel.mybudgetpro.dialog.MenuItem
import com.maxaseel.mybudgetpro.preference.persistMenu
import com.maxaseel.mybudgetpro.testutils.BaseMyExpensesTest
import com.maxaseel.mybudgetpro.testutils.TestShard1
import com.maxaseel.mybudgetpro.testutils.cleanupSuspend

@TestShard1
class CustomizedMenuTest : BaseMyExpensesTest() {

    @Test
    fun startWithCustomizedMenu() = runTest {
        // App should not expect any item to be present
        dataStore.persistMenu(
            MenuItem.MenuContext.V2Navigation,
            listOf(MenuItem.Settings)
        )
        dataStore.persistMenu(
            MenuItem.MenuContext.V2Transactions,
            emptyList()
        )
        val account1 = buildAccount("Test account 1")
        try {
            launch(account1.id)
            composeTestRule.onNodeWithText(getString(R.string.no_expenses)).assertIsDisplayed()
        } finally {
            cleanupSuspend {
                repository.deleteAccount(account1.id)
                dataStore.edit {
                    it.remove(MenuItem.MenuContext.V2Navigation.prefKey)
                    it.remove(MenuItem.MenuContext.V2Transactions.prefKey)
                }
            }
        }
    }
}
