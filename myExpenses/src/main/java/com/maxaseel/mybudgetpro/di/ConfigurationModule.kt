package com.maxaseel.mybudgetpro.di

import dagger.Module
import dagger.Provides
import javax.inject.Singleton
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.util.config.Configurator

@Module
open class ConfigurationModule {
    @Provides
    @Singleton
    open fun providesConfigurator(prefHandler: PrefHandler): Configurator =
        try {
            Class.forName("com.maxaseel.mybudgetpro.util.config.FirebaseRemoteConfigurator")
                .getConstructor().newInstance() as Configurator
        } catch (_: Exception) {
            Configurator.NO_OP
        }
}
