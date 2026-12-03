package com.signalbridge.p2p

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/** Nearby Connections'ın çalışma anında (runtime) istediği izinler, Android sürümüne göre. */
object NearbyPermissions {

    /** P2P'nin çalışması için şart olan izinler. */
    fun required(): Array<String> = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)              // Android 12 ve altında keşif için şart
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {      // Android 12+
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // Android 13+
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
    }.toTypedArray()

    /** P2P izinleri + bildirim izni (Android 13+). Bildirim reddedilirse P2P yine çalışır. */
    fun requiredWithNotifications(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            required() + Manifest.permission.POST_NOTIFICATIONS
        } else {
            required()
        }

    /** Yalnızca P2P için şart olan izinleri kontrol eder. */
    fun allGranted(context: Context): Boolean = required().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}
