package com.maxaseel.mybudgetpro.viewmodel

import android.accounts.AccountManager
import android.app.Application
import android.content.Context
import androidx.core.database.getStringOrNull
import androidx.lifecycle.LiveData
import androidx.lifecycle.liveData
import app.cash.copper.flow.mapToList
import app.cash.copper.flow.observeQuery
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.adapter.LocalAccountInfo
import com.maxaseel.mybudgetpro.db2.findAccountByUuidWithExtraColumn
import com.maxaseel.mybudgetpro.db2.updateAccount
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.KEY_SYNC_ACCOUNT_NAME
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.TransactionProvider.ACCOUNTS_BASE_URI
import com.maxaseel.mybudgetpro.provider.getBoolean
import com.maxaseel.mybudgetpro.sync.GenericAccountService
import com.maxaseel.mybudgetpro.sync.GenericAccountService.Companion.getAccount
import com.maxaseel.mybudgetpro.sync.GenericAccountService.Companion.loadPassword
import com.maxaseel.mybudgetpro.sync.SyncAdapter
import com.maxaseel.mybudgetpro.sync.json.AccountMetaData
import com.maxaseel.mybudgetpro.util.ResultUnit
import com.maxaseel.mybudgetpro.util.TextUtils

abstract class AbstractSyncBackendViewModel(application: Application) :
    ContentResolvingAndroidViewModel(application) {
    val localAccountInfo = contentResolver.observeQuery(
        uri = ACCOUNTS_BASE_URI,
        projection = arrayOf(KEY_UUID, KEY_SYNC_ACCOUNT_NAME, KEY_SEALED),
        selection = null,
        selectionArgs = null,
        sortOrder = null,
        notifyForDescendants = false
    ).mapToList { LocalAccountInfo(it.getString(0), it.getStringOrNull(1), it.getBoolean(2)) }

    abstract fun getAccounts(context: Context): List<Pair<String, Boolean>>

    abstract fun accountMetadata(
        accountName: String,
        isFeatureAvailable: Boolean
    ): LiveData<Result<List<Result<AccountMetaData>>>>?

    fun syncUnlink(uuid: String) = liveData(context = coroutineContext()) {
        emit(
            if (repository.findAccountByUuidWithExtraColumn(uuid, KEY_SYNC_ACCOUNT_NAME)
                    ?.let { account ->
                        account.second?.let { syncAccountName ->
                            val accountManager = AccountManager.get(getApplication())
                            val syncAccount = getAccount(syncAccountName)
                            accountManager.setUserData(
                                syncAccount,
                                SyncAdapter.keyLastSyncedLocal(account.first),
                                null
                            )
                            accountManager.setUserData(
                                syncAccount,
                                SyncAdapter.keyLastSyncedRemote(account.first),
                                null
                            )

                            repository.updateAccount(account.first) {
                                putNull(KEY_SYNC_ACCOUNT_NAME)
                            }
                        }
                    } != null
            ) {
                ResultUnit
            } else {
                Result.failure(Exception("ERROR"))
            }
        )
    }

    fun syncCheck(uuid: String, syncAccountName: String) = liveData(context = coroutineContext()) {
        emit(
            GenericAccountService.getSyncBackendProvider(getApplication(), syncAccountName)
                .mapCatching { syncBackendProvider ->
                    if (syncBackendProvider.remoteAccountList.mapNotNull { it.getOrNull() }
                            .any { it.uuid == uuid }
                    ) {
                        throw Exception(
                            TextUtils.concatResStrings(
                                getApplication(),
                                R.string.link_account_failure_2,
                                R.string.link_account_failure_3
                            ) +
                                "(" + TextUtils.concatResStrings(
                                    getApplication(),
                                    ", ",
                                    R.string.settings_label,
                                    R.string.pref_manage_sync_backends_title
                                ) + ")"
                        )
                    }
                }
        )
    }

    fun loadPassword(syncAccountName: String) = liveData(context = coroutineContext()) {
        emit(loadPassword(getApplication(), syncAccountName))
    }
}
