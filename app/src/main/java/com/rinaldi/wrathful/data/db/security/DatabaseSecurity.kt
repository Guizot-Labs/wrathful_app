package com.rinaldi.wrathful.data.db.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Membungkus/membuka rahasia kecil (passphrase DB). Dipisah agar bisa dites tanpa Keystore. */
interface SecretCipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(sealed: ByteArray): ByteArray
}

/**
 * AES-256-GCM dengan kunci yang tidak pernah keluar dari Android Keystore.
 * Format keluaran: IV (12 byte) + ciphertext+tag.
 */
class KeystoreCipher(private val alias: String = ALIAS) : SecretCipher {

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    override fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun decrypt(sealed: ByteArray): ByteArray {
        require(sealed.size > IV_SIZE) { "Data passphrase rusak" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed, 0, IV_SIZE))
        return cipher.doFinal(sealed, IV_SIZE, sealed.size - IV_SIZE)
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "wrathful_db_passphrase_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}

/**
 * Passphrase database: 32 byte acak, disimpan sebagai 64 karakter hex di [file] dalam keadaan
 * terenkripsi oleh [cipher]. Dibuat sekali, dipakai seumur instalasi. Tidak ada fallback
 * "buat baru kalau gagal dibaca": passphrase baru berarti database lama tak terbuka selamanya.
 */
class DatabasePassphrase(
    private val file: File,
    private val cipher: SecretCipher,
    private val random: SecureRandom = SecureRandom(),
) {
    fun getOrCreate(): String {
        if (file.exists()) return String(cipher.decrypt(file.readBytes()), Charsets.US_ASCII)
        val bytes = ByteArray(32).also(random::nextBytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        // Tulis ke file sementara lalu rename: file passphrase tidak pernah setengah jadi.
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeBytes(cipher.encrypt(hex.toByteArray(Charsets.US_ASCII)))
        check(tmp.renameTo(file)) { "Gagal menyimpan passphrase database" }
        return hex
    }

    companion object {
        /** Format raw key SQLCipher: kunci 256-bit dipakai langsung, tanpa PBKDF2. */
        fun rawKey(hex: String): String {
            require(hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' }) { "Kunci harus 64 digit hex" }
            return "x'$hex'"
        }
    }
}

object DatabaseFiles {
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /** File SQLite biasa diawali header tetap; file SQLCipher terlihat acak sejak byte pertama. */
    fun isPlaintext(db: File): Boolean {
        if (!db.exists() || db.length() < SQLITE_HEADER.size) return false
        val head = ByteArray(SQLITE_HEADER.size)
        db.inputStream().use { if (it.read(head) != head.size) return false }
        return head.contentEquals(SQLITE_HEADER)
    }

    fun sidecars(db: File): List<File> = listOf("-wal", "-shm", "-journal").map { File(db.path + it) }
}

/**
 * Mengenkripsi database polos yang sudah ada (pengguna versi sebelum M3) di tempat.
 * Langkah: buka file polos → ATTACH file baru dengan KEY → sqlcipher_export → salin user_version
 * → tukar file. File polos baru dihapus SETELAH file terenkripsi siap, jadi kegagalan di tengah
 * tidak pernah menghapus data.
 *
 * @return true kalau database siap dipakai dengan passphrase (sudah/berhasil dienkripsi atau belum ada).
 */
object PlaintextMigration {
    private const val TAG = "WrathfulDb"

    /** @param key kunci dalam format yang sama dengan yang dipakai Room (lihat [DatabasePassphrase.rawKey]). */
    fun encryptIfNeeded(db: File, key: String): Boolean {
        if (!DatabaseFiles.isPlaintext(db)) return true
        val target = File(db.path + ".encrypting")
        target.delete()
        return try {
            // CREATE_IF_NECESSARY dibutuhkan agar ATTACH boleh membuat file tujuan yang baru.
            val flags = net.zetetic.database.sqlcipher.SQLiteDatabase.OPEN_READWRITE or
                net.zetetic.database.sqlcipher.SQLiteDatabase.CREATE_IF_NECESSARY
            val plain = net.zetetic.database.sqlcipher.SQLiteDatabase.openDatabase(db.path, "", null, flags, null, null)
            try {
                val version = plain.version
                plain.execSQL("ATTACH DATABASE ? AS encrypted KEY ?", arrayOf<Any>(target.path, key))
                plain.rawExecSQL("SELECT sqlcipher_export('encrypted')")
                plain.execSQL("PRAGMA encrypted.user_version = $version")
                plain.execSQL("DETACH DATABASE encrypted")
            } finally {
                plain.close()
            }
            DatabaseFiles.sidecars(db).forEach { it.delete() }
            check(db.delete() && target.renameTo(db)) { "Gagal menukar file database" }
            Log.i(TAG, "Database dienkripsi dengan SQLCipher")
            true
        } catch (e: Exception) {
            // File polos dibiarkan utuh; dicoba lagi saat app dibuka berikutnya.
            Log.e(TAG, "Enkripsi database gagal, memakai file polos untuk sesi ini", e)
            target.delete()
            false
        }
    }
}
