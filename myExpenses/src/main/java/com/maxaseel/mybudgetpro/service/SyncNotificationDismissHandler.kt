package com.maxaseel.mybudgetpro.service

import android.app.IntentService
import android.content.Intent
import com.maxaseel.mybudgetpro.provider.KEY_SYNC_ACCOUNT_NAME
import com.maxaseel.mybudgetpro.sync.GenericAccountService.Companion.getAccount
import com.maxaseel.mybudgetpro.sync.SyncAdapter

class SyncNotificationDismissHandler : IntentService("SyncNotificationDismissHandler") {

    @Deprecated("Deprecated in Java")
    override fun onHandleIntent(intent: Intent?) {
        if (intent != null) {
            val accountName = intent.getStringExtra(KEY_SYNC_ACCOUNT_NAME)
            if (accountName != null) {
                val account = getAccount(accountName)
                SyncAdapter.clearNotificationContent(account)
            }
        }
    }
}
