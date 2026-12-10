package com.signalbridge.kit.data

import android.content.Context
import com.signalbridge.kit.ReadinessCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hane kişi sayısı ayarı (Modül B).
 *
 * Bu değer ortak sözleşmede (KitRepository) yer almadığı için B'nin kendi paketinde tutulur.
 * SharedPreferences'a yazılır (uygulama kapanınca kaybolmaz) ve bir StateFlow olarak yayınlanır;
 * böylece kişi sayısı değişince hazırlık puanı kendiliğinden yeniden hesaplanır.
 * Tek bir örnek (singleton) kullanılır ki repository ve ekran aynı değeri görsün.
 */
class HouseholdSettings private constructor(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _householdSize = MutableStateFlow(
        prefs.getInt(KEY_HOUSEHOLD_SIZE, DEFAULT_SIZE)
            .coerceIn(ReadinessCalculator.MIN_HOUSEHOLD, ReadinessCalculator.MAX_HOUSEHOLD)
    )
    val householdSize: StateFlow<Int> = _householdSize.asStateFlow()

    fun setHouseholdSize(size: Int) {
        val safe = size.coerceIn(ReadinessCalculator.MIN_HOUSEHOLD, ReadinessCalculator.MAX_HOUSEHOLD)
        prefs.edit().putInt(KEY_HOUSEHOLD_SIZE, safe).apply()
        _householdSize.value = safe
    }

    companion object {
        private const val PREFS_NAME = "kit_settings"
        private const val KEY_HOUSEHOLD_SIZE = "household_size"
        private const val DEFAULT_SIZE = 2

        @Volatile
        private var instance: HouseholdSettings? = null

        fun get(context: Context): HouseholdSettings =
            instance ?: synchronized(this) {
                instance ?: HouseholdSettings(context).also { instance = it }
            }
    }
}
