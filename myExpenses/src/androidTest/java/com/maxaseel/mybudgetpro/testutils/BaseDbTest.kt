@file:Suppress("DEPRECATION")

package com.maxaseel.mybudgetpro.testutils

import androidx.sqlite.db.SupportSQLiteDatabase
import com.maxaseel.mybudgetpro.provider.AccountInfo
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.provider.TABLE_ACCOUNTS
import com.maxaseel.mybudgetpro.provider.TABLE_ATTACHMENTS
import com.maxaseel.mybudgetpro.provider.TABLE_CATEGORIES
import com.maxaseel.mybudgetpro.provider.TABLE_DEBTS
import com.maxaseel.mybudgetpro.provider.TABLE_PAYEES
import com.maxaseel.mybudgetpro.provider.TABLE_TEMPLATES
import com.maxaseel.mybudgetpro.provider.insert

open class BaseDbTest : BaseProviderTest() {
    // Contains an SQLite database, used as test data
    lateinit var mDb: SupportSQLiteDatabase

    @Deprecated("Deprecated in Java")
    @Throws(Exception::class)
    override fun setUp() {
        super.setUp()
        mDb = provider.openHelperForTest.writableDatabase
    }

    fun setupTestAccount(): Long = mDb.insert(
        TABLE_ACCOUNTS,
        AccountInfo("Test account", cashAccount.id, 0).contentValues
    )

    @Deprecated("Deprecated in Java")
    @Throws(Exception::class)
    override fun tearDown() {
        super.tearDown()
        cleanup {
            mDb.delete(TABLE_DEBTS, null, emptyArray())
            mDb.delete(TABLE_ACCOUNTS, null, emptyArray())
            mDb.delete(TABLE_PAYEES, null, emptyArray())
            mDb.delete(TABLE_CATEGORIES, "$KEY_ROWID != ?", arrayOf(SPLIT_CATID.toString()))
            mDb.delete(TABLE_TEMPLATES, null, emptyArray())
            mDb.delete(TABLE_ATTACHMENTS, null, emptyArray())
        }
    }
}
