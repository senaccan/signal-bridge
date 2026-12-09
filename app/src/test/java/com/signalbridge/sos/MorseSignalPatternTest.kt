package com.signalbridge.sos

import com.signalbridge.sos.hardware.MorseSignalPattern
import org.junit.Assert.assertEquals
import org.junit.Test

class MorseSignalPatternTest {

    @Test
    fun sosPatternHasNinePulsesWithCorrectDurations() {
        val onSteps = MorseSignalPattern.sosSteps.filter { it.lightOn }
        assertEquals(9, onSteps.size)
        assertEquals(
            listOf(200L, 200L, 200L, 600L, 600L, 600L, 200L, 200L, 200L),
            onSteps.map { it.durationMillis }
        )
    }

    @Test
    fun sosPatternHasCorrectLettersAndSymbols() {
        val onSteps = MorseSignalPattern.sosSteps.filter { it.lightOn }
        assertEquals(
            listOf("S", "S", "S", "O", "O", "O", "S", "S", "S"),
            onSteps.map { it.letter }
        )
        assertEquals(
            listOf("·", "·", "·", "—", "—", "—", "·", "·", "·"),
            onSteps.map { it.symbol }
        )
    }

    @Test
    fun sosPatternHasStandardGapsAndTotalDuration() {
        val offDurations = MorseSignalPattern.sosSteps.filterNot { it.lightOn }.map { it.durationMillis }
        assertEquals(
            listOf(200L, 200L, 600L, 200L, 200L, 600L, 200L, 200L, 1400L),
            offDurations
        )
        assertEquals(6800L, MorseSignalPattern.totalCycleMillis)
    }
}
