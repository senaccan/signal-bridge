package com.signalbridge.p2p

import android.Manifest
import android.annotation.SuppressLint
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
import com.signalbridge.core.contracts.EmergencyMessage
import java.util.Locale

/**
 * Yardım çağrısı gelince yüksek öncelikli bildirim gösterir.
 * Aynı göndericiden gelen yeni çağrı eski bildirimin üzerine yazılır (bildirim yığılmaz).
 */
class EmergencyNotifier(context: Context) {

    private val context = context.applicationContext

    init {
        // Android 8+ bildirim kanalı ister; projede minSdk 26 olduğu için her zaman oluşturulur.
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Acil yardım çağrıları",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Yakındaki telefonlardan gelen \"Yardım lazım\" mesajları"
        }
        this.context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission") // İzin aşağıda elle kontrol ediliyor
    fun showHelpRequest(message: EmergencyMessage) {
        if (!canNotify()) return

        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = openApp?.let {
            PendingIntent.getActivity(
                context, 0, it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        val details = buildString {
            append(message.medicalSummary ?: "Tıbbi bilgi yok")
            message.location?.let {
                append("\nKonum: ")
                append(String.format(Locale.US, "%.5f, %.5f", it.latitude, it.longitude))
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Yardım çağrısı: ${message.senderName}")
            .setContentText(details.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .apply { pendingIntent?.let { setContentIntent(it) } }
            .build()

        NotificationManagerCompat.from(context).notify(message.senderName.hashCode(), notification)
    }

    private fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private companion object {
        const val CHANNEL_ID = "emergency_help"
    }
}
