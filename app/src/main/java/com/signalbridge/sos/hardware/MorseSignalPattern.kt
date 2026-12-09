package com.signalbridge.sos.hardware

/**
 * Mors sinyali zamanlama adımı.
 *
 * @property lightOn Fenerin açık (true) veya kapalı (false) olduğu durum.
 * @property durationMillis Bu adımın milisaniye cinsinden süresi.
 * @property letter Mevcut harf ("S", "O" veya harf/döngü boşluğunda "").
 * @property symbol Görsel gösterge sembolü ("·", "—" veya "").
 */
data class MorseStep(
    val lightOn: Boolean,
    val durationMillis: Long,
    val letter: String,
    val symbol: String
)

/**
 * Uluslararası Mors kodu zamanlama kurallarına göre SOS (··· — — — ···) dizisi.
 *
 * 1 birim = 200 ms:
 * - Nokta (·): 1 birim (200 ms)
 * - Çizgi (—): 3 birim (600 ms)
 * - Aynı harfteki semboller arası boşluk: 1 birim (200 ms)
 * - Harfler arası boşluk: 3 birim (600 ms)
 * - Döngü sonu bekleme: 7 birim (1400 ms)
 */
object MorseSignalPattern {

    const val UNIT_MILLIS = 200L
    const val DOT_MILLIS = UNIT_MILLIS
    const val DASH_MILLIS = UNIT_MILLIS * 3
    const val INTRA_SYMBOL_GAP_MILLIS = UNIT_MILLIS
    const val INTER_LETTER_GAP_MILLIS = UNIT_MILLIS * 3
    const val CYCLE_PAUSE_MILLIS = UNIT_MILLIS * 7

    val sosSteps: List<MorseStep> = buildList {
        // S (···)
        add(MorseStep(lightOn = true, durationMillis = DOT_MILLIS, letter = "S", symbol = "·"))
        add(MorseStep(lightOn = false, durationMillis = INTRA_SYMBOL_GAP_MILLIS, letter = "S", symbol = ""))
        add(MorseStep(lightOn = true, durationMillis = DOT_MILLIS, letter = "S", symbol = "·"))
        add(MorseStep(lightOn = false, durationMillis = INTRA_SYMBOL_GAP_MILLIS, letter = "S", symbol = ""))
        add(MorseStep(lightOn = true, durationMillis = DOT_MILLIS, letter = "S", symbol = "·"))
        add(MorseStep(lightOn = false, durationMillis = INTER_LETTER_GAP_MILLIS, letter = "", symbol = ""))

        // O (— — —)
        add(MorseStep(lightOn = true, durationMillis = DASH_MILLIS, letter = "O", symbol = "—"))
        add(MorseStep(lightOn = false, durationMillis = INTRA_SYMBOL_GAP_MILLIS, letter = "O", symbol = ""))
        add(MorseStep(lightOn = true, durationMillis = DASH_MILLIS, letter = "O", symbol = "—"))
        add(MorseStep(lightOn = false, durationMillis = INTRA_SYMBOL_GAP_MILLIS, letter = "O", symbol = ""))
        add(MorseStep(lightOn = true, durationMillis = DASH_MILLIS, letter = "O", symbol = "—"))
        add(MorseStep(lightOn = false, durationMillis = INTER_LETTER_GAP_MILLIS, letter = "", symbol = ""))

        // S (···) + döngü sonu boşluğu
        add(MorseStep(lightOn = true, durationMillis = DOT_MILLIS, letter = "S", symbol = "·"))
        add(MorseStep(lightOn = false, durationMillis = INTRA_SYMBOL_GAP_MILLIS, letter = "S", symbol = ""))
        add(MorseStep(lightOn = true, durationMillis = DOT_MILLIS, letter = "S", symbol = "·"))
        add(MorseStep(lightOn = false, durationMillis = INTRA_SYMBOL_GAP_MILLIS, letter = "S", symbol = ""))
        add(MorseStep(lightOn = true, durationMillis = DOT_MILLIS, letter = "S", symbol = "·"))
        add(MorseStep(lightOn = false, durationMillis = CYCLE_PAUSE_MILLIS, letter = "", symbol = ""))
    }

    val totalCycleMillis: Long = sosSteps.sumOf { it.durationMillis }
}
