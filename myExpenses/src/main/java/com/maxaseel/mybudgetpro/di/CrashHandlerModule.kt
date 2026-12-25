package com.maxaseel.mybudgetpro.di

import dagger.Module
import dagger.Provides
import javax.inject.Singleton
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.util.crashreporting.AcraCrashHandler
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler

@Module
open class CrashHandlerModule {
    @Provides
    @Singleton
    open fun providesCrashHandler(
        prefHandler: PrefHandler
    ): CrashHandler = AcraCrashHandler(prefHandler)
}
