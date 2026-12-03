package com.signalbridge.medical

import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import com.signalbridge.core.contracts.MedicalCard
import com.signalbridge.core.database.DatabaseConverters
import com.signalbridge.core.database.EmergencyContactEntity
import com.signalbridge.core.database.toDomain
import com.signalbridge.core.database.toEntity
import com.signalbridge.medical.qr.MedicalQrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MedicalModuleUnitTest {

    private val converters = DatabaseConverters()

    @Test
    fun stringListConverter_preservesCommasPipesAndBackslashes() {
        val original = listOf("Penisilin, toz", "Fıstık | Ceviz", "C:\\Test\\İlaç")
        val serialized = converters.fromStringList(original)
        val restored = converters.toStringList(serialized)
        assertEquals(original, restored)
    }

    @Test
    fun stringListConverter_handlesEmptyList() {
        val serialized = converters.fromStringList(emptyList())
        assertEquals("", serialized)
        assertEquals(emptyList<String>(), converters.toStringList(serialized))
    }

    @Test
    fun localDateAndEnumConverters_roundTripSafely() {
        val date = LocalDate.of(2027, 5, 19)
        assertEquals(date, converters.toLocalDate(converters.fromLocalDate(date)))
        assertNull(converters.toLocalDate(null))
        assertNull(converters.toLocalDate("gecersiz-tarih"))

        assertEquals(KitCategory.WATER, converters.toKitCategory(converters.fromKitCategory(KitCategory.WATER)))
        assertEquals(KitCategory.OTHER, converters.toKitCategory("UNKNOWN"))

        assertEquals(
            EmergencyStatus.SAFE,
            converters.toEmergencyStatus(converters.fromEmergencyStatus(EmergencyStatus.SAFE))
        )
        assertEquals(EmergencyStatus.NEED_HELP, converters.toEmergencyStatus("UNKNOWN"))
    }

    @Test
    fun entityDomainMappers_preserveAllContractFields() {
        val card = MedicalCard(
            fullName = "Arda Enfal Abacı",
            bloodType = "A Rh+",
            allergies = listOf("Penisilin", "Arı zehri"),
            chronicMedications = listOf("Astım spreyi"),
            emergencyNote = "Acil durumda sağ koldan işlem yapmayınız."
        )
        assertEquals(card, card.toEntity(updatedAtMillis = 1234L).toDomain())

        val kitItem = KitItem(
            id = 7L,
            name = "İçme Suyu",
            category = KitCategory.WATER,
            quantity = 12,
            unit = "litre",
            expiryDate = LocalDate.of(2028, 1, 1)
        )
        assertEquals(kitItem, kitItem.toEntity().toDomain())

        val msgWithLoc = EmergencyMessage(
            id = "msg-1",
            senderName = "Ahmet",
            status = EmergencyStatus.NEED_HELP,
            medicalSummary = "Ahmet, Kan: 0 Rh-",
            location = GeoPoint(39.9043, 41.2679, accuracyMeters = 12f, timestampMillis = 9999L),
            timestampMillis = 9999L
        )
        val entityDefault = msgWithLoc.toEntity(isIncoming = true)
        assertFalse(entityDefault.handled)
        assertEquals(msgWithLoc, entityDefault.toDomain())

        val entityHandled = msgWithLoc.toEntity(isIncoming = true, handled = true)
        assertTrue(entityHandled.handled)
        assertEquals(msgWithLoc, entityHandled.toDomain())

        val msgWithoutLoc = msgWithLoc.copy(id = "msg-2", location = null)
        assertEquals(msgWithoutLoc, msgWithoutLoc.toEntity(isIncoming = false).toDomain())
    }

    @Test
    fun qrGenerator_buildsTurkishPayloadAndEncodesValidMatrix() {
        val card = MedicalCard(
            fullName = "Çağrı Şahin",
            bloodType = "0 Rh-",
            allergies = listOf("İyot", "Penisilin"),
            chronicMedications = listOf("İnsülin"),
            emergencyNote = "Tip 1 Diyabet"
        )
        val contacts = listOf(
            EmergencyContactEntity(
                id = 1L,
                fullName = "Ayşe Şahin",
                phoneNumber = "05551112233",
                relationship = "Anne",
                isPrimary = true
            ),
            EmergencyContactEntity(
                id = 2L,
                fullName = "Mehmet Şahin",
                phoneNumber = "05554445566",
                relationship = "Baba",
                isPrimary = false
            )
        )

        val payload = MedicalQrCodeGenerator.buildQrPayload(card, contacts)
        assertTrue(payload.contains("Çağrı Şahin"))
        assertTrue(payload.contains("0 Rh-"))
        assertTrue(payload.contains("İyot, Penisilin"))
        assertTrue(payload.contains("[Birincil] Ayşe Şahin (Anne): 05551112233"))

        val matrix = MedicalQrCodeGenerator.encodeBitMatrix(payload, sizePx = 256)
        assertEquals(256, matrix.width)
        assertEquals(256, matrix.height)

        var darkModules = 0
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) darkModules++
            }
        }
        assertTrue("QR matrisi siyah modüller içermelidir", darkModules > 100)
    }
}
