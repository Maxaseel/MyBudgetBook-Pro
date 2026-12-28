package com.maxaseel.mybudgetpro.util.crypt

import java.io.File
import java.security.GeneralSecurityException
import javax.crypto.KeyGenerator
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PassphraseStoreTest {
    @get:Rule val directory = TemporaryFolder()
    private val file get() = File(directory.root, "passphrase.v1")
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val fixture = ByteArray(32) { (it + 1).toByte() }

    @Test fun newBookReopensWithoutRegeneration() {
        PassphraseStore(file, { key }, { null }).load { fixture }
        assertFalse(file.readBytes().contentEquals(fixture))
        assertArrayEquals(fixture, reopen())
    }

    @Test fun migrationPreservesBytesAndNoLongerRequiresLegacyReader() {
        PassphraseStore(file, { key }, { fixture }).load { error("Unexpected generation") }
        assertArrayEquals(fixture, reopen())
    }

    @Test fun unavailableKeystoreAllowsOnlyLegacyRead() {
        val store = PassphraseStore(file, { throw GeneralSecurityException() }, { fixture })
        assertArrayEquals(fixture, store.load { error("Unexpected generation") })
        assertFalse(file.exists())
        assertThrows(GeneralSecurityException::class.java) {
            PassphraseStore(file, { throw GeneralSecurityException() }, { null }).load { fixture }
        }
    }

    @Test fun damagedCopyIsNeverOverwritten() {
        PassphraseStore(file, { key }, { null }).load { fixture }
        val damaged = file.readBytes().apply { this[0] = this[0].inc() }
        file.writeBytes(damaged)
        assertThrows(GeneralSecurityException::class.java) {
            PassphraseStore(file, { key }, { null }).load { error("Unexpected generation") }
        }
        assertArrayEquals(fixture, PassphraseStore(file, { key }, { fixture }).load { error("Unexpected generation") })
        assertArrayEquals(damaged, file.readBytes())
    }

    private fun reopen() = PassphraseStore(file, { create ->
        assertFalse(create)
        key
    }, { error("Unexpected legacy read") }).load { error("Unexpected generation") }
}
