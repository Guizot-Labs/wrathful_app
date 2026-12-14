package com.rinaldi.wrathful.data.repository

import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Operasi tingkat aplikasi atas seluruh data: status kosong dan hapus total. */
@Singleton
class AppDataRepository @Inject constructor(
    private val db: WrathfulDatabase,
    private val preferences: UserPreferencesRepository,
) {
    suspend fun hasAnyData(): Boolean = db.metaDao().liveRowCount() > 0

    val hasData: Flow<Boolean> = db.metaDao().observeLiveRowCount().map { it > 0 }.distinctUntilChanged()

    /**
     * Hapus SEMUA data (hard delete, bukan tombstone) lalu kembali ke onboarding. Hanya dipakai untuk
     * keluar dari mode demo: data contoh tidak pernah disinkronkan, jadi tidak perlu tombstone.
     */
    suspend fun wipeAll() {
        withContext(Dispatchers.IO) { db.clearAllTables() }
        preferences.setDemoMode(false)
        preferences.setOnboardingDone(false)
    }
}
