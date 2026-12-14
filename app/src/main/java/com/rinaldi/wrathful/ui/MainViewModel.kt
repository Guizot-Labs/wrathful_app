package com.rinaldi.wrathful.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import com.rinaldi.wrathful.core.model.Accent
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.data.demo.DemoSeeder
import com.rinaldi.wrathful.data.preferences.UserPreferences
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.AppDataRepository
import com.rinaldi.wrathful.work.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface MainUiState {
    data object Loading : MainUiState
    data class Ready(val preferences: UserPreferences) : MainUiState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val appData: AppDataRepository,
    private val demo: DemoSeeder,
    scheduler: WorkScheduler,
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = preferencesRepository.preferences
        .map { p ->
            // Pengguna lama (sebelum ada onboarding) yang sudah punya data tidak dipaksa onboarding.
            if (!p.onboardingDone && appData.hasAnyData()) {
                preferencesRepository.setOnboardingDone(true)
                MainUiState.Loading
            } else {
                MainUiState.Ready(p)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState.Loading)

    /** null = belum tahu (preferensi belum terbaca). */
    private val _locked = MutableStateFlow<Boolean?>(null)
    val locked: StateFlow<Boolean?> = _locked.asStateFlow()
    private var stoppedAt: Long? = null

    /** Tujuan pertama setelah onboarding (mis. form kartu), dikonsumsi sekali oleh shell. */
    private val _pendingDestination = MutableStateFlow<NavKey?>(null)
    val pendingDestination: StateFlow<NavKey?> = _pendingDestination.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    init {
        scheduler.ensureSnapshots()
        viewModelScope.launch {
            preferencesRepository.preferences.map { it.billReminders }.distinctUntilChanged()
                .collect { scheduler.setBillReminders(it) }
        }
        // Proses baru: terkunci kalau kunci app aktif.
        viewModelScope.launch { _locked.value = preferencesRepository.preferences.first().appLock }
    }

    fun onAppStopped() { stoppedAt = SystemClock.elapsedRealtime() }

    /** Kembali dari background: kunci lagi kalau sudah lewat masa tenggang. */
    fun onAppStarted() {
        val since = stoppedAt ?: return
        stoppedAt = null
        val prefs = (uiState.value as? MainUiState.Ready)?.preferences ?: return
        if (prefs.appLock && SystemClock.elapsedRealtime() - since > LOCK_GRACE_MS) _locked.value = true
    }

    fun unlock() { _locked.value = false }

    fun toggleHideAmounts() {
        val current = (uiState.value as? MainUiState.Ready)?.preferences?.hideAmounts ?: return
        viewModelScope.launch { preferencesRepository.setHideAmounts(!current) }
    }

    fun finishOnboarding(currency: Currency, accent: Accent, next: NavKey?) = viewModelScope.launch {
        preferencesRepository.setMainCurrency(currency)
        preferencesRepository.setAccent(accent)
        _pendingDestination.value = next
        preferencesRepository.setOnboardingDone(true)
    }

    /** Aksen diterapkan langsung saat onboarding, supaya pengguna melihat hasilnya. */
    fun previewAccent(accent: Accent) = viewModelScope.launch { preferencesRepository.setAccent(accent) }

    fun consumePendingDestination() { _pendingDestination.value = null }

    /** Dibuka dari luar app (mis. notifikasi "transaksi perlu dicek"). */
    fun openDestination(key: NavKey) { _pendingDestination.value = key }

    fun startDemo() = viewModelScope.launch {
        _busy.value = true
        try { demo.seed() } finally { _busy.value = false }
    }

    fun exitDemo() = viewModelScope.launch {
        _busy.value = true
        try { appData.wipeAll() } finally { _busy.value = false }
    }

    private companion object {
        const val LOCK_GRACE_MS = 30_000L
    }
}
