package com.maxaseel.mybudgetpro.test.provider

import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.TABLE_TEMPLATES
import com.maxaseel.mybudgetpro.provider.TemplateInfo
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.insert
import com.maxaseel.mybudgetpro.testutils.BaseTemplateTest
import org.totschnig.shared_test.CursorSubject.Companion.useAndAssert

class TemplateTest : BaseTemplateTest() {

    private fun insertSplitTemplate() = mDb.insert(
        TABLE_TEMPLATES,
        TemplateInfo(testAccountId, 100, "Template daily").contentValues
    ).also {
        mDb.insert(
            TABLE_TEMPLATES,
            TemplateInfo(testAccountId, 100, "", parentId = it).contentValues
        )
    }

    fun testTemplateQueryShouldReturnMainTemplates() {
        insertData()
        insertSplitTemplate()
        mockContentResolver.query(
            TransactionProvider.TEMPLATES_URI,
            null,
            "$KEY_PARENTID is null",
            null,
            null
        ).useAndAssert { hasCount(4) }
    }

    fun testTemplateQueryShouldReturnSplitParts() {
        val parent = insertSplitTemplate()
        mockContentResolver.query(
            TransactionProvider.TEMPLATES_URI.buildUpon()
                .appendQueryParameter(KEY_PARENTID, parent.toString()).build(),
            null,
            null,
            arrayOf(),
            null
        ).useAndAssert { hasCount(1) }
    }
}
