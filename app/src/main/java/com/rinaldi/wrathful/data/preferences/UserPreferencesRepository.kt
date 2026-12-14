package com.rinaldi.wrathful.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.rinaldi.wrathful.core.model.Accent
import com.rinaldi.wrathful.core.model.ThemeMode
import com.rinaldi.wrathful.core.money.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Preferensi tingkat perangkat — tidak ikut sync nanti (sama seperti mata uang utama di spec §3.2). */
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.Default,
    val accent: Accent = Accent.Default,
    val hideAmounts: Boolean = false,
    val mainCurrency: Currency = Currency.Default,
    /** Tanggal mulai siklus budget: 1 = bulan kalender, selain itu tanggal gajian. */
    val budgetStartDay: Int = 1,
    /** Pengingat tagihan lewat notifikasi (butuh izin POST_NOTIFICATIONS di Android 13+). */
    val billReminders: Boolean = false,
    /** Onboarding sudah dilewati/diselesaikan. */
    val onboardingDone: Boolean = false,
    /** Database berisi data contoh (bukan data pengguna); bisa dihapus total. */
    val demoMode: Boolean = false,
    /** Kunci app dengan biometrik/kunci layar perangkat. */
    val appLock: Boolean = false,
    /** Tab yang dibuka saat app dijalankan (key [com.rinaldi.wrathful.ui.TopLevelDestination]). */
    val startTab: String = "overview",
    /**
     * Urutan & visibilitas tile Ringkasan: key tile berurutan, yang tersembunyi diawali "-".
     * Kosong = bawaan (semua tampil, urutan default).
     */
    val overviewTiles: List<String> = emptyList(),
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val preferences: Flow<UserPreferences> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            UserPreferences(
                themeMode = ThemeMode.fromKey(p[Keys.THEME]),
                accent = Accent.fromKey(p[Keys.ACCENT]),
                hideAmounts = p[Keys.HIDE_AMOUNTS] ?: false,
                mainCurrency = Currency.fromCode(p[Keys.MAIN_CURRENCY]),
                budgetStartDay = (p[Keys.BUDGET_START_DAY] ?: 1).coerceIn(1, 31),
                billReminders = p[Keys.BILL_REMINDERS] ?: false,
                onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
                demoMode = p[Keys.DEMO_MODE] ?: false,
                appLock = p[Keys.APP_LOCK] ?: false,
                startTab = p[Keys.START_TAB] ?: "overview",
                overviewTiles = p[Keys.OVERVIEW_TILES]?.split(',')?.filter { it.isNotBlank() }.orEmpty(),
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit { it[Keys.THEME] = mode.key }
    suspend fun setAccent(accent: Accent) = dataStore.edit { it[Keys.ACCENT] = accent.key }
    suspend fun setHideAmounts(hidden: Boolean) = dataStore.edit { it[Keys.HIDE_AMOUNTS] = hidden }
    suspend fun setMainCurrency(currency: Currency) = dataStore.edit { it[Keys.MAIN_CURRENCY] = currency.code }
    suspend fun setBudgetStartDay(day: Int) = dataStore.edit { it[Keys.BUDGET_START_DAY] = day.coerceIn(1, 31) }
    suspend fun setBillReminders(enabled: Boolean) = dataStore.edit { it[Keys.BILL_REMINDERS] = enabled }
    suspend fun setOnboardingDone(done: Boolean) = dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    suspend fun setDemoMode(demo: Boolean) = dataStore.edit { it[Keys.DEMO_MODE] = demo }
    suspend fun setAppLock(enabled: Boolean) = dataStore.edit { it[Keys.APP_LOCK] = enabled }
    suspend fun setStartTab(key: String) = dataStore.edit { it[Keys.START_TAB] = key }
    suspend fun setOverviewTiles(keys: List<String>) = dataStore.edit { it[Keys.OVERVIEW_TILES] = keys.joinToString(",") }

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent")
        val HIDE_AMOUNTS = booleanPreferencesKey("hide_amounts")
        val MAIN_CURRENCY = stringPreferencesKey("main_currency")
        val BUDGET_START_DAY = intPreferencesKey("budget_start_day")
        val BILL_REMINDERS = booleanPreferencesKey("bill_reminders")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val START_TAB = stringPreferencesKey("start_tab")
        val OVERVIEW_TILES = stringPreferencesKey("overview_tiles")
    }
}
