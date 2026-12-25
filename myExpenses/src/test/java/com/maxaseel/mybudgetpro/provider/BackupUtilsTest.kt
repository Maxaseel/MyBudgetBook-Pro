package com.maxaseel.mybudgetpro.provider

import androidx.test.core.app.ApplicationProvider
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
