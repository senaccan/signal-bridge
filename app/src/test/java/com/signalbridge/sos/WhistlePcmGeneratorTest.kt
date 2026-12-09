package com.signalbridge.sos

import com.signalbridge.sos.hardware.WhistlePcmGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhistlePcmGeneratorTest {

    @Test
    fun rescueWhistleCycleHasExactOneSecondSampleCount() {
        val cycle = WhistlePcmGenerator.generateRescueWhistleCycle()
        assertEquals(WhistlePcmGenerator.SAMPLE_RATE_HZ, cycle.size)
    }

    @Test
    fun generatedTonesMatchTargetThreeToFourKilohertzFrequencies() {
        val lowTone = WhistlePcmGenerator.generateSineTone(
            frequencyHz = WhistlePcmGenerator.LOW_FREQ_HZ,
            durationMs = WhistlePcmGenerator.SEGMENT_DURATION_MS
        )
        val highTone = WhistlePcmGenerator.generateSineTone(
            frequencyHz = WhistlePcmGenerator.HIGH_FREQ_HZ,
            durationMs = WhistlePcmGenerator.SEGMENT_DURATION_MS
        )

        val estimatedLow = estimateFrequencyHz(lowTone, WhistlePcmGenerator.SAMPLE_RATE_HZ)
        val estimatedHigh = estimateFrequencyHz(highTone, WhistlePcmGenerator.SAMPLE_RATE_HZ)

        assertTrue("Expected 3400 Hz ±25 Hz, got $estimatedLow", estimatedLow in 3375.0..3425.0)
        assertTrue("Expected 3800 Hz ±25 Hz, got $estimatedHigh", estimatedHigh in 3775.0..3825.0)
        assertTrue(estimatedLow in 3000.0..4000.0)
        assertTrue(estimatedHigh in 3000.0..4000.0)
    }

    @Test
    fun fadePreventsStartClickAndSilenceTailIsZero() {
        val tone = WhistlePcmGenerator.generateSineTone(
            frequencyHz = WhistlePcmGenerator.LOW_FREQ_HZ,
            durationMs = WhistlePcmGenerator.SEGMENT_DURATION_MS
        )
        assertEquals(0.toShort(), tone.first())
        val maxSample = tone.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("Peak amplitude should be strong (>20000), got $maxSample", maxSample > 20_000)

        val cycle = WhistlePcmGenerator.generateRescueWhistleCycle()
        val silenceStart = (WhistlePcmGenerator.SAMPLE_RATE_HZ *
            (WhistlePcmGenerator.SEGMENT_DURATION_MS * 2)) / 1000
        for (i in silenceStart until cycle.size) {
            assertEquals("Silence sample at $i must be 0", 0.toShort(), cycle[i])
        }
    }

    private fun estimateFrequencyHz(samples: ShortArray, sampleRateHz: Int): Double {
        val start = 2_000
        val end = samples.size - 2_000
        var crossings = 0
        for (i in start + 1 until end) {
            if (samples[i - 1] <= 0 && samples[i] > 0) {
                crossings++
            }
        }
        val durationSeconds = (end - start).toDouble() / sampleRateHz
        return crossings / durationSeconds
    }
}
