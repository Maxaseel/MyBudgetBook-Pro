package org.totschnig.dropbox.sync

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import androidx.annotation.Keep
import org.totschnig.dropbox.activity.DropboxSetup
import com.maxaseel.mybudgetpro.sync.GenericAccountService
import com.maxaseel.mybudgetpro.sync.SyncBackendProviderFactory
import com.maxaseel.mybudgetpro.sync.getSyncProviderUrl

const val KEY_DBX_CREDENTIAL = "DbxCredential"

@Keep
class DropboxProviderFactory : SyncBackendProviderFactory() {
    override fun fromAccount(
        context: Context,
        account: Account,
        accountManager: AccountManager
    ) = DropboxBackendProvider(
        context,
        accountManager.getSyncProviderUrl(account)
    )

    override val setupActivityClass = DropboxSetup::class.java
}