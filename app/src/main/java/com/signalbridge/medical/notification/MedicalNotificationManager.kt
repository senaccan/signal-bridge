package com.signalbridge.medical.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.signalbridge.MainActivity
import com.signalbridge.R
import com.signalbridge.core.contracts.MedicalCard
import com.signalbridge.core.database.EmergencyContactEntity

/**
 * Kilit ekranında tam içerikle (`VISIBILITY_PUBLIC`) görünen kalıcı "Acil Bilgi"
 * bildirimini yöneten sınıf (Modül A cihaz özelliği).
 */
class MedicalNotificationManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureChannelExists()
    }

    fun isLockScreenNotificationEnabled(): Boolean =
        prefs.getBoolean(KEY_LOCKSCREEN_ENABLED, false)

    fun setLockScreenNotificationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCKSCREEN_ENABLED, enabled).apply()
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        }
    }

    @SuppressLint("MissingPermission")
    fun showOrUpdatePersistentNotification(
        card: MedicalCard,
        contacts: List<EmergencyContactEntity>
    ): Boolean {
        if (!hasNotificationPermission()) {
            return false
        }
        ensureChannelExists()

        val bloodText = card.bloodType.ifBlank { "Belirtilmedi" }
        val nameText = card.fullName.ifBlank { "Tıbbi Kimlik" }
        val allergyText = if (card.allergies.isEmpty()) {
            "Bilinen alerji yok"
        } else {
            card.allergies.joinToString(", ")
        }
        val medText = if (card.chronicMedications.isEmpty()) {
            "Yok"
        } else {
            card.chronicMedications.joinToString(", ")
        }
        val primaryContact = contacts.firstOrNull { it.isPrimary } ?: contacts.firstOrNull()

        val expandedBody = buildString {
            appendLine("Kişi: $nameText")
            appendLine("Kan Grubu: $bloodText")
            appendLine("Alerjiler: $allergyText")
            appendLine("Kronik İlaçlar: $medText")
            if (card.emergencyNote.isNotBlank()) {
                appendLine("Not: ${card.emergencyNote.trim()}")
            }
            if (primaryContact != null) {
                append("Acil Kişi: ${primaryContact.fullName} (${primaryContact.phoneNumber})")
            }
        }.trim()

        val openQrIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_QR_CARD, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            REQUEST_CODE_OPEN_QR,
            openQrIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_medical_emergency)
            .setContentTitle("ACİL BİLGİ • Kan Grubu: $bloodText")
            .setContentText("$nameText • Alerji: $allergyText")
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(contentPendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    fun cancelPersistentNotification() {
        NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
    }

    private fun ensureChannelExists() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Acil Tıbbi Bilgi (Kilit Ekranı)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Kilit ekranında kan grubu, alerjiler ve acil kişi bilgisini kalıcı gösterir."
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "emergency_medical_info"
        const val NOTIFICATION_ID = 1001
        const val EXTRA_OPEN_QR_CARD = "extra_open_qr_card"
        private const val REQUEST_CODE_OPEN_QR = 4101
        private const val PREFS_NAME = "medical_prefs"
        private const val KEY_LOCKSCREEN_ENABLED = "lock_screen_notification_enabled"
    }
}
