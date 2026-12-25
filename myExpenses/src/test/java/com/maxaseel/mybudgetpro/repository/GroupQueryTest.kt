package com.maxaseel.mybudgetpro.repository

import java.time.LocalDateTime
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.db2.FLAG_EXPENSE
import com.maxaseel.mybudgetpro.db2.FLAG_INCOME
import com.maxaseel.mybudgetpro.db2.FLAG_NEUTRAL
import com.maxaseel.mybudgetpro.db2.archive
import com.maxaseel.mybudgetpro.db2.insertTransaction
import com.maxaseel.mybudgetpro.db2.saveCategory
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.Grouping
import com.maxaseel.mybudgetpro.model2.Category
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_CATEGORIES
import com.maxaseel.mybudgetpro.provider.KEY_SECOND_GROUP
import com.maxaseel.mybudgetpro.provider.KEY_SUM_EXPENSES
import com.maxaseel.mybudgetpro.provider.KEY_SUM_INCOME
import com.maxaseel.mybudgetpro.provider.KEY_SUM_TRANSFERS
import com.maxaseel.mybudgetpro.provider.KEY_WEEK_START
import com.maxaseel.mybudgetpro.provider.KEY_YEAR
import com.maxaseel.mybudgetpro.provider.TransactionInfo
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.AmountCriterion
import com.maxaseel.mybudgetpro.provider.filter.CategoryCriterion
import com.maxaseel.mybudgetpro.provider.filter.Operation
import org.totschnig.shared_test.CursorSubject.Companion.useAndAssert

@RunWith(RobolectricTestRunner::class)
class GroupQueryTest : BaseTestWithRepository() {

    private var testAccountId: Long = 0
    private var neutralCategoryId: Long = 0
    private var expenseCategoryId: Long = 0
    private var incomeCategoryId: Long = 0
    private var transferCategoryId: Long = 0

    private fun insertCategory(label: String, typeFlags: Byte) = repository.saveCategory(
        Category(label = label, type = typeFlags)
    )!!

    @Before
    fun setup() {
        testAccountId = insertAccount("Test account")
        neutralCategoryId = insertCategory("Neutral", FLAG_NEUTRAL)
        expenseCategoryId = insertCategory("Expense", FLAG_EXPENSE)
        incomeCategoryId = insertCategory("Income", FLAG_INCOME)
        transferCategoryId = prefHandler.defaultTransferCategory!!
    }

    private fun insertTransactions() {
        repository.insertTransaction(testAccountId, 100, categoryId = neutralCategoryId)
        repository.insertTransaction(testAccountId, -200, categoryId = expenseCategoryId)
        repository.insertTransaction(testAccountId, 400, categoryId = incomeCategoryId)
        repository.insertTransaction(testAccountId, 800, categoryId = transferCategoryId)
    }

    @Test
    fun groupQueryFilterWithCategoryFilter() {
        insertTransactions()
        val filter = CategoryCriterion("Neutral", neutralCategoryId)
        contentResolver.query(
            BaseTransactionProvider.groupingUriBuilder(Grouping.NONE).build(),
            null,
            filter.getSelectionForParts(),
            filter.getSelectionArgs(true),
            null
        ).useAndAssert {
            hasCount(1)
            hasColumns(
                KEY_YEAR,
                KEY_SECOND_GROUP,
                KEY_SUM_EXPENSES,
                KEY_SUM_INCOME,
                KEY_SUM_TRANSFERS,
                KEY_MAPPED_CATEGORIES
            )
            movesToFirst()
            hasInt(0, 1)
            hasInt(1, 1)
            hasLong(2, 0)
            hasLong(3, 100)
            hasLong(4, 0)
            hasInt(5, 1)
        }
    }

    @Test
    fun groupQueryFilterWithAmountFilter() {
        insertTransactions()
        val filter = AmountCriterion.create(
            Operation.EQ,
            "EUR",
            true,
            400L,
            null
        )
        contentResolver.query(
            BaseTransactionProvider.groupingUriBuilder(Grouping.NONE).build(),
            null,
            filter.getSelectionForParts(),
            filter.getSelectionArgs(true),
            null
        ).useAndAssert {
            hasCount(1)
            hasColumns(
                KEY_YEAR,
                KEY_SECOND_GROUP,
                KEY_SUM_EXPENSES,
                KEY_SUM_INCOME,
                KEY_SUM_TRANSFERS,
                KEY_MAPPED_CATEGORIES
            )
            movesToFirst()
            hasInt(0, 1)
            hasInt(1, 1)
            hasLong(2, 0)
            hasLong(3, 400)
            hasLong(4, 0)
            hasInt(5, 1)
        }
    }

    @Test
    fun groupQueryWithoutFilter() {
        insertTransactions()
        contentResolver.query(
            BaseTransactionProvider.groupingUriBuilder(Grouping.NONE).build(),
            null,
            null,
            null,
            null
        ).useAndAssert {
            hasCount(1)
            hasColumns(
                KEY_YEAR,
                KEY_SECOND_GROUP,
                KEY_SUM_EXPENSES,
                KEY_SUM_INCOME,
                KEY_SUM_TRANSFERS,
                KEY_MAPPED_CATEGORIES
            )
            movesToFirst()
            hasInt(0, 1)
            hasInt(1, 1)
            hasLong(2, -200)
            hasLong(3, 500)
            hasLong(4, 800)
            hasInt(5, 3)
        }
    }

    @Test
    fun groupQueryWithVoid() {
        contentResolver.insert(
            TransactionProvider.TRANSACTIONS_URI,
            TransactionInfo(
                accountId = testAccountId,
                amount = 12345,
                date = LocalDateTime.of(2024, 1, 1, 12, 0),
                crStatus = CrStatus.VOID
            ).contentValues
        )

        contentResolver.query(
            BaseTransactionProvider.groupingUriBuilder(Grouping.DAY).build(),
            null,
            null,
            null,
            null
        ).useAndAssert {
            hasCount(1)
            hasColumns(
                KEY_YEAR,
                KEY_SECOND_GROUP,
                KEY_SUM_EXPENSES,
                KEY_SUM_INCOME,
                KEY_SUM_TRANSFERS,
                KEY_MAPPED_CATEGORIES
            )
            movesToFirst()
            hasInt(0, 2024)
            hasInt(1, 1)
            hasLong(2, 0)
            hasLong(3, 0)
            hasLong(4, 0)
            hasInt(5, 0)
        }
    }

    @Test
    fun groupQueryWithArchivedTransactionAndFilter() {
        repository.insertTransaction(
            testAccountId,
            -200,
            categoryId = expenseCategoryId,
            date = LocalDateTime.of(2020, 3, 15, 12, 0)
        )
        repository.insertTransaction(
            testAccountId,
            400,
            categoryId = incomeCategoryId,
            date = LocalDateTime.of(2020, 12, 31, 12, 0)
        )
        repository.archive(
            testAccountId,
            java.time.LocalDate.of(2020, 1, 1) to java.time.LocalDate.of(2020, 12, 31)
        )

        val filter = CategoryCriterion("Expense", expenseCategoryId)
        contentResolver.query(
            BaseTransactionProvider.groupingUriBuilder(Grouping.MONTH).build(),
            null,
            filter.getSelectionForParts(),
            filter.getSelectionArgs(true),
            null
        ).useAndAssert {
            hasCount(1)
            hasColumns(
                KEY_YEAR,
                KEY_SECOND_GROUP,
                KEY_SUM_EXPENSES,
                KEY_SUM_INCOME,
                KEY_SUM_TRANSFERS,
                KEY_MAPPED_CATEGORIES
            )
            movesToFirst()
            // Should be grouped under the Archive Container's date (December 2020 = Month 11 in 0-based month)
            hasInt(0, 2020)
            hasInt(1, 11)
            hasLong(2, -200)
            hasLong(3, 0)
            hasLong(4, 0)
        }
    }

    @Test
    fun groupQueryWeekWithFilter() {
        insertTransactions()
        val filter = CategoryCriterion("Expense", expenseCategoryId)
        contentResolver.query(
            BaseTransactionProvider.groupingUriBuilder(Grouping.WEEK).build(),
            null,
            filter.getSelectionForParts(),
            filter.getSelectionArgs(true),
            null
        ).useAndAssert {
            hasCount(1)
            hasColumns(
                KEY_YEAR,
                KEY_SECOND_GROUP,
                KEY_SUM_EXPENSES,
                KEY_SUM_INCOME,
                KEY_SUM_TRANSFERS,
                KEY_MAPPED_CATEGORIES,
                KEY_WEEK_START
            )
            movesToFirst()
            hasLong(2, -200)
        }
    }
}
