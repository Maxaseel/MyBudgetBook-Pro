package com.maxaseel.mybudgetpro.provider

import android.content.ContentResolver
import android.content.Context
import android.os.Bundle
import android.text.TextUtils
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.preference.DecryptionException
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.sync.GenericAccountService
import com.maxaseel.mybudgetpro.sync.SyncAdapter
import com.maxaseel.mybudgetpro.util.BackupFolder
import com.maxaseel.mybudgetpro.util.AppDirHelper
import com.maxaseel.mybudgetpro.util.ZipUtils
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.localizedThrowable

const val BACKUP_DB_FILE_NAME = "BACKUP"
const val BACKUP_PREF_FILE_NAME = "BACKUP_PREF"
const val BACKUP_DATASTORE_FILE_NAME = "ui_settings.preferences_pb"

@Synchronized
fun doBackup(
    context: Context,
    prefHandler: PrefHandler,
    syncBackend: String?,
    lenientMode: Boolean = false,
    fileName: String? = null
): Result<Pair<DocumentFile, List<DocumentFile>>> = runCatching {
    val appDir = if (fileName == null) AppDirHelper.checkAppDir(context).getOrThrow()
    else BackupFolder.shared(context)?.takeIf(AppDirHelper::isWritableDirectory)
        ?: throw localizedThrowable(context, R.string.backup_folder_required)
    val password = try {
        val legacyPassword = prefHandler.getString(PrefKey.EXPORT_PASSWORD, null)
        context.injector.securePreferenceDataStore()
            .getString(prefHandler.getKey(PrefKey.EXPORT_PASSWORD), legacyPassword)
    } catch (_: DecryptionException) {
        throw localizedThrowable(context, R.string.backup_error_passphrase_decryption)
    }
    val encrypted = !TextUtils.isEmpty(password)
    val cacheDir = AppDirHelper.newWorkingDirectory(context, "backup").getOrThrow()
    try {
        backup(cacheDir, context, prefHandler, lenientMode).getOrThrow()
        val backupFile = (
            if (fileName == null) requireBackupFile(appDir, prefHandler.backupFilePrefix, encrypted)
            else createNamedBackup(appDir, fileName, encrypted)
        ) ?: throw localizedThrowable(context, R.string.io_error_backupdir_null)
        try {
            ZipUtils.zipBackup(context, cacheDir, backupFile, password, lenientMode)
        } catch (error: Throwable) {
            runCatching { backupFile.delete() }
            throw error
        }
        syncBackend?.let {
            try {
                sync(context.contentResolver, it, backupFile)
            } catch (e: Exception) {
                if (!lenientMode) throw e
            }
        }
        backupFile to if (fileName == null) listOldBackups(appDir, prefHandler) else emptyList()
    } catch (e: Throwable) {
        CrashHandler.report(e)
        throw if (e is OutOfMemoryError && encrypted) {
            Exception(
                "Encrypting large backup file has failed. Unencrypted backups should work."
            )
        } else {
            e
        }
    } finally {
        cacheDir.deleteRecursively()
    }
}

private val PrefHandler.backupFilePrefix
    get() = requireString(
        PrefKey.BACKUP_FILE_PREFIX,
        "myexpenses-backup"
    )

fun listOldBackups(appDir: DocumentFile, prefHandler: PrefHandler): List<DocumentFile> {
    val keep = prefHandler.getInt(PrefKey.PURGE_BACKUP_KEEP, 0)
    return if (prefHandler.getBoolean(PrefKey.PURGE_BACKUP, false) && keep > 0) {
        appDir.listFiles()
            .filter {
                it.name?.matches(
                    """${prefHandler.backupFilePrefix}-\d\d\d\d\d\d\d\d-\d\d\d\d\d\d\..+"""
                        .toRegex()
                ) ==
                    true
            }
            .sortedBy { it.lastModified() }
            .dropLast(keep)
    } else {
        emptyList()
    }
}

private fun sync(contentResolver: ContentResolver, backend: String, backupFile: DocumentFile) {
    var backupFileName = backupFile.name
    if (backupFileName == null) {
        CrashHandler.report(Exception("Could not get name from uri ${backupFile.uri}"))
        backupFileName = "backup-" + SimpleDateFormat("yyyMMdd", Locale.US)
            .format(Date())
    }
    DbUtils.storeSetting(
        contentResolver,
        SyncAdapter.KEY_UPLOAD_AUTO_BACKUP_NAME,
        backupFileName
    )
    DbUtils.storeSetting(
        contentResolver,
        SyncAdapter.KEY_UPLOAD_AUTO_BACKUP_URI,
        backupFile.uri.toString()
    )
    DbUtils.storeSetting(
        contentResolver,
        SyncAdapter.KEY_UPLOAD_AUTO_BACKUP_TARGET_ACCOUNT,
        backend
    )
    GenericAccountService.requestSync(
        backend,
        extras = Bundle().apply {
            putBoolean(SyncAdapter.KEY_AUTO_BACKUP_ONLY, true)
        }
    )
}

private fun requireBackupFile(
    appDir: DocumentFile,
    prefix: String,
    encrypted: Boolean
): DocumentFile? = AppDirHelper.timeStampedFile(
    parentDir = appDir,
    prefix = prefix,
    mimeType = if (encrypted) BackupFolder.ENCRYPTED_MIME_TYPE else BackupFolder.ZIP_MIME_TYPE,
    extension = if (encrypted) BackupFolder.ENCRYPTED_EXTENSION else "zip"
)

fun getBackupDbFile(backupDir: File?) = File(backupDir, BACKUP_DB_FILE_NAME)
fun getBackupPrefFile(backupDir: File?) = File(backupDir, BACKUP_PREF_FILE_NAME)
fun getBackupDataStoreFile(backupDir: File?) = File(backupDir, BACKUP_DATASTORE_FILE_NAME)

internal fun createNamedBackup(directory: DocumentFile, requestedName: String, encrypted: Boolean): DocumentFile? {
    val base = requestedName.trim().let { if (BackupFolder.isBackupName(it)) it.substringBeforeLast('.') else it }
    require(BackupFolder.validBaseName(base))
    val extension = if (encrypted) BackupFolder.ENCRYPTED_EXTENSION else "zip"
    val mimeType = if (encrypted) BackupFolder.ENCRYPTED_MIME_TYPE else BackupFolder.ZIP_MIME_TYPE
    val existing = directory.listFiles().mapNotNull { it.name }.toHashSet()
    val name = generateSequence(1) { it + 1 }
        .map { if (it == 1) "$base.$extension" else "$base ($it).$extension" }
        .first { it !in existing }
    return AppDirHelper.buildFile(directory, name, mimeType, allowExisting = false)
}
