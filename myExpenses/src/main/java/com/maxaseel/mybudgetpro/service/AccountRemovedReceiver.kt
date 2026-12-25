package com.maxaseel.mybudgetpro.service

import android.accounts.AccountManager
import android.accounts.AccountManager.KEY_ACCOUNT_NAME
import android.accounts.AccountManager.KEY_ACCOUNT_TYPE
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.provider.KEY_SYNC_ACCOUNT_NAME
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.sync.GenericAccountService
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.doAsync
import timber.log.Timber

class AccountRemovedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Timber.i(intent.action)
        val accountName = intent.getStringExtra(KEY_ACCOUNT_NAME)
        val accountType = intent.getStringExtra(KEY_ACCOUNT_TYPE)
        Timber.i("%s/%s", accountType, accountName)
        val prefHandler = context.injector.prefHandler()
        if (intent.action == AccountManager.ACTION_ACCOUNT_REMOVED &&
            accountType == GenericAccountService.ACCOUNT_TYPE &&
            prefHandler.getInt(PrefKey.CURRENT_VERSION, 0) > 0
        ) {
            if (prefHandler.cloudStorage == accountName) {
                prefHandler.cloudStorage = null
            }
            doAsync {
                try {
                    val where = "$KEY_SYNC_ACCOUNT_NAME = ? "
                    context.contentResolver.update(
                        TransactionProvider.ACCOUNTS_URI,
                        ContentValues(1).apply {
                            putNull(KEY_SYNC_ACCOUNT_NAME)
                        },
                        where,
                        arrayOf(accountName)
                    )
                } catch (e: Exception) {
                    CrashHandler.report(e)
                }
            }
        }
    }
}
