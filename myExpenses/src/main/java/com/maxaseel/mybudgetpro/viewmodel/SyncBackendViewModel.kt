package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import com.maxaseel.mybudgetpro.sync.GenericAccountService
import com.maxaseel.mybudgetpro.sync.SyncBackendProviderFactory
import com.maxaseel.mybudgetpro.sync.json.AccountMetaData

class SyncBackendViewModel(application: Application) : AbstractSyncBackendViewModel(application) {

    override fun getAccounts(context: Context) =
        GenericAccountService.getAccountNamesWithEncryption(context)

    override fun accountMetadata(
        accountName: String,
        isFeatureAvailable: Boolean
    ): LiveData<Result<List<Result<AccountMetaData>>>>? =
        if (isFeatureAvailable) {
            liveData(context = viewModelScope.coroutineContext + Dispatchers.IO) {
                emit(
                    SyncBackendProviderFactory.get(
                        getApplication(),
                        GenericAccountService.getAccount(accountName),
                        false
                    )
                        .mapCatching { it.remoteAccountList }
                )
            }
        } else {
            null
        }
}
