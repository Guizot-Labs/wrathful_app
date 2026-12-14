package com.rinaldi.wrathful.data

import com.rinaldi.wrathful.data.db.security.DatabaseFiles
import com.rinaldi.wrathful.data.db.security.DatabasePassphrase
import com.rinaldi.wrathful.data.db.security.SecretCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DatabaseSecurityTest {

    @get:Rule val tmp = TemporaryFolder()

    /** Pengganti Keystore untuk test: XOR + penanda, cukup untuk memastikan data tidak tersimpan polos. */
    private class FakeCipher : SecretCipher {
        override fun encrypt(plain: ByteArray) = byteArrayOf(7) + plain.map { (it.toInt() xor 0x5A).toByte() }
        override fun decrypt(sealed: ByteArray): ByteArray {
            require(sealed.first() == 7.toByte())
            return sealed.drop(1).map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
        }
    }

    @Test fun `passphrase dibuat sekali lalu dibaca ulang sama`() {
        val file = File(tmp.root, "pass.bin")
        val first = DatabasePassphrase(file, FakeCipher()).getOrCreate()
        assertEquals(64, first.length)
        assertTrue(first.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(first, DatabasePassphrase(file, FakeCipher()).getOrCreate())
        // Tidak tersimpan sebagai teks polos.
        assertFalse(String(file.readBytes(), Charsets.US_ASCII).contains(first))
        assertFalse(File(tmp.root, "pass.bin.tmp").exists())
    }

    @Test fun `passphrase berbeda di instalasi berbeda`() {
        val a = DatabasePassphrase(File(tmp.root, "a.bin"), FakeCipher()).getOrCreate()
        val b = DatabasePassphrase(File(tmp.root, "b.bin"), FakeCipher()).getOrCreate()
        assertNotEquals(a, b)
    }

    @Test fun `format raw key`() {
        val hex = "0123456789abcdef".repeat(4)
        assertEquals("x'$hex'", DatabasePassphrase.rawKey(hex))
        assertTrue(runCatching { DatabasePassphrase.rawKey("xyz") }.isFailure)
    }

    @Test fun `deteksi file sqlite polos`() {
        val plain = tmp.newFile("plain.db").apply { writeBytes("SQLite format 3\u0000".toByteArray() + ByteArray(100)) }
        val random = tmp.newFile("enc.db").apply { writeBytes(ByteArray(116) { (it * 31 + 7).toByte() }) }
        assertTrue(DatabaseFiles.isPlaintext(plain))
        assertFalse(DatabaseFiles.isPlaintext(random))
        assertFalse(DatabaseFiles.isPlaintext(File(tmp.root, "missing.db")))
    }
}
