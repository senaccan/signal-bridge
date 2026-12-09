package com.signalbridge.sos.data

import android.content.Context
import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.database.AppDatabase
import com.signalbridge.core.database.SosEventDao
import com.signalbridge.core.database.SosEventEntity
import kotlinx.coroutines.flow.Flow

/**
 * SOS aktivasyon geçmişi için Room CRUD deposu (D modülü).
 *
 * - Create: SOS başlatıldığında tarih/saat, GPS koordinatı ve aktif sinyal bayraklarıyla kayıt açar.
 * - Read: Tüm kayıtları en yeni en üstte olacak şekilde Flow olarak gözlemler.
 * - Update: SOS kapatılınca süreyi (durationSeconds), sinyal bayraklarını ve kullanıcı notunu günceller.
 * - Delete: Tek kaydı veya tüm geçmişi siler.
 */
class SosEventRepository(private val dao: SosEventDao) {

    constructor(context: Context) : this(AppDatabase.getInstance(context).sosEventDao())

    fun observeAll(): Flow<List<SosEventEntity>> = dao.observeAll()

    suspend fun recordStart(
        location: GeoPoint?,
        morseEnabled: Boolean,
        whistleEnabled: Boolean,
        note: String = "",
        timestampMillis: Long = System.currentTimeMillis()
    ): SosEventEntity {
        val entity = SosEventEntity(
            timestampMillis = timestampMillis,
            latitude = location?.latitude,
            longitude = location?.longitude,
            accuracyMeters = location?.accuracyMeters,
            durationSeconds = 0,
            morseEnabled = morseEnabled,
            whistleEnabled = whistleEnabled,
            note = note.trim()
        )
        val generatedId = dao.upsert(entity)
        return entity.copy(id = generatedId)
    }

    suspend fun updateSignals(
        event: SosEventEntity,
        morseEnabled: Boolean,
        whistleEnabled: Boolean
    ): SosEventEntity {
        val updated = event.copy(
            morseEnabled = morseEnabled,
            whistleEnabled = whistleEnabled
        )
        dao.upsert(updated)
        return updated
    }

    suspend fun finishEvent(event: SosEventEntity, durationSeconds: Int): SosEventEntity {
        val updated = event.copy(durationSeconds = durationSeconds.coerceAtLeast(0))
        dao.upsert(updated)
        return updated
    }

    suspend fun updateNote(event: SosEventEntity, note: String): SosEventEntity {
        val updated = event.copy(note = note.trim())
        dao.upsert(updated)
        return updated
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
