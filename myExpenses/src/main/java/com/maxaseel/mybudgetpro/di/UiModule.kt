package com.maxaseel.mybudgetpro.di

import android.content.Context
import androidx.fragment.app.FragmentActivity
import dagger.Module
import dagger.Provides
import javax.inject.Named
import javax.inject.Singleton
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.activity.SystemViewIntentProvider
import com.maxaseel.mybudgetpro.activity.ViewIntentProvider
import com.maxaseel.mybudgetpro.dialog.RemindRateDialogFragment
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.ui.IDiscoveryHelper
import com.maxaseel.mybudgetpro.util.CurrencyFormatter
import com.maxaseel.mybudgetpro.util.ICurrencyFormatter
import com.maxaseel.mybudgetpro.util.ads.AdHandlerFactory
import com.maxaseel.mybudgetpro.util.config.Configurator
import com.maxaseel.mybudgetpro.util.distrib.ReviewManager
import com.maxaseel.mybudgetpro.util.licence.LicenceHandler
import com.maxaseel.mybudgetpro.util.tracking.Tracker

@Module
open class UiModule {
    @Provides
    @Singleton
    fun provideImageViewIntentProvider(): ViewIntentProvider = SystemViewIntentProvider()

    @Provides
    @Singleton
    open fun provideAdHandlerFactory(
        application: MyApplication,
        prefHandler: PrefHandler,
        @Named(AppComponent.USER_COUNTRY) userCountry: String,
        licenceHandler: LicenceHandler,
        tracker: Tracker,
        configurator: Configurator
    ): AdHandlerFactory =
        try {
            Class.forName("com.maxaseel.mybudgetpro.util.ads.PlatformAdHandlerFactory")
                .getConstructor(
                    Context::class.java,
                    PrefHandler::class.java,
                    String::class.java,
                    LicenceHandler::class.java,
                    Tracker::class.java,
                    Configurator::class.java
                )
                .newInstance(
                    application,
                    prefHandler,
                    userCountry,
                    licenceHandler,
                    tracker,
                    configurator
                ) as AdHandlerFactory
        } catch (_: Exception) {
            object : AdHandlerFactory {}
        }

    @Provides
    @Singleton
    open fun provideDiscoveryHelper(prefHandler: PrefHandler): IDiscoveryHelper =
        IDiscoveryHelper.NoOp

    @Provides
    @Singleton
    open fun provideReviewManager(prefHandler: PrefHandler): ReviewManager = try {
        Class.forName("com.maxaseel.mybudgetpro.util.distrib.PlatformReviewManager")
            .getConstructor(PrefHandler::class.java)
            .newInstance(prefHandler) as ReviewManager
    } catch (_: Exception) {
        object : ReviewManager {
            override fun onEditTransactionResult(activity: FragmentActivity) {
                RemindRateDialogFragment.maybeShow(prefHandler, activity)
            }
        }
    }

    @Provides
    @Singleton
    fun providesCurrencyFormatter(
        application: MyApplication,
        prefHandler: PrefHandler
    ): ICurrencyFormatter = CurrencyFormatter(prefHandler, application)
}
