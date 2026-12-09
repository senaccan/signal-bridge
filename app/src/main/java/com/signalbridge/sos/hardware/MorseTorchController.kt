package com.signalbridge.sos.hardware

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Mors fener kontrolcüsünün anlık durumu (donanım + görsel gösterge için).
 */
data class MorseTorchState(
    val isRunning: Boolean = false,
    val lightOn: Boolean = false,
    val currentLetter: String = "",
    val currentSymbol: String = "",
    val hasFlashHardware: Boolean = false,
    val errorMessage: String? = null
)

/**
 * CameraManager üzerinden arka flaşla ··· — — — ··· (SOS) ritmi üreten kontrolcü (D modülü).
 *
 * API 23+ cihazlarda setTorchMode için CAMERA izni gerekmez.
 * Flaşı olmayan cihaz veya emülatörlerde çökmeden yalnızca state (görsel sinyal) güncellenir.
 */
class MorseTorchController(context: Context) {

    private val cameraManager: CameraManager? =
        context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val flashCameraId: String? = resolveFlashCameraId(cameraManager)

    val hasFlashHardware: Boolean = flashCameraId != null

    private val _state = MutableStateFlow(MorseTorchState(hasFlashHardware = hasFlashHardware))
    val state: StateFlow<MorseTorchState> = _state.asStateFlow()

    private var job: Job? = null

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return

        _state.value = _state.value.copy(
            isRunning = true,
            errorMessage = null
        )

        job = scope.launch(Dispatchers.Default) {
            try {
                while (isActive) {
                    for (step in MorseSignalPattern.sosSteps) {
                        if (!isActive) break
                        _state.value = _state.value.copy(
                            isRunning = true,
                            lightOn = step.lightOn,
                            currentLetter = step.letter,
                            currentSymbol = step.symbol
                        )
                        setTorchSafe(step.lightOn)
                        delay(step.durationMillis)
                    }
                }
            } finally {
                setTorchSafe(false)
                _state.value = MorseTorchState(
                    isRunning = false,
                    lightOn = false,
                    currentLetter = "",
                    currentSymbol = "",
                    hasFlashHardware = hasFlashHardware,
                    errorMessage = _state.value.errorMessage
                )
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        setTorchSafe(false)
        _state.value = MorseTorchState(
            isRunning = false,
            lightOn = false,
            currentLetter = "",
            currentSymbol = "",
            hasFlashHardware = hasFlashHardware,
            errorMessage = null
        )
    }

    private fun setTorchSafe(enabled: Boolean) {
        val manager = cameraManager ?: return
        val cameraId = flashCameraId ?: return
        runCatching {
            manager.setTorchMode(cameraId, enabled)
        }.onFailure { error ->
            if (enabled) {
                _state.value = _state.value.copy(
                    errorMessage = "Flaş kontrol edilemedi: ${error.localizedMessage ?: "donanım meşgul"}"
                )
            }
        }
    }

    private fun resolveFlashCameraId(manager: CameraManager?): String? {
        if (manager == null) return null
        return runCatching {
            var fallbackFlashId: String? = null
            for (id in manager.cameraIdList) {
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (!hasFlash) continue
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    return@runCatching id
                }
                if (fallbackFlashId == null) {
                    fallbackFlashId = id
                }
            }
            fallbackFlashId
        }.getOrNull()
    }
}
