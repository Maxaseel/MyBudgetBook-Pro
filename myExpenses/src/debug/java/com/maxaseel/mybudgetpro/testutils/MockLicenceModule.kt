package com.maxaseel.mybudgetpro.testutils

import com.google.android.vending.licensing.Obfuscator
import com.google.android.vending.licensing.PreferenceObfuscator
import java.time.Clock
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.di.LicenceModule
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.util.ICurrencyFormatter
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.licence.LicenceHandler

class MockLicenceModule(private val clock: Clock) : LicenceModule() {
    override fun provideDeviceId(application: MyApplication) = "DUMMY"

    override fun provideObfuscator(deviceId: String, application: MyApplication) =
        object : Obfuscator {
            override fun obfuscate(original: String, key: String): String = original

            override fun unobfuscate(obfuscated: String, key: String): String = obfuscated
        }

    override fun providesLicenceHandler(
        preferenceObfuscator: PreferenceObfuscator,
        crashHandler: CrashHandler,
        application: MyApplication,
        prefHandler: PrefHandler,
        repository: Repository,
        currencyFormatter: ICurrencyFormatter
    ): LicenceHandler = MockLicenceHandler(
        application,
        preferenceObfuscator,
        crashHandler,
        prefHandler,
        repository,
        currencyFormatter,
        clock
    )
}
