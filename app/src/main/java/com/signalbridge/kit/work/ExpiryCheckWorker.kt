package com.signalbridge.kit.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.signalbridge.core.database.AppDatabase
import com.signalbridge.core.database.toDomain
import java.util.concurrent.TimeUnit

/**
 * Günde bir kez çalışan SKT kontrol görevi (Modül B cihaz özelliği: zamanlanmış bildirim, WorkManager).
 *
 * Akış: veritabanından kalemleri oku -> [ExpiryRules] ile 7 gün içinde dolacakları bul ->
 * varsa [ExpiryNotifier] ile bildirim göster.
 * WorkManager, uygulama kapalıyken ve telefon yeniden başlatılsa bile görevi tekrar zamanlar.
 */
class ExpiryCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val items = AppDatabase.getInstance(applicationContext)
            .kitItemDao()
            .getAllOnce()
            .map { it.toDomain() }

        val expiring = ExpiryRules.expiringSoon(items)
        ExpiryNotifier(applicationContext).showExpiryWarning(expiring)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_PERIODIC_NAME = "kit_daily_expiry_check"
        private const val UNIQUE_NOW_NAME = "kit_expiry_check_now"

        /**
         * Günlük kontrolü zamanlar. KEEP: görev zaten zamanlıysa dokunmaz, böylece uygulama her
         * açıldığında çağrılsa da zamanlama sıfırlanmaz ve aynı görev ikiye katlanmaz.
         */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ExpiryCheckWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        /** Kontrolü hemen bir kez çalıştırır (emülatörde deneme ve sunum demosu için). */
        fun checkNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<ExpiryCheckWorker>().build()
            WorkManager.getInstance(context.applicationContext)
                .enqueue(request)
        }
    }
}