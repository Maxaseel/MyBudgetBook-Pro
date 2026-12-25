package com.maxaseel.mybudgetpro

import com.google.common.truth.FailureMetadata
import com.google.common.truth.Subject
import com.google.common.truth.Subject.Factory
import com.google.common.truth.Truth
import com.maxaseel.mybudgetpro.db2.FLAG_EXPENSE
import com.maxaseel.mybudgetpro.db2.FLAG_INCOME
import com.maxaseel.mybudgetpro.export.CategoryInfo

class CategoryInfoSubject private constructor(
    failureMetadata: FailureMetadata,
    private val actual: CategoryInfo
) : Subject(failureMetadata, actual) {

    fun isIncome() {
        check("isIncome").that(actual.type).isEqualTo(FLAG_INCOME)
    }

    fun isExpense() {
        check("isIncome").that(actual.type).isEqualTo(FLAG_EXPENSE)
    }

    companion object {
        fun assertThat(cursor: CategoryInfo): CategoryInfoSubject {
            return Truth.assertAbout(FACTORY).that(cursor)
        }

        private val FACTORY = Factory { failureMetadata: FailureMetadata, subject: CategoryInfo? ->
            CategoryInfoSubject(failureMetadata, subject!!)
        }
    }
}