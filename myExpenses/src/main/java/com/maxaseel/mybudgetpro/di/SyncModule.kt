package com.maxaseel.mybudgetpro.di

import dagger.Module
import dagger.Provides
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.feature.FeatureManager
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.sync.SyncDelegate

@Module
class SyncModule {
    @Provides
    fun provideSyncDelegate(
        currencyContext: CurrencyContext,
        featureManager: FeatureManager,
        repository: Repository
    ) = SyncDelegate(currencyContext, featureManager, repository, currencyContext.homeCurrencyUnit)
}
