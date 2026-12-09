package com.signalbridge.sos

import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.database.SosEventDao
import com.signalbridge.core.database.SosEventEntity
import com.signalbridge.sos.data.SosEventRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SosEventRepositoryTest {

    @Test
    fun recordStartCreatesEventWithLocationAndSignals() = runBlocking {
        val repo = SosEventRepository(FakeSosEventDao())
        val point = GeoPoint(latitude = 39.9043, longitude = 41.2679, accuracyMeters = 12f)

        val created = repo.recordStart(
            location = point,
            morseEnabled = true,
            whistleEnabled = false,
            note = "  İlk çağrı  ",
            timestampMillis = 1_000L
        )

        val list = repo.observeAll().first()
        assertEquals(1, list.size)
        assertTrue(created.id > 0L)
        assertEquals(39.9043, list.first().latitude ?: 0.0, 0.0001)
        assertEquals(41.2679, list.first().longitude ?: 0.0, 0.0001)
        assertEquals(12f, list.first().accuracyMeters ?: 0f, 0.01f)
        assertEquals("İlk çağrı", list.first().note)
        assertTrue(list.first().morseEnabled)
    }

    @Test
    fun finishEventUpdateNoteAndUpdateSignalsModifyExistingRecord() = runBlocking {
        val repo = SosEventRepository(FakeSosEventDao())
        val created = repo.recordStart(
            location = null,
            morseEnabled = true,
            whistleEnabled = false,
            timestampMillis = 2_000L
        )

        val withBothSignals = repo.updateSignals(created, morseEnabled = true, whistleEnabled = true)
        val finished = repo.finishEvent(withBothSignals, durationSeconds = 42)
        repo.updateNote(finished, "  2. kat batı cephe  ")

        val list = repo.observeAll().first()
        assertEquals(1, list.size)
        assertEquals(42, list.first().durationSeconds)
        assertTrue(list.first().morseEnabled)
        assertTrue(list.first().whistleEnabled)
        assertEquals("2. kat batı cephe", list.first().note)

        val clamped = repo.finishEvent(list.first(), durationSeconds = -5)
        assertEquals(0, clamped.durationSeconds)
    }

    @Test
    fun deleteByIdAndClearAllRemoveRecords() = runBlocking {
        val repo = SosEventRepository(FakeSosEventDao())
        val first = repo.recordStart(null, morseEnabled = true, whistleEnabled = false, timestampMillis = 1_000L)
        val second = repo.recordStart(null, morseEnabled = false, whistleEnabled = true, timestampMillis = 2_000L)

        assertEquals(listOf(second.id, first.id), repo.observeAll().first().map { it.id })

        repo.deleteById(first.id)
        assertEquals(listOf(second.id), repo.observeAll().first().map { it.id })

        repo.clearAll()
        assertTrue(repo.observeAll().first().isEmpty())
    }

    private class FakeSosEventDao : SosEventDao {
        private var nextId = 1L
        private val items = MutableStateFlow<List<SosEventEntity>>(emptyList())

        override fun observeAll(): Flow<List<SosEventEntity>> =
            items.map { list -> list.sortedByDescending { it.timestampMillis } }

        override suspend fun upsert(event: SosEventEntity): Long {
            return if (event.id == 0L) {
                val id = nextId++
                items.value = items.value + event.copy(id = id)
                id
            } else {
                items.value = items.value.map { if (it.id == event.id) event else it }
                event.id
            }
        }

        override suspend fun delete(event: SosEventEntity) {
            items.value = items.value.filterNot { it.id == event.id }
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }
    }
}
