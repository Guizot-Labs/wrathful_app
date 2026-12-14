package com.rinaldi.wrathful.feature.account

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.core.model.Accent
import com.rinaldi.wrathful.core.model.ThemeMode
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.data.preferences.UserPreferences
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.AppDataRepository
import com.rinaldi.wrathful.data.repository.TransferRepository
import com.rinaldi.wrathful.domain.ImportResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Pesan satu kali untuk snackbar. */
sealed interface AccountMessage {
    data class Exported(val count: Int) : AccountMessage
    data class Imported(val count: Int) : AccountMessage
    data object FileTooLarge : AccountMessage
    data object FileUnreadable : AccountMessage
    data object TooManyRows : AccountMessage
    data object NothingToImport : AccountMessage
}

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val transfer: TransferRepository,
    appData: AppDataRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val state: StateFlow<UserPreferences> = preferences.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    /** Mata uang utama hanya boleh diganti selama database kosong (angka lama tidak bisa dikonversi). */
    val hasData: StateFlow<Boolean> = appData.hasData.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private val _importPreview = MutableStateFlow<ImportResult?>(null)
    val importPreview: StateFlow<ImportResult?> = _importPreview.asStateFlow()

    private val _message = MutableStateFlow<AccountMessage?>(null)
    val message: StateFlow<AccountMessage?> = _message.asStateFlow()

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferences.setThemeMode(mode) }
    fun setAccent(accent: Accent) = viewModelScope.launch { preferences.setAccent(accent) }
    fun setHideAmounts(hidden: Boolean) = viewModelScope.launch { preferences.setHideAmounts(hidden) }
    fun setBudgetStartDay(day: Int) = viewModelScope.launch { preferences.setBudgetStartDay(day) }
    fun setBillReminders(enabled: Boolean) = viewModelScope.launch { preferences.setBillReminders(enabled) }
    fun setAppLock(enabled: Boolean) = viewModelScope.launch { preferences.setAppLock(enabled) }
    fun setStartTab(id: String) = viewModelScope.launch { preferences.setStartTab(id) }
    fun setMainCurrency(currency: Currency) = viewModelScope.launch {
        if (!hasData.value) preferences.setMainCurrency(currency)
    }

    fun consumeMessage() { _message.value = null }

    fun export(uri: Uri) = viewModelScope.launch {
        val export = transfer.exportCsv()
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(export.csv.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
        }
        _message.value = if (ok) AccountMessage.Exported(export.count) else AccountMessage.FileUnreadable
    }

    fun previewImport(uri: Uri) = viewModelScope.launch {
        val text = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)!!.use { input -> readLimited(input, MAX_IMPORT_BYTES) }
                    ?.let { String(it, Charsets.UTF_8) }
            }
        }
        val content = text.getOrNull()
        when {
            text.isFailure -> _message.value = AccountMessage.FileUnreadable
            content == null -> _message.value = AccountMessage.FileTooLarge
            else -> {
                val result = transfer.preview(content)
                when {
                    result.tooMany -> _message.value = AccountMessage.TooManyRows
                    result.entries.isEmpty() && result.errors.isEmpty() -> _message.value = AccountMessage.NothingToImport
                    else -> _importPreview.value = result
                }
            }
        }
    }

    fun confirmImport() = viewModelScope.launch {
        val preview = _importPreview.value ?: return@launch
        _importPreview.value = null
        val count = transfer.commit(preview.entries)
        _message.value = AccountMessage.Imported(count)
    }

    fun cancelImport() { _importPreview.value = null }

    private companion object {
        /** Baca paling banyak [limit] byte; null kalau berkas lebih besar (tidak dibaca seluruhnya). */
        fun readLimited(input: java.io.InputStream, limit: Int): ByteArray? {
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) return out.toByteArray()
                if (out.size() + n > limit) return null
                out.write(buffer, 0, n)
            }
        }

        /** 2 MB — cukup untuk ribuan transaksi, dan mencegah file raksasa memenuhi memori. */
        const val MAX_IMPORT_BYTES = 2 * 1024 * 1024
    }
}
