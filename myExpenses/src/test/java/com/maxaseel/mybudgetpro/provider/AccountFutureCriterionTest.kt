package com.maxaseel.mybudgetpro.provider

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.compose.transactions.FutureCriterion
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.preference.PrefKey
import org.totschnig.shared_test.CursorSubject.Companion.useAndAssert
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class AccountFutureCriterionTest: BaseTestWithRepository() {
    private var testAccountId: Long = 0

    fun runQueryTest(futureCriterion: FutureCriterion) {
        testAccountId = insertAccount("Test account")
        val prefKey = stringPreferencesKey(PrefKey.CRITERION_FUTURE.getKey()!!)
        runBlocking {
            dataStore.edit {
                it[prefKey] = futureCriterion.name
            }
        }
        val incomeNow = 200L
        val expenseLater = -100L
        val currentBalance = incomeNow + when(futureCriterion) {
            FutureCriterion.Current -> 0
            FutureCriterion.EndOfDay -> expenseLater
        }

        repository.insertTransaction(testAccountId, incomeNow)
        repository.insertTransaction(testAccountId, expenseLater, date = LocalDateTime.now().plusSeconds(2))

        contentResolver.query(
            TransactionProvider.ACCOUNTS_FULL_URI,
            null,
            "$KEY_ROWID = ?",
            arrayOf(testAccountId.toString()),
            null
        )!!.useAndAssert {
            hasCount(1)
            movesToFirst()
            hasLong(KEY_SUM_EXPENSES, expenseLater)
            hasLong(KEY_SUM_INCOME, incomeNow)
            hasLong(KEY_CURRENT_BALANCE, currentBalance)
        }
    }

    @Test
    fun testQueryWithSumEndOfDay() {
        runQueryTest(FutureCriterion.EndOfDay)
    }

    @Test
    fun testQueryWithSumCurrent() {
        runQueryTest(FutureCriterion.Current)
    }
}