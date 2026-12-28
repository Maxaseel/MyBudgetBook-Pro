/*
  Based on https://commonsware.com/Room/pages/chap-passphrase-001.html
  licensed under the Creative Commons Attribution-ShareAlike 4.0 International license.
*/

package com.maxaseel.mybudgetpro.util.crypt

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.maxaseel.mybudgetpro.injector
import java.io.File
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class DatabasePassphraseRepository(
    private val context: Context,
    private val generator: () -> ByteArray,
) {
    fun getPassphrase(): ByteArray =
        PassphraseStore(
            File(context.noBackupFilesDir, "passphrase.v1"),
            ::wrappingKey,
            ::readLegacy,
        ).load {
            val database = context.getDatabasePath(context.injector.databaseNameProvider()(true))
            check(database.length() == 0L) { "Missing passphrase for existing database" }
            generator()
        }

    // Only old installations need AndroidX and the original file name/keyset.
    private fun readLegacy(): ByteArray? {
        val file = File(context.filesDir, "passphrase.bin")
        if (!file.exists()) return null
        return PassphraseRepository(context, file) {
            error("Legacy database key disappeared")
        }.getPassphrase()
    }

    private fun wrappingKey(create: Boolean): SecretKey {
        val provider = "AndroidKeyStore"
        val alias = "mybudget.database.passphrase.v1"
        val store = KeyStore.getInstance(provider).apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        if (!create || store.containsAlias(alias)) {
            throw GeneralSecurityException("Database key unavailable")
        }
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        ).setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, provider)
            .apply { init(spec) }.generateKey()
    }
}
