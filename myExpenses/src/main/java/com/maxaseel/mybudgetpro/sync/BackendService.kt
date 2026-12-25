package com.maxaseel.mybudgetpro.sync

import android.content.Context
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.feature.Feature
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.distrib.DistributionHelper

enum class BackendService(
    private val className: String,
    val id: Int,
    val label: String,
    val feature: Feature?,
    val supportsReconfiguration: Boolean = false
) {
    DRIVE(
        "org.totschnig.drive.sync.GoogleDriveBackendProviderFactory",
        R.id.SYNC_BACKEND_DRIVE,
        "Drive",
        Feature.DRIVE
    ),
    SAF(
        "com.maxaseel.mybudgetpro.sync.StorageAccessFrameworkBackendProviderFactory",
        R.id.SYNC_BACKEND_LOCAL,
        "SAF",
        null
    ),
    DROPBOX(
        "org.totschnig.dropbox.sync.DropboxProviderFactory",
        R.id.SYNC_BACKEND_DROPBOX,
        "Dropbox",
        Feature.DROPBOX
    ),
    ONEDRIVE(
        "org.totschnig.onedrive.sync.OneDriveProviderFactory",
        R.id.SYNC_BACKEND_ONEDRIVE,
        "OneDrive",
        Feature.ONEDRIVE
    ),
    WEBDAV(
        "org.totschnig.webdav.sync.WebDavBackendProviderFactory",
        R.id.SYNC_BACKEND_WEBDAV,
        "WebDAV",
        Feature.WEBDAV,
        true
    );

    open fun isAvailable(context: Context) = !DistributionHelper.isGithub || try {
        Class.forName(className, false, this::class.java.classLoader)
        true
    } catch (_: Exception) {
        false
    }

    fun instantiate(): Result<SyncBackendProviderFactory> = kotlin.runCatching {
        Class.forName(className).getDeclaredConstructor()
            .newInstance() as SyncBackendProviderFactory
    }.onFailure {
        CrashHandler.report(it)
    }

    fun buildAccountName(extra: String): String = "$label - $extra"

    companion object {
        fun forAccount(account: String) = kotlin.runCatching {
            entries.firstOrNull { account.startsWith(it.label) }
                ?: throw IllegalArgumentException("No Backend found for $account")
        }

        fun allAvailable(context: Context) = entries.filter { it.isAvailable(context) }
    }
}
