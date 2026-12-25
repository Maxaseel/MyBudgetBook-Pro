package com.maxaseel.mybudgetpro.di

import dagger.Module
import dagger.Provides
import com.maxaseel.mybudgetpro.viewmodel.AbstractSyncBackendViewModel
import com.maxaseel.mybudgetpro.viewmodel.MyExpensesV2ViewModel
import com.maxaseel.mybudgetpro.viewmodel.SyncBackendViewModel

@Module
open class ViewModelModule {
    @Provides
    open fun provideSyncBackendViewModelClass(): Class<out AbstractSyncBackendViewModel> =
        SyncBackendViewModel::class.java

    @Provides
    open fun provideMyExpensesViewModelClass(): Class<out MyExpensesV2ViewModel> =
        MyExpensesV2ViewModel::class.java
}
