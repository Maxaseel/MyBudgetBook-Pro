package com.maxaseel.mybudgetpro.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import java.io.IOException

/** The selected export folder and its access grant are local to this device. */
internal object ExportFolder {
    private const val PREFERENCES = "manual_export_folder"
    private const val KEY = "folder"

    fun uri(context: Context): Uri? =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString(KEY, null)?.toUri()

    fun remember(context: Context, uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        if (DocumentFile.fromTreeUri(context, uri)?.let(AppDirHelper::isWritableDirectory) != true) {
            throw IOException("Export folder unavailable")
        }
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit().putString(KEY, uri.toString()).apply()
    }
}
