package com.maxaseel.mybudgetpro.provider

import androidx.test.core.app.ApplicationProvider
import androidx.documentfile.provider.DocumentFile
import com.maxaseel.mybudgetpro.util.BackupFolder
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.di.AppComponent
import com.maxaseel.mybudgetpro.preference.DecryptionException
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.preference.SecurePreferenceDataStore

@RunWith(RobolectricTestRunner::class)
class BackupUtilsTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun listsNonemptyBackupFilesNewestFirstRegardlessOfPrefixOrCase() {
        val folder = temp.newFolder()
        folder.resolve("نسخة قديمة.ZIP").apply { writeText("test"); setLastModified(1_000L) }
        folder.resolve("نسخة جديدة.enc").apply { writeText("test"); setLastModified(2_000L) }
        folder.resolve("نسخة مشفرة.MHS").apply { writeText("test"); setLastModified(3_000L) }
        folder.resolve("incomplete.zip").createNewFile()
        folder.resolve("statement.csv").writeText("test")
        folder.resolve("nested.zip").mkdir()

        assertThat(BackupFolder.files(DocumentFile.fromFile(folder)).map { it.name })
            .containsExactly("نسخة مشفرة.MHS", "نسخة جديدة.enc", "نسخة قديمة.ZIP").inOrder()
    }

    @Test
    fun namedBackupKeepsExistingFilesAndUsesTheActualArchiveExtension() {
        val folder = temp.newFolder()
        val original = folder.resolve("نسخة.mhs").apply { writeText("existing") }
        val next = createNamedBackup(DocumentFile.fromFile(folder), "نسخة.zip", encrypted = true)
        assertThat(next?.name).isEqualTo("نسخة (2).mhs")
        val plain = createNamedBackup(DocumentFile.fromFile(folder), "نسخة.mhs", encrypted = false)
        assertThat(plain?.name).isEqualTo("نسخة.zip")
        assertThat(original.readText()).isEqualTo("existing")
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            createNamedBackup(DocumentFile.fromFile(folder), "../outside", encrypted = false)
        }
    }


    @Test
    fun doBackup_whenDecryptionFails_returnsFailureWithRecoveryMessage() {
        val context = ApplicationProvider.getApplicationContext<MyApplication>()
        val mockPrefHandler = mock<PrefHandler>()
        whenever(
            mockPrefHandler.getKey(PrefKey.EXPORT_PASSWORD)
        ).thenReturn("security_export_password")

        val mockSecureStore = mock<SecurePreferenceDataStore>()
        whenever(mockSecureStore.getString(eq("security_export_password"), anyOrNull())).thenThrow(
            DecryptionException()
        )

        val mockAppComponent = mock<AppComponent>()
        whenever(mockAppComponent.securePreferenceDataStore()).thenReturn(mockSecureStore)
        whenever(mockAppComponent.prefHandler()).thenReturn(mockPrefHandler)
        context.appComponent = mockAppComponent

        val result = doBackup(context, mockPrefHandler, null)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message).isEqualTo(
            context.getString(R.string.backup_error_passphrase_decryption)
        )
    }
}
