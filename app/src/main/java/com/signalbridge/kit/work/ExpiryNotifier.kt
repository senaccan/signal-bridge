package com.signalbridge.kit.work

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
import com.signalbridge.MainActivity
import com.signalbridge.core.contracts.KitItem
import com.signalbridge.kit.ReadinessCalculator
import java.time.LocalDate

/**
 * Son kullanma tarihi (SKT) yaklaşan kalemler için bildirim gösterir (Modül B cihaz özelliği).
 *
 * Hangi kalemlerin uyarılacağına [ExpiryRules] karar verir; bu sınıf yalnızca bildirimi çizer.
 * Bildirim izni yoksa sessizce hiçbir şey göstermez ve false döner (arka plan görevi izin isteyemez).
 */
class ExpiryNotifier(context: Context) {

    private val appContext = context.applicationContext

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

    /** Bildirim gösterildiyse true döner. Liste boşsa veya izin yoksa false. */
    @SuppressLint("MissingPermission")
    fun showExpiryWarning(items: List<KitItem>, today: LocalDate = LocalDate.now()): Boolean {
        if (items.isEmpty() || !hasNotificationPermission()) return false
        ensureChannelExists()

        val title = "${items.size} kalemin son kullanma tarihi yaklaşıyor"
        val lines = items.joinToString(separator = "\n") { item ->
            "• ${item.name}: ${dayText(ReadinessCalculator.daysUntilExpiry(item, today))}"
        }

        val openAppIntent = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(lines.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        return true
    }

    private fun dayText(days: Long?): String = when {
        days == null -> "tarih yok"
        days <= 0L -> "bugün doluyor"
        days == 1L -> "yarın doluyor"
        else -> "$days gün kaldı"
    }

    private fun ensureChannelExists() {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Afet çantası SKT uyarıları",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Afet çantasındaki kalemlerin son kullanma tarihi yaklaşınca uyarır."
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "kit_expiry_warnings"
        const val NOTIFICATION_ID = 2001
    }
}