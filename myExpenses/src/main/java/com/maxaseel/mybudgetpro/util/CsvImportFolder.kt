package com.maxaseel.mybudgetpro.util

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri

internal data class CsvImportFile(val uri: Uri, val name: String, val modified: Long, val size: Long)

/** Keep the device's folder choice separate from settings replaced by a backup restore. */
internal object CsvImportFolder {
    private const val FOLDER = "folder"
    private const val FILE = "file"
    private const val FILE_IN_FOLDER = "file_in_folder"
    private fun settings(context: Context) =
        context.getSharedPreferences("csv_import_folder", Context.MODE_PRIVATE)

    fun savedFolder(context: Context): Uri? = settings(context).getString(FOLDER, null)?.toUri()
    fun savedFile(context: Context): Uri? = settings(context).getString(FILE, null)?.toUri()
    fun savedFileIsInFolder(context: Context): Boolean = settings(context).getBoolean(FILE_IN_FOLDER, true)

    fun rememberFolder(context: Context, uri: Uri) {
        val preferences = settings(context)
        preferences.edit().apply {
            if (preferences.getString(FOLDER, null) != uri.toString()) {
                remove(FILE)
                remove(FILE_IN_FOLDER)
            }
            putString(FOLDER, uri.toString())
        }.apply()
    }

    fun rememberFile(context: Context, uri: Uri, inFolder: Boolean = true) {
        settings(context).edit().putString(FILE, uri.toString()).putBoolean(FILE_IN_FOLDER, inFolder).apply()
    }

    fun files(resolver: ContentResolver, tree: Uri): List<CsvImportFile> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        return requireNotNull(resolver.query(children, columns, null, null, null)).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(4).orEmpty()
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (!name.endsWith(".csv", ignoreCase = true) &&
                        !mime.startsWith("text/", ignoreCase = true) &&
                        !mime.contains("csv", ignoreCase = true)
                    ) continue
                    add(CsvImportFile(DocumentsContract.buildDocumentUriUsingTree(tree, id), name,
                        cursor.getLong(2), cursor.getLong(3)))
                }
            }
        }
    }

    fun sorted(files: List<CsvImportFile>, byName: Boolean): List<CsvImportFile> =
        if (byName) files.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        else files.sortedWith(compareByDescending<CsvImportFile> { it.modified }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}
