package com.signalbridge.core.contracts

import java.time.LocalDate

/**
 * Ortak veri modelleri.
 * Bu dosya bütün ekibin sözleşmesidir: alan adı değişikliği dört kişinin onayıyla yapılır.
 * Room varlıkları (entity) A'nın paketinde ayrıca tanımlanır ve bu modellere dönüştürülür.
 */

/** Kullanıcının tıbbi kimlik kartı (A doldurur, C P2P mesajında özetini gönderir). */
data class MedicalCard(
    val fullName: String,
    val bloodType: String,                       // Örn. "0 Rh+"
    val allergies: List<String> = emptyList(),
    val chronicMedications: List<String> = emptyList(),
    val emergencyNote: String = ""
) {
    /** P2P mesajına sığacak kısa özet. */
    fun toSummary(): String = buildString {
        append("$fullName, Kan: $bloodType")
        if (allergies.isNotEmpty()) append(", Alerji: ${allergies.joinToString()}")
        if (chronicMedications.isNotEmpty()) append(", İlaç: ${chronicMedications.joinToString()}")
    }
}

/** Afet çantasındaki kalem türleri (B kullanır). */
enum class KitCategory { WATER, FOOD, MEDICINE, BATTERY, HYGIENE, OTHER }

/** Afet çantasındaki tek bir kalem. id = 0 ise henüz kaydedilmemiştir. */
data class KitItem(
    val id: Long = 0,
    val name: String,
    val category: KitCategory,
    val quantity: Int,
    val unit: String,                            // Örn. "litre", "adet", "kutu"
    val expiryDate: LocalDate? = null            // Son kullanma tarihi; yoksa null
)

/** Coğrafi konum (D üretir, C mesajda gönderir). */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

/** Acil durum mesajındaki durum. */
enum class EmergencyStatus { SAFE, NEED_HELP }

/** Telefonlar arasında P2P ile gönderilen mesaj (C). */
data class EmergencyMessage(
    val id: String,                              // Benzersiz kimlik, UUID
    val senderName: String,
    val status: EmergencyStatus,
    val medicalSummary: String? = null,
    val location: GeoPoint? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

/** Mesaj günlüğündeki kaydın yönü (C). */
enum class MessageDirection { INCOMING, OUTGOING }

/**
 * Mesaj günlüğündeki tek kayıt (C).
 * Kimlik mesajın kendi UUID'sidir (A'nın message_logs tablosundaki birincil anahtar):
 * aynı mesaj ikinci kez gelirse günlükte yeni kayıt açılmaz.
 * handled: Kullanıcı bu yardım çağrısıyla ilgilendiğini işaretledi mi (güncelleme işlemi bunun için).
 */
data class MessageLogEntry(
    val direction: MessageDirection,
    val message: EmergencyMessage,
    val handled: Boolean = false
) {
    val id: String get() = message.id
}
