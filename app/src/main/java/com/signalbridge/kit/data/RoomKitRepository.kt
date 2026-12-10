package com.signalbridge.kit.data

import android.content.Context
import com.signalbridge.core.contracts.KitItem
import com.signalbridge.core.contracts.KitRepository
import com.signalbridge.core.database.AppDatabase
import com.signalbridge.core.database.KitItemDao
import com.signalbridge.core.database.toDomain
import com.signalbridge.core.database.toEntity
import com.signalbridge.kit.ReadinessCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * [KitRepository] sözleşmesinin Room (SQLite) tabanlı gerçek uygulaması (Modül B).
 *
 *  - getAll / upsert / delete: ortak veritabanındaki kit_items tablosu (hazır KitItemDao) üzerinden CRUD.
 *  - readinessScore: envanter ile hane kişi sayısı birlikte izlenir; ikisinden biri değişince puan yeniden hesaplanır.
 */
class RoomKitRepository(
    private val kitItemDao: KitItemDao,
    private val settings: HouseholdSettings
) : KitRepository {

    constructor(context: Context) : this(
        AppDatabase.getInstance(context).kitItemDao(),
        HouseholdSettings.get(context)
    )

    override fun getAll(): Flow<List<KitItem>> =
        kitItemDao.observeAll().map { list -> list.map { it.toDomain() } }

    /** id = 0 ise yeni kayıt ekler (Room otomatik id verir), değilse mevcut kaydı günceller. */
    override suspend fun upsert(item: KitItem) {
        kitItemDao.upsert(item.toEntity())
    }

    override suspend fun delete(item: KitItem) {
        kitItemDao.delete(item.toEntity())
    }

    override fun readinessScore(): Flow<Int> =
        combine(getAll(), settings.householdSize) { items, size ->
            ReadinessCalculator.calculate(items, size).score
        }
}
