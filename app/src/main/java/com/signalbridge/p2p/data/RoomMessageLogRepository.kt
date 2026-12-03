package com.signalbridge.p2p.data

import android.content.Context
import com.signalbridge.core.contracts.MessageDirection
import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.contracts.MessageLogRepository
import com.signalbridge.core.database.AppDatabase
import com.signalbridge.core.database.MessageLogDao
import com.signalbridge.core.database.MessageLogEntity
import com.signalbridge.core.database.toDomain
import com.signalbridge.core.database.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * [MessageLogRepository] sözleşmesinin Room (SQLite) tabanlı gerçek uygulaması.
 * Tablo ve DAO A'nın AppDatabase'inde tanımlı (message_logs); bu sınıf yalnızca onu kullanır.
 *
 * Birincil anahtar mesajın UUID'si olduğu için aynı mesaj ikinci kez gelirse yeni satır açılmaz.
 */
class RoomMessageLogRepository(
    private val dao: MessageLogDao
) : MessageLogRepository {

    constructor(context: Context) : this(AppDatabase.getInstance(context).messageLogDao())

    override fun getAll(): Flow<List<MessageLogEntry>> =
        dao.observeAll().map { list -> list.map { it.toLogEntry() } }

    override suspend fun add(entry: MessageLogEntry) {
        dao.upsert(
            entry.message.toEntity(
                isIncoming = entry.direction == MessageDirection.INCOMING,
                handled = entry.handled
            )
        )
    }

    /** Güncellenebilen tek alan "ilgilenildi" bayrağı; yalnızca o sütun yazılır. */
    override suspend fun update(entry: MessageLogEntry) {
        dao.setHandled(entry.id, entry.handled)
    }

    override suspend fun delete(entry: MessageLogEntry) {
        dao.deleteById(entry.id)
    }

    override suspend fun clear() {
        dao.clearAll()
    }
}

private fun MessageLogEntity.toLogEntry(): MessageLogEntry = MessageLogEntry(
    direction = if (isIncoming) MessageDirection.INCOMING else MessageDirection.OUTGOING,
    message = toDomain(),
    handled = handled
)
