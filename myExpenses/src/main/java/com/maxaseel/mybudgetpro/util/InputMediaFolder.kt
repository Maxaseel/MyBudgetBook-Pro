package com.maxaseel.mybudgetpro.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.preference.PrefKey
import java.io.IOException

internal object InputMediaFolder {
    fun uri(context: Context): Uri? =
        context.injector.prefHandler().getString(PrefKey.INPUT_MEDIA_FOLDER)?.toUri()

    fun remember(context: Context, uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        if (DocumentFile.fromTreeUri(context, uri)?.let(AppDirHelper::isWritableDirectory) != true) {
            throw IOException("Folder unavailable")
        }
        context.injector.prefHandler().putString(PrefKey.INPUT_MEDIA_FOLDER, uri.toString())
    }

    fun copy(context: Context, source: Uri, mime: String, name: String) {
        require(BackupFolder.validBaseName(name)) { "Invalid attachment name" }
        val target = uri(context)?.let { DocumentFile.fromTreeUri(context, it) }
            ?: throw IOException("Folder unavailable")
        val file = target.createFile(mime, name) ?: throw IOException("Cannot create attachment copy")
        try {
            val resolver = context.contentResolver
            (resolver.openInputStream(source) ?: throw IOException("Cannot open attachment")).use { input ->
                (resolver.openOutputStream(file.uri) ?: throw IOException("Cannot open destination")).use { output ->
                    input.copyTo(output)
                }
            }
        } catch (error: Exception) {
            runCatching { file.delete() }
            throw error
        }
    }
}

internal const val INPUT_WATCH_TAG = "★ Watch list"
