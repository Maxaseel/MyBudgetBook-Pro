package com.maxaseel.mybudgetpro.util.crypt

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class PassphraseStore(
    private val file: File,
    private val key: (create: Boolean) -> SecretKey,
    private val legacy: () -> ByteArray?,
) {
    // Serialize first use across repository instances and the sync process.
    fun load(generate: () -> ByteArray): ByteArray = synchronized(PassphraseStore::class.java) {
        RandomAccessFile(File(file.parentFile, "${file.name}.lock"), "rw").use { lock ->
            lock.channel.lock().use { loadLocked(generate) }
        }
    }

    private fun loadLocked(generate: () -> ByteArray): ByteArray {
        if (file.exists()) {
            // Never replace an unreadable key or regenerate the database passphrase.
            return try {
                unwrap(file.readBytes(), key(false))
            } catch (failure: GeneralSecurityException) {
                legacy()?.also { check(it.isNotEmpty()) } ?: throw failure
            }
        }
        val previous = legacy()
        val passphrase = previous ?: generate()
        check(passphrase.isNotEmpty())
        try {
            persist(passphrase)
        } catch (failure: GeneralSecurityException) {
            if (previous == null) throw failure
        } catch (failure: java.io.IOException) {
            if (previous == null) throw failure
        }
        return passphrase
    }

    private fun persist(passphrase: ByteArray) {
        val secret = key(true)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secret)
        check(cipher.iv.size == IV_BYTES)
        val encoded = cipher.iv + cipher.doFinal(passphrase)
        val temp = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(temp).use {
            it.write(encoded)
            it.fd.sync()
        }
        // Verify the staged file before atomic publication. Keep the original for rollback.
        val verified = unwrap(temp.readBytes(), secret)
        try {
            if (!verified.contentEquals(passphrase)) throw GeneralSecurityException()
        } finally {
            verified.fill(0)
        }
        if (!temp.renameTo(file)) throw java.io.IOException("Cannot publish database key")
    }

    private fun unwrap(encoded: ByteArray, secret: SecretKey): ByteArray {
        if (encoded.size <= IV_BYTES + TAG_BITS / 8) throw GeneralSecurityException()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val parameters = GCMParameterSpec(TAG_BITS, encoded, 0, IV_BYTES)
        cipher.init(Cipher.DECRYPT_MODE, secret, parameters)
        return cipher.doFinal(encoded, IV_BYTES, encoded.size - IV_BYTES)
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
