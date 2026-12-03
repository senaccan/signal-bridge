package com.signalbridge.core.fake

import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.contracts.MessageLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/**
 * Bellekte tutulan mesaj günlüğü. Uygulama kapanınca sıfırlanır.
 * A'nın AppDatabase'i hazır olunca Room tabanlı gerçek uygulama bunun yerine geçecek.
 */
class FakeMessageLogRepository(
    private val maxEntries: Int = 200
) : MessageLogRepository {

    private val nextId = AtomicLong(1)
    private val entries = MutableStateFlow<List<MessageLogEntry>>(emptyList())

    override fun getAll(): Flow<List<MessageLogEntry>> = entries.asStateFlow()

    override suspend fun add(entry: MessageLogEntry) {
        val saved = entry.copy(id = nextId.getAndIncrement())
        entries.update { (listOf(saved) + it).take(maxEntries) }   // En yeni başta, en fazla 200 kayıt
    }

    override suspend fun update(entry: MessageLogEntry) {
        entries.update { list -> list.map { if (it.id == entry.id) entry else it } }
    }

    override suspend fun delete(entry: MessageLogEntry) {
        entries.update { list -> list.filterNot { it.id == entry.id } }
    }

    override suspend fun clear() {
        entries.value = emptyList()
    }
}
