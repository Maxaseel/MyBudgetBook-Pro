package com.maxaseel.mybudgetpro

import androidx.core.os.ConfigurationCompat
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAmount
import java.util.Currency
import kotlinx.coroutines.CoroutineDispatcher
import com.maxaseel.mybudgetpro.di.AppComponent
import com.maxaseel.mybudgetpro.di.AppModule
import com.maxaseel.mybudgetpro.di.CrashHandlerModule
import com.maxaseel.mybudgetpro.di.DaggerAppComponent
import com.maxaseel.mybudgetpro.di.UiModule
import com.maxaseel.mybudgetpro.model.DatabaseCurrencyContext
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.testutils.Fixture
import com.maxaseel.mybudgetpro.testutils.MockLicenceModule
import com.maxaseel.mybudgetpro.testutils.TestCoroutineModule
import com.maxaseel.mybudgetpro.testutils.TestDataModule
import com.maxaseel.mybudgetpro.testutils.TestFeatureModule
import com.maxaseel.mybudgetpro.testutils.TestViewModelModule
import com.maxaseel.mybudgetpro.testutils.withEncryption
import com.maxaseel.mybudgetpro.ui.IDiscoveryHelper
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler

class TestApp : MyApplication() {
    lateinit var fixture: Fixture

    var currentTime: Instant = Instant.EPOCH
    private val clock: Clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneId.systemDefault()

        override fun withZone(zone: ZoneId?): Clock = this

        override fun instant(): Instant = currentTime
    }

    fun advanceClock(byAmount: TemporalAmount) {
        currentTime += byAmount
    }

    override fun onCreate() {
        super.onCreate()
        fixture = Fixture(InstrumentationRegistry.getInstrumentation())
    }

    override fun buildAppComponent(): AppComponent = DaggerAppComponent.builder()
        .coroutineModule(TestCoroutineModule)
        .viewModelModule(TestViewModelModule)
        .dataModule(TestDataModule { withEncryption })
        .featureModule(TestFeatureModule)
        .crashHandlerModule(object : CrashHandlerModule() {
            override fun providesCrashHandler(prefHandler: PrefHandler) = CrashHandler.NO_OP
        })
        .uiModule(object : UiModule() {
            override fun provideDiscoveryHelper(prefHandler: PrefHandler) =
                IDiscoveryHelper.NoOp
        })
        .licenceModule(MockLicenceModule(clock))
        .applicationContext(this)
        .appmodule(object : AppModule() {
            override fun provideCurrencyContext(
                application: MyApplication,
                prefHandler: PrefHandler,
                dispatcher: CoroutineDispatcher
            ) = object : DatabaseCurrencyContext(prefHandler, application, dispatcher) {
                override val localCurrency: Currency
                    get() {
                        val locale =
                            ConfigurationCompat.getLocales(application.resources.configuration)
                                .get(0)!!
                        return when (locale.country) {
                            "VI" -> Currency.getInstance("VND")

                            "BG" -> Currency.getInstance("EUR")

                            else -> try {
                                Currency.getInstance(locale)
                            } catch (_: IllegalArgumentException) {
                                Utils.getSaveDefault()
                            }
                        }
                    }
            }
        })
        .build()

    override fun enableStrictMode() {}
}
