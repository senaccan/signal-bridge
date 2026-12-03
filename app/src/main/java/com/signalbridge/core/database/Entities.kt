package com.signalbridge.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import com.signalbridge.core.contracts.MedicalCard
import java.time.LocalDate

/**
 * Tekil kullanıcı tıbbi kimlik kartı tablosu (A modülü).
 * Uygulama tek kullanıcıya ait olduğundan birincil anahtar sabit 1 tutulur.
 */
@Entity(tableName = "medical_card")
data class MedicalCardEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    val fullName: String,
    val bloodType: String,
    val allergies: List<String>,
    val chronicMedications: List<String>,
    val emergencyNote: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

/** Acil durum kişileri tablosu (A modülü). */
@Entity(tableName = "emergency_contacts")
data class EmergencyContactEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fullName: String,
    val phoneNumber: String,
    val relationship: String,
    val isPrimary: Boolean = false
)

/** Afet çantası envanter kalemleri tablosu (B modülü). */
@Entity(tableName = "kit_items")
data class KitItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val category: KitCategory,
    val quantity: Int,
    val unit: String,
    val expiryDate: LocalDate? = null
)

/** P2P ağından gelen/giden acil durum mesaj günlüğü tablosu (C modülü). */
@Entity(tableName = "message_logs")
data class MessageLogEntity(
    @PrimaryKey
    val id: String,
    val senderName: String,
    val status: EmergencyStatus,
    val medicalSummary: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val timestampMillis: Long,
    val isIncoming: Boolean = true,
    val handled: Boolean = false
)

/** SOS aktivasyon geçmişi tablosu (D modülü). */
@Entity(tableName = "sos_events")
data class SosEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val durationSeconds: Int = 0,
    val morseEnabled: Boolean = true,
    val whistleEnabled: Boolean = true,
    val note: String = ""
)

fun MedicalCardEntity.toDomain(): MedicalCard = MedicalCard(
    fullName = fullName,
    bloodType = bloodType,
    allergies = allergies,
    chronicMedications = chronicMedications,
    emergencyNote = emergencyNote
)

fun MedicalCard.toEntity(updatedAtMillis: Long = System.currentTimeMillis()): MedicalCardEntity =
    MedicalCardEntity(
        id = MedicalCardEntity.SINGLETON_ID,
        fullName = fullName,
        bloodType = bloodType,
        allergies = allergies,
        chronicMedications = chronicMedications,
        emergencyNote = emergencyNote,
        updatedAtMillis = updatedAtMillis
    )

fun KitItemEntity.toDomain(): KitItem = KitItem(
    id = id,
    name = name,
    category = category,
    quantity = quantity,
    unit = unit,
    expiryDate = expiryDate
)

fun KitItem.toEntity(): KitItemEntity = KitItemEntity(
    id = id,
    name = name,
    category = category,
    quantity = quantity,
    unit = unit,
    expiryDate = expiryDate
)

fun MessageLogEntity.toDomain(): EmergencyMessage = EmergencyMessage(
    id = id,
    senderName = senderName,
    status = status,
    medicalSummary = medicalSummary,
    location = if (latitude != null && longitude != null) {
        GeoPoint(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters,
            timestampMillis = timestampMillis
        )
    } else {
        null
    },
    timestampMillis = timestampMillis
)

fun EmergencyMessage.toEntity(
    isIncoming: Boolean = true,
    handled: Boolean = false
): MessageLogEntity = MessageLogEntity(
    id = id,
    senderName = senderName,
    status = status,
    medicalSummary = medicalSummary,
    latitude = location?.latitude,
    longitude = location?.longitude,
    accuracyMeters = location?.accuracyMeters,
    timestampMillis = timestampMillis,
    isIncoming = isIncoming,
    handled = handled
)
