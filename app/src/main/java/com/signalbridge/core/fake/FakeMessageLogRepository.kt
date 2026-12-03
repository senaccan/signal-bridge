package com.signalbridge.core.fake

import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.contracts.MessageLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Bellekte tutulan mesaj günlüğü. Uygulama kapanınca sıfırlanır.
 * Gerçek uygulama: p2p/data/RoomMessageLogRepository (AppContainer'da USE_REAL_MESSAGE_LOG).
 * Room ile aynı davranır: kimlik mesajın UUID'si, aynı mesaj ikinci kez eklenirse eskisinin yerine geçer.
 */
class FakeMessageLogRepository(
    private val maxEntries: Int = 200
) : MessageLogRepository {

    private val entries = MutableStateFlow<List<MessageLogEntry>>(emptyList())

    override fun getAll(): Flow<List<MessageLogEntry>> = entries.asStateFlow()

    override suspend fun add(entry: MessageLogEntry) {
        entries.update { list ->
            (listOf(entry) + list.filterNot { it.id == entry.id }).take(maxEntries)
        }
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
