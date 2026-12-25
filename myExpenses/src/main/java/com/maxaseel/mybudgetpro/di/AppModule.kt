package com.maxaseel.mybudgetpro.di

import android.content.Context
import android.os.Bundle
import dagger.Module
import dagger.Provides
import java.util.Locale
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import com.maxaseel.mybudgetpro.BuildConfig
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.DatabaseCurrencyContext
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.licence.LicenceStatus
import com.maxaseel.mybudgetpro.util.tracking.Tracker
import timber.log.Timber

object NoOpTracker : Tracker {
    override fun init(context: Context, licenceStatus: LicenceStatus?) {
        // noop
    }

    override fun logEvent(eventName: String, params: Bundle?) {
        Timber.d("Event %s (%s)", eventName, params)
    }

    override fun setEnabled(enabled: Boolean) {
        // noop
    }
}

@Module
open class AppModule {
    @Provides
    @Singleton
    fun provideContext(myApplication: MyApplication): Context = myApplication

    @Provides
    @Singleton
    open fun provideTracker(): Tracker = try {
        Class.forName(
            "com.maxaseel.mybudgetpro.util.tracking.PlatformTracker"
        ).getDeclaredConstructor().newInstance() as Tracker
    } catch (_: Exception) {
        NoOpTracker
    }

    @Provides
    @Singleton
    @Named(AppComponent.USER_COUNTRY)
    fun provideUserCountry(application: MyApplication?) =
        (if (BuildConfig.DEBUG) null else Utils.getCountryFromTelephonyManager(application))
            ?: Locale.getDefault().country.takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT)
            ?: "us"

    @Provides
    @Singleton
    open fun provideCurrencyContext(
        application: MyApplication,
        prefHandler: PrefHandler,
        dispatcher: CoroutineDispatcher
    ): CurrencyContext = DatabaseCurrencyContext(prefHandler, application, dispatcher)
}
