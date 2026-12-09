package com.signalbridge.sos.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.contracts.MedicalCard
import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.database.SosEventEntity
import com.signalbridge.core.di.AppContainer
import com.signalbridge.p2p.P2pHub
import com.signalbridge.sos.data.SosEventRepository
import com.signalbridge.sos.hardware.MorseTorchController
import com.signalbridge.sos.hardware.MorseTorchState
import com.signalbridge.sos.hardware.WhistleAudioController
import com.signalbridge.sos.hardware.WhistleState
import com.signalbridge.sos.location.FusedLocationProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SosUiState(
    val isSosActive: Boolean = false,
    val elapsedSeconds: Int = 0,
    val morseSelected: Boolean = true,
    val whistleSelected: Boolean = true,
    val dimOnStartSelected: Boolean = false,
    val isDimOverlayActive: Boolean = false,
    val torchState: MorseTorchState = MorseTorchState(),
    val whistleState: WhistleState = WhistleState(),
    val hasLocationPermission: Boolean = false,
    val isLoadingLocation: Boolean = false,
    val lastLocation: GeoPoint? = null,
    val readinessScore: Int = 0,
    val latestMessage: MessageLogEntry? = null,
    val medicalCard: MedicalCard? = null,
    val sosHistory: List<SosEventEntity> = emptyList(),
    val statusMessage: String? = null
)

/**
 * D modülü ana ekranı ve Tek Tuş SOS durum yöneticisi.
 *
 * Mors fener, 3–4 kHz düdük, ekran karartma, GPS konum sağlayıcı,
 * Room SOS geçmişi ve diğer modüllerin Dashboard özetlerini tek noktadan yönetir.
 */
class SosViewModel(context: Context) : ViewModel() {

    private val appContext = context.applicationContext
    private val sosRepository = SosEventRepository(appContext)
    private val torchController = MorseTorchController(appContext)
    private val whistleController = WhistleAudioController()

    private val _uiState = MutableStateFlow(
        SosUiState(
            hasLocationPermission = FusedLocationProvider.hasLocationPermission(appContext),
            torchState = torchController.state.value
        )
    )
    val uiState: StateFlow<SosUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var activeSessionStartMillis: Long? = null
    private var activeRecordJob: Job? = null
    private var activeSosEvent: SosEventEntity? = null

    init {
        viewModelScope.launch {
            torchController.state.collect { torch ->
                _uiState.update { it.copy(torchState = torch) }
            }
        }
        viewModelScope.launch {
            whistleController.state.collect { whistle ->
                _uiState.update { it.copy(whistleState = whistle) }
            }
        }
        viewModelScope.launch {
            AppContainer.kitRepository.readinessScore().collect { score ->
                _uiState.update { it.copy(readinessScore = score) }
            }
        }
        viewModelScope.launch {
            AppContainer.messageLogRepository.getAll().collect { list ->
                _uiState.update { it.copy(latestMessage = list.firstOrNull()) }
            }
        }
        viewModelScope.launch {
            AppContainer.medicalCardRepository.getCard().collect { card ->
                _uiState.update { it.copy(medicalCard = card) }
            }
        }
        viewModelScope.launch {
            sosRepository.observeAll().collect { history ->
                _uiState.update { it.copy(sosHistory = history) }
            }
        }

        if (_uiState.value.hasLocationPermission) {
            refreshLocation()
        }
    }

    fun toggleSos() {
        if (_uiState.value.isSosActive) {
            stopSos()
        } else {
            startSos()
        }
    }

    private fun startSos() {
        val current = _uiState.value
        val useMorse = if (!current.morseSelected && !current.whistleSelected) true else current.morseSelected
        val useWhistle = current.whistleSelected
        val autoEnabledNote = if (!current.morseSelected && !current.whistleSelected) {
            "Mors flaş otomatik açıldı • SOS kaydedildi"
        } else {
            "SOS başlatıldı ve geçmişe kaydedildi"
        }

        val startedAt = System.currentTimeMillis()
        activeSessionStartMillis = startedAt

        if (useMorse) torchController.start(viewModelScope)
        if (useWhistle) whistleController.start(viewModelScope)

        _uiState.update {
            it.copy(
                isSosActive = true,
                elapsedSeconds = 0,
                morseSelected = useMorse,
                isDimOverlayActive = it.dimOnStartSelected,
                statusMessage = autoEnabledNote
            )
        }

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val sec = ((System.currentTimeMillis() - startedAt) / 1000L).toInt().coerceAtLeast(0)
                _uiState.update { it.copy(elapsedSeconds = sec) }
            }
        }

        activeRecordJob = viewModelScope.launch {
            val loc = runCatching { AppContainer.locationProvider.lastKnown() }.getOrNull()
                ?: _uiState.value.lastLocation
            if (loc != null) {
                _uiState.update { it.copy(lastLocation = loc) }
            }
            activeSosEvent = sosRepository.recordStart(
                location = loc,
                morseEnabled = useMorse,
                whistleEnabled = useWhistle,
                timestampMillis = startedAt
            )
        }

        viewModelScope.launch {
            runCatching { P2pHub.sendStatus(EmergencyStatus.NEED_HELP) }
        }
    }

    fun stopSos() {
        timerJob?.cancel()
        timerJob = null
        torchController.stop()
        whistleController.stop()

        val startedAt = activeSessionStartMillis
        activeSessionStartMillis = null
        val durationSeconds = if (startedAt != null) {
            ((System.currentTimeMillis() - startedAt) / 1000L).toInt().coerceAtLeast(1)
        } else {
            _uiState.value.elapsedSeconds.coerceAtLeast(1)
        }

        val pendingJob = activeRecordJob
        activeRecordJob = null

        _uiState.update {
            it.copy(
                isSosActive = false,
                elapsedSeconds = 0,
                isDimOverlayActive = false,
                statusMessage = "SOS durduruldu ($durationSeconds sn)"
            )
        }

        viewModelScope.launch {
            pendingJob?.join()
            activeSosEvent?.let { event ->
                sosRepository.finishEvent(event, durationSeconds)
                activeSosEvent = null
            }
        }
    }

    fun setMorseSelected(enabled: Boolean) {
        _uiState.update { it.copy(morseSelected = enabled) }
        val current = _uiState.value
        if (!current.isSosActive) return

        if (enabled) {
            torchController.start(viewModelScope)
            syncActiveSignals(morseEnabled = true, whistleEnabled = current.whistleSelected)
        } else {
            torchController.stop()
            if (!current.whistleSelected) {
                stopSos()
            }
        }
    }

    fun setWhistleSelected(enabled: Boolean) {
        _uiState.update { it.copy(whistleSelected = enabled) }
        val current = _uiState.value
        if (!current.isSosActive) return

        if (enabled) {
            whistleController.start(viewModelScope)
            syncActiveSignals(morseEnabled = current.morseSelected, whistleEnabled = true)
        } else {
            whistleController.stop()
            if (!current.morseSelected) {
                stopSos()
            }
        }
    }

    fun setDimOnStartSelected(enabled: Boolean) {
        _uiState.update {
            it.copy(
                dimOnStartSelected = enabled,
                isDimOverlayActive = if (it.isSosActive) enabled else it.isDimOverlayActive
            )
        }
    }

    fun setDimOverlayActive(active: Boolean) {
        _uiState.update { it.copy(isDimOverlayActive = active) }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        val hasPerm = granted || FusedLocationProvider.hasLocationPermission(appContext)
        _uiState.update { it.copy(hasLocationPermission = hasPerm) }
        if (hasPerm) {
            refreshLocation()
        } else {
            _uiState.update { it.copy(statusMessage = "Konum izni verilmedi") }
        }
    }

    fun refreshLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLocation = true) }
            val location = runCatching { AppContainer.locationProvider.lastKnown() }.getOrNull()
            _uiState.update {
                it.copy(
                    isLoadingLocation = false,
                    lastLocation = location ?: it.lastLocation
                )
            }
        }
    }

    fun updateEventNote(event: SosEventEntity, note: String) {
        viewModelScope.launch {
            sosRepository.updateNote(event, note)
            _uiState.update { it.copy(statusMessage = "SOS notu güncellendi") }
        }
    }

    fun deleteEvent(id: Long) {
        viewModelScope.launch {
            sosRepository.deleteById(id)
            _uiState.update { it.copy(statusMessage = "SOS kaydı silindi") }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            sosRepository.clearAll()
            _uiState.update { it.copy(statusMessage = "SOS geçmişi temizlendi") }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun syncActiveSignals(morseEnabled: Boolean, whistleEnabled: Boolean) {
        val pendingJob = activeRecordJob
        viewModelScope.launch {
            pendingJob?.join()
            activeSosEvent?.let { event ->
                activeSosEvent = sosRepository.updateSignals(
                    event = event,
                    morseEnabled = event.morseEnabled || morseEnabled,
                    whistleEnabled = event.whistleEnabled || whistleEnabled
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        torchController.stop()
        whistleController.stop()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SosViewModel(context.applicationContext) as T
    }
}
