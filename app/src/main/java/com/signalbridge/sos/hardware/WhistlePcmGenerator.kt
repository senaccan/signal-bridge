package com.signalbridge.sos.hardware

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 3–4 kHz bandında enkaz düdüğü sesi için saf Kotlin 16-bit PCM sinüs dalgası üreticisi.
 *
 * Hazır MP3 dosyası kullanmak yerine matematiksel olarak 3400 Hz -> 3800 Hz çift tonlu
 * darbeli acil düdük üretir; böylece dosya boyutu sıfırdır ve birim testleriyle doğrulanabilir.
 */
object WhistlePcmGenerator {

    const val SAMPLE_RATE_HZ = 44_100
    const val LOW_FREQ_HZ = 3_400.0
    const val HIGH_FREQ_HZ = 3_800.0
    const val SEGMENT_DURATION_MS = 300
    const val SILENCE_DURATION_MS = 400
    const val FADE_MS = 8
    const val AMPLITUDE = 0.85

    fun generateSineTone(
        frequencyHz: Double,
        durationMs: Int,
        sampleRateHz: Int = SAMPLE_RATE_HZ,
        fadeMs: Int = FADE_MS,
        amplitude: Double = AMPLITUDE
    ): ShortArray {
        val sampleCount = (sampleRateHz * durationMs) / 1000
        if (sampleCount <= 0) return ShortArray(0)

        val fadeSamples = ((sampleRateHz * fadeMs) / 1000).coerceAtMost(sampleCount / 2)
        return ShortArray(sampleCount) { i ->
            val envelope = when {
                fadeSamples > 0 && i < fadeSamples -> i.toDouble() / fadeSamples
                fadeSamples > 0 && i >= sampleCount - fadeSamples ->
                    (sampleCount - 1 - i).toDouble() / fadeSamples
                else -> 1.0
            }
            val raw = sin(2.0 * PI * frequencyHz * i / sampleRateHz) *
                amplitude * envelope * Short.MAX_VALUE
            raw.roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    /**
     * 1 saniyelik enkaz düdüğü döngüsü üretir:
     * 300 ms 3400 Hz + 300 ms 3800 Hz + 400 ms sessizlik (44.100 örnek).
     */
    fun generateRescueWhistleCycle(): ShortArray {
        val low = generateSineTone(LOW_FREQ_HZ, SEGMENT_DURATION_MS)
        val high = generateSineTone(HIGH_FREQ_HZ, SEGMENT_DURATION_MS)
        val silence = ShortArray((SAMPLE_RATE_HZ * SILENCE_DURATION_MS) / 1000)

        val cycle = ShortArray(low.size + high.size + silence.size)
        low.copyInto(cycle, destinationOffset = 0)
        high.copyInto(cycle, destinationOffset = low.size)
        silence.copyInto(cycle, destinationOffset = low.size + high.size)
        return cycle
    }
}
