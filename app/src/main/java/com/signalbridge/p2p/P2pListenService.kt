package com.signalbridge.p2p

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Ön plan hizmeti (foreground service): Uygulama son uygulamalar listesinden kaydırılıp kapatılsa
 * ya da ekran kilitlense de Android'in uygulama işlemini (process) öldürmesini engeller.
 * Böylece P2pHub çalışmaya devam eder ve yakındaki telefonlardan gelen yardım çağrıları alınır.
 *
 * Hizmet yalnızca dinleme sürer; arka planda keşif kapalıdır, yalnızca yayın yapılır (az pil).
 * Bildirim çubuğunda sürekli "SinyalKöprüsü ağı dinliyor" bildirimi görünür.
 *
 * Android 12+ hizmetin arka planda başlatılmasına izin vermez; bu yüzden yalnızca uygulama
 * ekrandayken (MainActivity.onStart ve P2P sekmesi) başlatılır. Telefon yeniden başlayınca
 * kullanıcı uygulamayı bir kez açmalıdır.
 */
class P2pListenService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()

        // startForegroundService() ile başlatılan hizmet birkaç saniye içinde startForeground() çağırmak
        // zorundadır; koşullar sağlanmasa bile önce bunu yapıp sonra kapatırız.
        val started = runCatching {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                } else {
                    0
                }
            )
        }.onFailure { Log.w(TAG, "Ön plan hizmeti başlatılamadı", it) }.isSuccess

        if (!started || !P2pSettings.isBackgroundListenEnabled(this) || !NearbyPermissions.allGranted(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        P2pHub.start(this)
        return START_STICKY
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Arka planda dinleme",
            NotificationManager.IMPORTANCE_LOW            // Ses ve titreşim yok
        ).apply {
            description = "Uygulama kapalıyken yakındaki yardım çağrılarını almak için"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
        .setContentTitle("SinyalKöprüsü ağı dinliyor")
        .setContentText("Yakındaki yardım çağrıları uygulama kapalıyken de alınır.")
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .apply {
            packageManager.getLaunchIntentForPackage(packageName)?.let { openApp ->
                setContentIntent(
                    PendingIntent.getActivity(
                        this@P2pListenService, 1, openApp,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                )
            }
        }
        .build()

    companion object {
        private const val TAG = "P2pListenService"
        private const val CHANNEL_ID = "p2p_listen"
        private const val NOTIFICATION_ID = 4201

        /** Ayar açıksa ve izinler verildiyse hizmeti başlatır. Uygulama ekrandayken çağrılmalıdır. */
        fun start(context: Context) {
            if (!P2pSettings.isBackgroundListenEnabled(context) || !NearbyPermissions.allGranted(context)) return
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, P2pListenService::class.java))
            }.onFailure { Log.w(TAG, "Hizmet başlatılamadı", it) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, P2pListenService::class.java))
        }
    }
}
