package com.maxaseel.mybudgetpro.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import java.io.IOException

/** A device-local folder choice, independent of preferences replaced by a restore. */
internal object BackupFolder {
    const val ENCRYPTED_EXTENSION = "mhs"
    const val ENCRYPTED_MIME_TYPE = "application/octet-stream"
    const val ZIP_MIME_TYPE = "application/zip"
    private const val KEY = "folder"
    private fun settings(context: Context) =
        context.getSharedPreferences("manual_backup_folder", Context.MODE_PRIVATE)

    fun savedUri(context: Context): Uri? = settings(context).getString(KEY, null)?.toUri()

    fun shared(context: Context): DocumentFile? =
        savedUri(context)?.let { DocumentFile.fromTreeUri(context, it) }
            ?: AppDirHelper.getAppDir(context).getOrNull()?.takeIf { it.uri.scheme == "content" }

    fun remember(context: Context, uri: Uri, writable: Boolean) {
        val resolver = context.contentResolver
        val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
        val write = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val flags = read or write
        try {
            resolver.takePersistableUriPermission(uri, flags)
        } catch (error: SecurityException) {
            if (writable) throw error
            resolver.takePersistableUriPermission(uri, read)
        }
        val directory = DocumentFile.fromTreeUri(context, uri)
        if (directory == null || !directory.isDirectory || !directory.canRead() ||
            (writable && !directory.canWrite())
        ) throw IOException("Backup folder is not accessible")
        settings(context).edit().putString(KEY, uri.toString()).apply()
    }

    fun files(directory: DocumentFile): List<BackupFile> = directory.listFiles().mapNotNull { file ->
        if (!file.isFile || !file.canRead()) return@mapNotNull null
        val name = file.name?.takeIf(::isBackupName) ?: return@mapNotNull null
        val size = file.length()
        if (size == 0L) return@mapNotNull null
        BackupFile(file.uri, name, size, file.lastModified())
    }.sortedWith(compareByDescending<BackupFile> { it.modified }.thenBy { it.name })

    fun isEncryptedBackupName(name: String) =
        name.endsWith(".$ENCRYPTED_EXTENSION", ignoreCase = true) || name.endsWith(".enc", ignoreCase = true)

    fun isBackupName(name: String) = name.endsWith(".zip", ignoreCase = true) || isEncryptedBackupName(name)

    fun validBaseName(name: String) = name.isNotBlank() && name != "." && name != ".." &&
        name.none { it == '/' || it == '\\' || it.isISOControl() }
}

internal data class BackupFile(val uri: Uri, val name: String, val size: Long, val modified: Long)
