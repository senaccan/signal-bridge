package com.signalbridge.medical.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.signalbridge.core.contracts.MedicalCard
import com.signalbridge.core.database.EmergencyContactEntity

/**
 * Kurtarma ekiplerinin internet olmadan ve telefon kilidini açmadan okutabileceği
 * çevrimdışı tıbbi kimlik QR kodu üreticisi.
 */
object MedicalQrCodeGenerator {

    fun buildQrPayload(
        card: MedicalCard,
        contacts: List<EmergencyContactEntity> = emptyList()
    ): String = buildString {
        appendLine("=== ACİL TIBBİ KİMLİK (SinyalKöprüsü) ===")
        appendLine("Ad Soyad: ${card.fullName.ifBlank { "Belirtilmedi" }}")
        appendLine("Kan Grubu: ${card.bloodType.ifBlank { "Belirtilmedi" }}")
        appendLine(
            "Alerjiler: ${
                if (card.allergies.isEmpty()) "Bilinen alerji yok"
                else card.allergies.joinToString(", ")
            }"
        )
        appendLine(
            "Kronik İlaçlar: ${
                if (card.chronicMedications.isEmpty()) "Yok"
                else card.chronicMedications.joinToString(", ")
            }"
        )
        if (card.emergencyNote.isNotBlank()) {
            appendLine("Acil Not: ${card.emergencyNote.trim()}")
        }
        if (contacts.isNotEmpty()) {
            val formattedContacts = contacts
                .sortedByDescending { it.isPrimary }
                .take(3)
                .joinToString(" | ") { contact ->
                    val role = contact.relationship.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    val star = if (contact.isPrimary) "[Birincil] " else ""
                    "$star${contact.fullName}$role: ${contact.phoneNumber}"
                }
            append("Acil Kişiler: $formattedContacts")
        }
    }.trim()

    fun encodeBitMatrix(content: String, sizePx: Int = 640): BitMatrix {
        require(content.isNotBlank()) { "QR kod içeriği boş olamaz." }
        require(sizePx > 0) { "QR boyut değeri pozitif olmalıdır." }
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2
        )
        return QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    }

    fun generateQrBitmap(content: String, sizePx: Int = 640): Bitmap {
        val matrix = encodeBitMatrix(content, sizePx)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
}
