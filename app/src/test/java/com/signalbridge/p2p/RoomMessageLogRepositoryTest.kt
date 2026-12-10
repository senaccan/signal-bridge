package com.signalbridge.p2p

import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.MessageDirection
import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.database.MessageLogDao
import com.signalbridge.core.database.MessageLogEntity
import com.signalbridge.p2p.data.RoomMessageLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mesaj günlüğünün CRUD işlemlerini (ekle, listele, güncelle, sil) Room'un yerine
 * bellekte çalışan bir DAO ile doğrular.
 */
class RoomMessageLogRepositoryTest {

    private fun message(id: String, ts: Long, status: EmergencyStatus = EmergencyStatus.NEED_HELP) =
        EmergencyMessage(id = id, senderName = "Gönderen $id", status = status, timestampMillis = ts)

    @Test
    fun addListsNewestFirstAndKeepsDirection() = runBlocking {
        val repo = RoomMessageLogRepository(InMemoryMessageLogDao())

        repo.add(MessageLogEntry(MessageDirection.INCOMING, message("a", ts = 100)))
        repo.add(MessageLogEntry(MessageDirection.OUTGOING, message("b", ts = 200, status = EmergencyStatus.SAFE)))

        val list = repo.getAll().first()
        assertEquals(listOf("b", "a"), list.map { it.id })
        assertEquals(MessageDirection.OUTGOING, list[0].direction)
        assertEquals(MessageDirection.INCOMING, list[1].direction)
        assertEquals(EmergencyStatus.SAFE, list[0].message.status)
    }

    @Test
    fun sameMessageIdIsStoredOnlyOnce() = runBlocking {
        val repo = RoomMessageLogRepository(InMemoryMessageLogDao())
        val entry = MessageLogEntry(MessageDirection.INCOMING, message("tekrar", ts = 100))

        repo.add(entry)
        repo.add(entry)   // Aynı mesaj ikinci kez geldi

        assertEquals(1, repo.getAll().first().size)
    }

    @Test
    fun updateMarksHandled() = runBlocking {
        val repo = RoomMessageLogRepository(InMemoryMessageLogDao())
        val entry = MessageLogEntry(MessageDirection.INCOMING, message("a", ts = 100))
        repo.add(entry)
        assertFalse(repo.getAll().first().single().handled)

        repo.update(entry.copy(handled = true))

        assertTrue(repo.getAll().first().single().handled)
    }

    @Test
    fun deleteRemovesOnlyThatEntryAndClearRemovesAll() = runBlocking {
        val repo = RoomMessageLogRepository(InMemoryMessageLogDao())
        val a = MessageLogEntry(MessageDirection.INCOMING, message("a", ts = 100))
        val b = MessageLogEntry(MessageDirection.INCOMING, message("b", ts = 200))
        repo.add(a)
        repo.add(b)

        repo.delete(a)
        assertEquals(listOf("b"), repo.getAll().first().map { it.id })

        repo.clear()
        assertTrue(repo.getAll().first().isEmpty())
    }
}

/** Room yerine bellekte çalışan DAO; sorguların davranışını taklit eder. */
private class InMemoryMessageLogDao : MessageLogDao {
    private val rows = MutableStateFlow<List<MessageLogEntity>>(emptyList())

    override fun observeAll(): Flow<List<MessageLogEntity>> =
        rows.map { list -> list.sortedByDescending { it.timestampMillis } }

    override fun observeLatest(): Flow<MessageLogEntity?> =
        observeAll().map { it.firstOrNull() }

    override suspend fun upsert(message: MessageLogEntity) {
        rows.value = rows.value.filterNot { it.id == message.id } + message
    }

    override suspend fun setHandled(id: String, handled: Boolean) {
        rows.value = rows.value.map { if (it.id == id) it.copy(handled = handled) else it }
    }

    override suspend fun delete(message: MessageLogEntity) {
        deleteById(message.id)
    }

    override suspend fun deleteById(id: String) {
        rows.value = rows.value.filterNot { it.id == id }
    }

    override suspend fun clearAll() {
        rows.value = emptyList()
    }
}
