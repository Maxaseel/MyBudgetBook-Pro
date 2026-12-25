package com.maxaseel.mybudgetpro.testutils

import android.content.Context
import android.content.SharedPreferences
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.util.UUID
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.di.DataModule
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.provider.DatabaseVersionPeekHelper
import com.maxaseel.mybudgetpro.provider.TransactionDatabase
import com.maxaseel.mybudgetpro.util.ResultUnit
import timber.log.Timber

open class TestDataModule(
    private val forceEncryptProvider: () -> Boolean = { withEncryption }
) : DataModule() {
    private val randomDataName: String = UUID.randomUUID().toString()

    private val forceEncrypt: Boolean
        get() = forceEncryptProvider()

    override val databaseName = randomDataName
    override val uiSettingsName = super.uiSettingsName + "- " + randomDataName

    override fun providePrefHandler(
        context: MyApplication,
        sharedPreferences: SharedPreferences
    ): PrefHandler = TestPrefHandler(
        context,
        sharedPreferences,
        randomDataName,
        forceEncryptProvider
    )

    override fun provideSharedPreferences(application: MyApplication): SharedPreferences =
        application.getSharedPreferences(randomDataName, Context.MODE_PRIVATE)

    override fun providePeekHelper(prefHandler: PrefHandler): DatabaseVersionPeekHelper =
        DatabaseVersionPeekHelper { _, _ -> ResultUnit }

    override fun provideSQLiteOpenHelper(
        appContext: MyApplication,
        prefHandler: PrefHandler,
        provideDatabaseName: (Boolean) -> String
    ): SupportSQLiteOpenHelper {
        if (forceEncrypt) {
            return super.provideSQLiteOpenHelper(appContext, prefHandler, provideDatabaseName)
        }
        val encryptDatabase = prefHandler.encryptDatabase
        Timber.w("building SupportSQLiteOpenHelper (encryptDatabase %b)", encryptDatabase)
        return FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(appContext)
                .name(provideDatabaseName(encryptDatabase))
                .callback(TransactionDatabase(appContext, prefHandler))
                .build()
        )
    }
}
