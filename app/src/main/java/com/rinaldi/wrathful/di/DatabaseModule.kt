package com.rinaldi.wrathful.di

import android.content.Context
import androidx.room.Room
import com.rinaldi.wrathful.data.db.Migrations
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.security.DatabasePassphrase
import com.rinaldi.wrathful.data.db.security.KeystoreCipher
import com.rinaldi.wrathful.data.db.security.PlaintextMigration
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /**
     * Database terenkripsi SQLCipher. Passphrase dibuat sekali dan dibungkus kunci Keystore
     * (lihat DatabaseSecurity.kt). Database polos dari versi lama dienkripsi di tempat dulu.
     */
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): WrathfulDatabase {
        System.loadLibrary("sqlcipher")
        val hex = DatabasePassphrase(File(context.noBackupFilesDir, "db_passphrase.bin"), KeystoreCipher()).getOrCreate()
        // Raw key (x'…'): kunci sudah 32 byte acak, jadi PBKDF2 SQLCipher (±0,5 dtk per koneksi)
        // tidak menambah keamanan — hanya memperlambat setiap pembukaan koneksi.
        val key = DatabasePassphrase.rawKey(hex)
        val dbFile = context.getDatabasePath(WrathfulDatabase.NAME)
        val encrypted = PlaintextMigration.encryptIfNeeded(dbFile, key)

        val builder = Room.databaseBuilder(context, WrathfulDatabase::class.java, WrathfulDatabase.NAME)
            .addMigrations(*Migrations.ALL)
        // Kalau enkripsi file lama gagal, sesi ini tetap membuka file polos (tanpa kehilangan data)
        // dan enkripsi dicoba ulang saat app dibuka berikutnya.
        if (encrypted) builder.openHelperFactory(SupportOpenHelperFactory(key.toByteArray(Charsets.US_ASCII)))
        return builder.build()
    }

    @Provides fun provideCardDao(db: WrathfulDatabase) = db.cardDao()
    @Provides fun provideSpendingDao(db: WrathfulDatabase) = db.spendingDao()
    @Provides fun provideBillDao(db: WrathfulDatabase) = db.billDao()
    @Provides fun provideBudgetDao(db: WrathfulDatabase) = db.budgetDao()
    @Provides fun provideAssetDao(db: WrathfulDatabase) = db.assetDao()

    /** Jam yang bisa diganti di test. Zona = zona perangkat saat dipanggil. */
    @Provides fun provideClock(): Clock = Clock.systemDefaultZone()
}
