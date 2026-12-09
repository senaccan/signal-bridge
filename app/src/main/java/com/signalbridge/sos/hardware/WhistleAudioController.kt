package com.signalbridge.sos.hardware

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 3–4 kHz enkaz düdüğü ses kontrolcüsünün anlık durumu.
 */
data class WhistleState(
    val isRunning: Boolean = false,
    val frequencyLabel: String = "3.4 – 3.8 kHz",
    val errorMessage: String? = null
)

/**
 * AudioTrack (USAGE_ALARM) ile 3.4–3.8 kHz darbeli enkaz düdüğü çalan kontrolcü (D modülü).
 *
 * Küçük parçalar halinde yazarak stop() çağrıldığında ~50 ms içinde sesi keser ve
 * try/finally içinde AudioTrack kaynağını güvenle serbest bırakır.
 */
class WhistleAudioController {

    private val cycleSamples: ShortArray by lazy {
        WhistlePcmGenerator.generateRescueWhistleCycle()
    }

    private val _state = MutableStateFlow(WhistleState())
    val state: StateFlow<WhistleState> = _state.asStateFlow()

    private var job: Job? = null

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return

        _state.value = WhistleState(isRunning = true, errorMessage = null)

        job = scope.launch(Dispatchers.Default) {
            var track: AudioTrack? = null
            try {
                val minBuffer = AudioTrack.getMinBufferSize(
                    WhistlePcmGenerator.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferBytes = maxOf(minBuffer, CHUNK_SAMPLES * 4)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(WhistlePcmGenerator.SAMPLE_RATE_HZ)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()

                var offset = 0
                while (isActive) {
                    val count = minOf(CHUNK_SAMPLES, cycleSamples.size - offset)
                    val written = track.write(cycleSamples, offset, count)
                    if (written < 0) break
                    offset += count
                    if (offset >= cycleSamples.size) {
                        offset = 0
                    }
                }
            } catch (error: Throwable) {
                _state.value = WhistleState(
                    isRunning = false,
                    errorMessage = "Düdük sesi başlatılamadı: ${error.localizedMessage ?: "ses hatası"}"
                )
            } finally {
                runCatching { track?.pause() }
                runCatching { track?.flush() }
                runCatching { track?.stop() }
                runCatching { track?.release() }
                _state.value = _state.value.copy(isRunning = false)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _state.value = WhistleState(isRunning = false, errorMessage = null)
    }

    private companion object {
        const val CHUNK_SAMPLES = 2_205 // 44.1 kHz'de ~50 ms
    }
}
