package com.maxaseel.mybudgetpro

import android.app.Activity
import android.content.Context
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import com.maxaseel.mybudgetpro.di.AppComponent
import com.maxaseel.mybudgetpro.di.AppModule
import com.maxaseel.mybudgetpro.di.ConfigurationModule
import com.maxaseel.mybudgetpro.di.CoroutineModule
import com.maxaseel.mybudgetpro.di.CrashHandlerModule
import com.maxaseel.mybudgetpro.di.DaggerAppComponent
import com.maxaseel.mybudgetpro.di.FeatureModule
import com.maxaseel.mybudgetpro.di.NoOpTracker
import com.maxaseel.mybudgetpro.di.UiModule
import com.maxaseel.mybudgetpro.feature.BankingFeature
import com.maxaseel.mybudgetpro.feature.Feature
import com.maxaseel.mybudgetpro.feature.FeatureManager
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.testutils.MockLicenceModule
import com.maxaseel.mybudgetpro.ui.IDiscoveryHelper
import com.maxaseel.mybudgetpro.util.ads.AdHandlerFactory
import com.maxaseel.mybudgetpro.util.config.Configurator
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.licence.LicenceHandler
import com.maxaseel.mybudgetpro.util.tracking.Tracker

// Used by Robolectric
class TestMyApplication : MyApplication() {
    var featureManagerDelegate: FeatureManager? = null
    var bankingFeatureDelegate: BankingFeature? = null

    override fun buildAppComponent(): AppComponent = DaggerAppComponent.builder()
        .licenceModule(MockLicenceModule(Clock.systemUTC()))
        .applicationContext(this)
        .uiModule(object : UiModule() {
            override fun provideDiscoveryHelper(prefHandler: PrefHandler) =
                IDiscoveryHelper.NoOp

            override fun provideAdHandlerFactory(
                application: MyApplication,
                prefHandler: PrefHandler,
                userCountry: String,
                licenceHandler: LicenceHandler,
                tracker: Tracker,
                configurator: Configurator
            ) = object : AdHandlerFactory {}
        })
        .crashHandlerModule(object : CrashHandlerModule() {
            override fun providesCrashHandler(prefHandler: PrefHandler) = CrashHandler.NO_OP
        })
        .appmodule(object : AppModule() {
            override fun provideTracker() = NoOpTracker
        })
        .coroutineModule(object : CoroutineModule() {
            override fun provideCoroutineDispatcher() = Dispatchers.Main.immediate
        })
        .configurationModule(object : ConfigurationModule() {
            override fun providesConfigurator(prefHandler: PrefHandler) = Configurator.NO_OP
        })
        .featureModule(object : FeatureModule() {
            override fun provideBankingFeature(): BankingFeature? =
                bankingFeatureDelegate ?: super.provideBankingFeature()

            override fun provideFeatureManager(prefHandler: PrefHandler) =
                object : FeatureManager() {
                    override fun initActivity(activity: Activity) {
                        featureManagerDelegate?.initActivity(activity)
                            ?: super.initActivity(activity)
                    }

                    override fun isFeatureInstalled(feature: Feature, context: Context) =
                        featureManagerDelegate?.isFeatureInstalled(feature, context)
                            ?: super.isFeatureInstalled(feature, context)

                    override fun requestFeature(feature: Feature, context: Context) {
                        featureManagerDelegate?.requestFeature(feature, context)
                            ?: super.requestFeature(feature, context)
                    }
                }
        })
        .build()
}
