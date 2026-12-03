package com.signalbridge.medical.data

import android.content.Context
import com.signalbridge.core.contracts.MedicalCard
import com.signalbridge.core.contracts.MedicalCardRepository
import com.signalbridge.core.database.AppDatabase
import com.signalbridge.core.database.MedicalCardDao
import com.signalbridge.core.database.toDomain
import com.signalbridge.core.database.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * [MedicalCardRepository] sözleşmesinin Room (SQLite) tabanlı gerçek uygulaması.
 */
class RoomMedicalCardRepository(
    private val medicalCardDao: MedicalCardDao
) : MedicalCardRepository {

    constructor(context: Context) : this(AppDatabase.getInstance(context).medicalCardDao())

    override fun getCard(): Flow<MedicalCard?> =
        medicalCardDao.observeCard().map { entity -> entity?.toDomain() }

    override suspend fun save(card: MedicalCard) {
        medicalCardDao.upsert(card.toEntity())
    }
}
