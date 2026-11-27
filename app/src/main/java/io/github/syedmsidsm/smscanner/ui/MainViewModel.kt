package io.github.syedmsidsm.smscanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.syedmsidsm.smscanner.data.files.ScanSession
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.security.CrashReportStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val loaded: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val pendingCrashReport: String? = null,
    val unfinishedSession: ScanSession? = null,
    val showUnfinishedPrompt: Boolean = false,
)

class MainViewModel(
    private val settingsRepository: SettingsRepository,
    private val crashReportStore: CrashReportStore,
    private val scanSessionStore: ScanSessionStore,
    private val warmupDatabase: suspend () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val initialSettings = settingsRepository.settings.first()
            val (pendingCrash, unfinished) = withContext(Dispatchers.IO) {
                warmupDatabase()
                crashReportStore.readPendingReport() to scanSessionStore.findUnfinishedSession()
            }
            _uiState.value = MainUiState(
                loaded = true,
                settings = initialSettings,
                pendingCrashReport = pendingCrash,
                unfinishedSession = unfinished,
                showUnfinishedPrompt = unfinished != null,
            )
            settingsRepository.settings.collect { updated ->
                _uiState.update { it.copy(settings = updated) }
            }
        }
    }

    fun completeFirstRun(updateCheck: Boolean) {
        viewModelScope.launch {
            settingsRepository.completeFirstRun(updateCheck)
        }
    }

    fun dismissCrashReport() {
        _uiState.update { it.copy(pendingCrashReport = null) }
        viewModelScope.launch(Dispatchers.IO) {
            crashReportStore.clearPendingReport()
        }
    }

    fun dismissUnfinishedPrompt() {
        _uiState.update { it.copy(showUnfinishedPrompt = false) }
    }

    fun discardUnfinishedSession() {
        val id = _uiState.value.unfinishedSession?.sessionId
        _uiState.update { it.copy(unfinishedSession = null, showUnfinishedPrompt = false) }
        if (id != null) {
            viewModelScope.launch(Dispatchers.IO) {
                scanSessionStore.discardSession(id)
            }
        }
    }

    fun refreshUnfinishedSession() {
        viewModelScope.launch {
            val unfinished = withContext(Dispatchers.IO) { scanSessionStore.findUnfinishedSession() }
            _uiState.update { it.copy(unfinishedSession = unfinished, showUnfinishedPrompt = false) }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MainViewModel(
                        settingsRepository = container.settingsRepository,
                        crashReportStore = container.crashReportStore,
                        scanSessionStore = container.scanSessionStore,
                        warmupDatabase = { container.database.tagDao().getAll() },
                    ) as T
            }
    }
}
