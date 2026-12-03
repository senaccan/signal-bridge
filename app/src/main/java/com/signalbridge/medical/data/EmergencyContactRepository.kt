package com.signalbridge.medical.data

import android.content.Context
import androidx.room.withTransaction
import com.signalbridge.core.database.AppDatabase
import com.signalbridge.core.database.EmergencyContactDao
import com.signalbridge.core.database.EmergencyContactEntity
import kotlinx.coroutines.flow.Flow

/**
 * Acil durum kişileri CRUD deposu (Modül A).
 * Birincil kişi seçildiğinde tek bir birincil kişi kalmasını garanti eder.
 */
class EmergencyContactRepository(
    private val database: AppDatabase,
    private val contactDao: EmergencyContactDao = database.emergencyContactDao()
) {
    constructor(context: Context) : this(AppDatabase.getInstance(context))

    fun observeContacts(): Flow<List<EmergencyContactEntity>> = contactDao.observeAll()

    suspend fun getContactsOnce(): List<EmergencyContactEntity> = contactDao.getAllOnce()

    suspend fun saveContact(contact: EmergencyContactEntity): Long {
        val cleaned = contact.copy(
            fullName = contact.fullName.trim(),
            phoneNumber = contact.phoneNumber.trim(),
            relationship = contact.relationship.trim()
        )
        return database.withTransaction {
            if (cleaned.isPrimary) {
                contactDao.clearPrimaryFlags()
            }
            contactDao.upsert(cleaned)
        }
    }

    suspend fun setPrimary(contact: EmergencyContactEntity) {
        database.withTransaction {
            contactDao.clearPrimaryFlags()
            contactDao.upsert(contact.copy(isPrimary = true))
        }
    }

    suspend fun deleteContact(contact: EmergencyContactEntity) {
        contactDao.delete(contact)
    }
}
