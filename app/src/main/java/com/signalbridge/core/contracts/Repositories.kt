package com.signalbridge.core.contracts

import kotlinx.coroutines.flow.Flow

/**
 * Modüller birbirini yalnızca bu arayüzler üzerinden kullanır.
 * Gerçek uygulamayı yazan kişi:  MedicalCardRepository -> A,  KitRepository -> B,
 *                                PeerMessenger -> C,          LocationProvider -> D
 */

/** Tıbbi kart. Kart henüz oluşturulmadıysa getCard() null yayar. */
interface MedicalCardRepository {
    fun getCard(): Flow<MedicalCard?>
    suspend fun save(card: MedicalCard)
}

/** Afet çantası envanteri ve hazırlık puanı (0–100). */
interface KitRepository {
    fun getAll(): Flow<List<KitItem>>
    suspend fun upsert(item: KitItem)            // id = 0 ise ekler, değilse günceller
    suspend fun delete(item: KitItem)
    fun readinessScore(): Flow<Int>
}

/** Son bilinen konum. Konum alınamazsa null döner. */
interface LocationProvider {
    suspend fun lastKnown(): GeoPoint?
}

/** İnternetsiz telefonlar arası mesajlaşma. */
interface PeerMessenger {
    /** Keşif ve yayını başlatır. */
    fun start()
    /** Bağlantıları kapatır. */
    fun stop()
    /** Bağlı bütün telefonlara mesaj gönderir. */
    fun broadcast(message: EmergencyMessage)
    /** Başka telefonlardan gelen mesajlar. */
    val incoming: Flow<EmergencyMessage>
    /**
     * true: uygulama ekranda, keşif sürekli açık. false: uygulama arka planda, yalnızca yayın (az pil).
     * Sahte uygulamanın bunu kullanması gerekmez; varsayılan olarak hiçbir şey yapmaz.
     */
    fun setActiveMode(active: Boolean) = Unit
}

/** Gelen ve giden P2P mesajlarının günlüğü (C). getAll() en yeni kayıt başta olacak şekilde sıralar. */
interface MessageLogRepository {
    fun getAll(): Flow<List<MessageLogEntry>>
    suspend fun add(entry: MessageLogEntry)
    suspend fun update(entry: MessageLogEntry)
    suspend fun delete(entry: MessageLogEntry)
    suspend fun clear()
}
