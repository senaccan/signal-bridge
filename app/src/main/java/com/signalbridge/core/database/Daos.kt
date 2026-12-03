package com.signalbridge.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicalCardDao {
    @Query("SELECT * FROM medical_card WHERE id = 1 LIMIT 1")
    fun observeCard(): Flow<MedicalCardEntity?>

    @Query("SELECT * FROM medical_card WHERE id = 1 LIMIT 1")
    suspend fun getCardOnce(): MedicalCardEntity?

    @Upsert
    suspend fun upsert(entity: MedicalCardEntity)

    @Query("DELETE FROM medical_card")
    suspend fun clear()
}

@Dao
interface EmergencyContactDao {
    @Query("SELECT * FROM emergency_contacts ORDER BY isPrimary DESC, fullName ASC")
    fun observeAll(): Flow<List<EmergencyContactEntity>>

    @Query("SELECT * FROM emergency_contacts ORDER BY isPrimary DESC, fullName ASC")
    suspend fun getAllOnce(): List<EmergencyContactEntity>

    @Upsert
    suspend fun upsert(contact: EmergencyContactEntity): Long

    @Delete
    suspend fun delete(contact: EmergencyContactEntity)

    @Query("DELETE FROM emergency_contacts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE emergency_contacts SET isPrimary = 0")
    suspend fun clearPrimaryFlags()
}

@Dao
interface KitItemDao {
    @Query("SELECT * FROM kit_items ORDER BY category ASC, name ASC")
    fun observeAll(): Flow<List<KitItemEntity>>

    @Query("SELECT * FROM kit_items ORDER BY category ASC, name ASC")
    suspend fun getAllOnce(): List<KitItemEntity>

    @Upsert
    suspend fun upsert(item: KitItemEntity): Long

    @Delete
    suspend fun delete(item: KitItemEntity)

    @Query("DELETE FROM kit_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MessageLogDao {
    @Query("SELECT * FROM message_logs ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<MessageLogEntity>>

    @Query("SELECT * FROM message_logs ORDER BY timestampMillis DESC LIMIT 1")
    fun observeLatest(): Flow<MessageLogEntity?>

    @Upsert
    suspend fun upsert(message: MessageLogEntity)

    @Query("UPDATE message_logs SET handled = :handled WHERE id = :id")
    suspend fun setHandled(id: String, handled: Boolean)

    @Delete
    suspend fun delete(message: MessageLogEntity)

    @Query("DELETE FROM message_logs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM message_logs")
    suspend fun clearAll()
}

@Dao
interface SosEventDao {
    @Query("SELECT * FROM sos_events ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<SosEventEntity>>

    @Upsert
    suspend fun upsert(event: SosEventEntity): Long

    @Delete
    suspend fun delete(event: SosEventEntity)

    @Query("DELETE FROM sos_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sos_events")
    suspend fun clearAll()
}
