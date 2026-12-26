package com.maxaseel.mybudgetpro.util

import android.content.ContentResolver
import android.content.Context
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.Assert.assertThrows
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class CsvImportFolderTest {
    @Test
    fun revokedFolderPermissionIsReportedAsFailure() {
        val resolver = mock<ContentResolver>()
        whenever(resolver.query(any<Uri>(), any<Array<String>>(), isNull(), isNull(), isNull()))
            .thenThrow(SecurityException("Access revoked"))
        val tree = Uri.parse("content://example.documents/tree/primary%3AStatements")
        assertThrows(SecurityException::class.java) { CsvImportFolder.files(resolver, tree) }
    }

    @Test
    fun listsImportableFilesWithMetadataAndSupportsSorting() {
        val tree = Uri.parse("content://example.documents/tree/primary%3AStatements")
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val cursor = MatrixCursor(columns).apply {
            addRow(arrayOf<Any>("one", "old.CSV", 300L, 42L, "application/octet-stream"))
            addRow(arrayOf<Any>("two", "new.csv", 100L, 100L, "text/csv"))
            addRow(arrayOf<Any>("three", "notes.txt", 200L, 12L, "text/plain"))
            addRow(arrayOf<Any>("four", "backup.zip", 400L, 999L, "application/zip"))
            addRow(arrayOf<Any>("five", "folder.csv", 500L, 0L, DocumentsContract.Document.MIME_TYPE_DIR))
        }
        val resolver = mock<ContentResolver>()
        whenever(resolver.query(any<Uri>(), any<Array<String>>(), isNull(), isNull(), isNull()))
            .thenReturn(cursor)
        val files = CsvImportFolder.files(resolver, tree)
        assertThat(files.map { it.name }).containsExactly("old.CSV", "new.csv", "notes.txt")
        val first = files.single { it.name == "old.CSV" }
        assertThat(first.uri).isEqualTo(DocumentsContract.buildDocumentUriUsingTree(tree, "one"))
        assertThat(first.modified).isEqualTo(300L)
        assertThat(first.size).isEqualTo(42L)
        assertThat(CsvImportFolder.sorted(files, false).map { it.name })
            .containsExactly("old.CSV", "notes.txt", "new.csv").inOrder()
        assertThat(CsvImportFolder.sorted(files, true).map { it.name })
            .containsExactly("new.csv", "notes.txt", "old.CSV").inOrder()
    }

    @Test
    fun remembersFolderAndSelectionAndClearsFileWhenFolderChanges() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = context.getSharedPreferences("csv_import_folder", Context.MODE_PRIVATE)
        settings.edit().clear().commit()
        try {
            val first = Uri.parse("content://example.documents/tree/first")
            val second = Uri.parse("content://example.documents/tree/second")
            val file = Uri.parse("content://example.documents/tree/first/document/one")
            CsvImportFolder.rememberFolder(context, first)
            CsvImportFolder.rememberFile(context, file)
            assertThat(CsvImportFolder.savedFolder(context)).isEqualTo(first)
            assertThat(CsvImportFolder.savedFile(context)).isEqualTo(file)
            assertThat(CsvImportFolder.savedFileIsInFolder(context)).isTrue()
            CsvImportFolder.rememberFolder(context, first)
            assertThat(CsvImportFolder.savedFile(context)).isEqualTo(file)
            CsvImportFolder.rememberFile(context, file, inFolder = false)
            assertThat(CsvImportFolder.savedFileIsInFolder(context)).isFalse()
            CsvImportFolder.rememberFolder(context, second)
            assertThat(CsvImportFolder.savedFolder(context)).isEqualTo(second)
            assertThat(CsvImportFolder.savedFile(context)).isNull()
            assertThat(CsvImportFolder.savedFileIsInFolder(context)).isTrue()
        } finally {
            settings.edit().clear().commit()
        }
    }
}
