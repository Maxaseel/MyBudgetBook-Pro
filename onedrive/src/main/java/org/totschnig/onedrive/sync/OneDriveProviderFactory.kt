package org.totschnig.onedrive.sync

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import androidx.annotation.Keep
import com.maxaseel.mybudgetpro.sync.SyncBackendProviderFactory
import com.maxaseel.mybudgetpro.sync.getSyncProviderUrl
import org.totschnig.onedrive.activity.OneDriveSetup

@Keep
class OneDriveProviderFactory : SyncBackendProviderFactory() {
    override fun fromAccount(
        context: Context,
        account: Account,
        accountManager: AccountManager
    ) = OneDriveBackendProvider(
        context,
        accountManager.getSyncProviderUrl(account)
    )

    override val setupActivityClass =  OneDriveSetup::class.java
}