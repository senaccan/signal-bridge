package com.signalbridge.p2p

import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * P2P ile telefonlar arasında gönderilen JSON'un iki yönde de bilgi kaybetmeden çevrildiğini doğrular.
 * Not: Android'in org.json sınıfları JVM testlerinde boş (stub) olduğu için
 * build.gradle.kts içinde testImplementation("org.json:json:...") eklidir.
 */
class EmergencyMessageJsonTest {

    @Test
    fun fullMessageSurvivesRoundTrip() {
        val original = EmergencyMessage(
            id = "4f9c1e2a-0000-4000-8000-000000000001",
            senderName = "Sena Can",
            status = EmergencyStatus.NEED_HELP,
            medicalSummary = "Sena Can, Kan: 0 Rh+, Alerji: Penisilin",
            location = GeoPoint(latitude = 39.9043, longitude = 41.2679),
            timestampMillis = 1_765_000_000_000L
        )

        val decoded = EmergencyMessageJson.decode(EmergencyMessageJson.encode(original))

        assertEquals(original.id, decoded.id)
        assertEquals(original.senderName, decoded.senderName)
        assertEquals(original.status, decoded.status)
        assertEquals(original.medicalSummary, decoded.medicalSummary)
        assertEquals(original.timestampMillis, decoded.timestampMillis)
        assertEquals(39.9043, decoded.location!!.latitude, 0.000001)
        assertEquals(41.2679, decoded.location!!.longitude, 0.000001)
    }

    @Test
    fun safeMessageWithoutMedicalInfoOrLocationStaysEmpty() {
        val original = EmergencyMessage(
            id = "id-safe",
            senderName = "Pixel 7-1234",
            status = EmergencyStatus.SAFE,
            medicalSummary = null,
            location = null,
            timestampMillis = 42L
        )

        val decoded = EmergencyMessageJson.decode(EmergencyMessageJson.encode(original))

        assertEquals(EmergencyStatus.SAFE, decoded.status)
        assertNull("Güvendeyim mesajında tıbbi bilgi olmamalı", decoded.medicalSummary)
        assertNull(decoded.location)
    }

    @Test
    fun turkishCharactersAreNotCorrupted() {
        val original = EmergencyMessage(
            id = "id-tr",
            senderName = "Çağrı Öztürk",
            status = EmergencyStatus.NEED_HELP,
            medicalSummary = "Kan: AB Rh-, İlaç: Şeker ilacı, Alerji: Güneş",
            timestampMillis = 1L
        )

        // Gerçek gönderimdeki gibi UTF-8 bayta çevirip geri oku.
        val bytes = EmergencyMessageJson.encode(original).toByteArray(Charsets.UTF_8)
        val decoded = EmergencyMessageJson.decode(String(bytes, Charsets.UTF_8))

        assertEquals(original.senderName, decoded.senderName)
        assertEquals(original.medicalSummary, decoded.medicalSummary)
    }

    @Test(expected = Exception::class)
    fun corruptJsonThrowsSoCallerCanIgnoreIt() {
        // NearbyPeerMessenger bu istisnayı runCatching ile yakalayıp mesajı atlıyor; uygulama çökmüyor.
        EmergencyMessageJson.decode("{\"id\": \"eksik-alanlar\"")
    }
}
