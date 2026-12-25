package com.maxaseel.mybudgetpro.testutils

import com.google.android.vending.licensing.PreferenceObfuscator
import java.time.Clock
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.util.ICurrencyFormatter
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.licence.LicenceHandler
import com.maxaseel.mybudgetpro.util.licence.LicenceStatus

class MockLicenceHandler(
    context: MyApplication,
    licenseStatusPrefs: PreferenceObfuscator,
    crashHandler: CrashHandler,
    prefHandler: PrefHandler,
    repository: Repository,
    currencyFormatter: ICurrencyFormatter,
    clock: Clock
) : LicenceHandler(
    context,
    licenseStatusPrefs,
    crashHandler,
    prefHandler,
    repository,
    currencyFormatter,
    clock
) {
    fun setLockState(locked: Boolean) {
        this.licenceStatus = if (locked) null else LicenceStatus.PROFESSIONAL
        update()
    }
}
