package com.maxaseel.mybudgetpro.util

import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.Mockito.doThrow

@RunWith(AndroidJUnit4::class)
class ExportFolderTest {
    private val base = ApplicationProvider.getApplicationContext<Context>()
    private val resolver = mock<ContentResolver>()
    private val context = object : ContextWrapper(base) {
        override fun getContentResolver() = resolver
        override fun checkCallingOrSelfUriPermission(uri: Uri, modeFlags: Int) = PackageManager.PERMISSION_GRANTED
    }

    @After
    fun clear() {
        base.getSharedPreferences("manual_export_folder", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun persistsWritableTreeAndPreservesPreviousChoiceWhenPermissionIsDenied() {
        val first = Uri.parse("content://example.documents/tree/first")
        val denied = Uri.parse("content://example.documents/tree/denied")
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        whenever(resolver.query(any<Uri>(), any<Array<String>>(), isNull(), isNull(), isNull()))
            .thenAnswer { invocation ->
                val columns = invocation.getArgument<Array<String>>(1)
                MatrixCursor(columns).apply {
                    addRow(columns.map<String, Any?> { column ->
                        when (column) {
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID -> "first"
                            DocumentsContract.Document.COLUMN_MIME_TYPE -> DocumentsContract.Document.MIME_TYPE_DIR
                            DocumentsContract.Document.COLUMN_FLAGS ->
                                DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE
                            else -> null
                        }
                    }.toTypedArray())
                }
            }
        ExportFolder.remember(context, first)
        assertThat(ExportFolder.uri(base)).isEqualTo(first)
        verify(resolver).takePersistableUriPermission(first, flags)
        doThrow(SecurityException("Permission denied")).`when`(resolver)
            .takePersistableUriPermission(eq(denied), eq(flags))
        assertThrows(SecurityException::class.java) { ExportFolder.remember(context, denied) }
        assertThat(ExportFolder.uri(base)).isEqualTo(first)
    }
}
