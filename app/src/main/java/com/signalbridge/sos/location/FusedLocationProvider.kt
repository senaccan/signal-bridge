package com.signalbridge.sos.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.contracts.LocationProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Fused Location Provider API kullanarak gerçek GPS koordinatı üreten konum sağlayıcı (D modülü).
 * Hem SOS modülü hem de C'nin P2pHub modülü LocationProvider arayüzü üzerinden bunu kullanır.
 */
class FusedLocationProvider(context: Context) : LocationProvider {

    private val appContext = context.applicationContext
    private val client = LocationServices.getFusedLocationProviderClient(appContext)

    override suspend fun lastKnown(): GeoPoint? {
        if (!hasLocationPermission(appContext)) return null

        val cached = getLastLocationSafe()
        if (cached != null) {
            val ageMillis = System.currentTimeMillis() - cached.time
            if (ageMillis in 0..MAX_CACHE_AGE_MILLIS) {
                return cached.toGeoPoint()
            }
        }

        val fresh = getCurrentLocationSafe()
        return (fresh ?: cached)?.toGeoPoint()
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLastLocationSafe(): Location? =
        runCatching {
            suspendCancellableCoroutine { continuation ->
                client.lastLocation
                    .addOnSuccessListener { location ->
                        if (continuation.isActive) continuation.resume(location)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
                    .addOnCanceledListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
            }
        }.getOrNull()

    @SuppressLint("MissingPermission")
    private suspend fun getCurrentLocationSafe(): Location? =
        runCatching {
            val cancellationTokenSource = CancellationTokenSource()
            suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation { cancellationTokenSource.cancel() }
                client.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cancellationTokenSource.token
                )
                    .addOnSuccessListener { location ->
                        if (continuation.isActive) continuation.resume(location)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
                    .addOnCanceledListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
            }
        }.getOrNull()

    private fun Location.toGeoPoint(): GeoPoint = GeoPoint(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else null,
        timestampMillis = time.takeIf { it > 0L } ?: System.currentTimeMillis()
    )

    companion object {
        private const val MAX_CACHE_AGE_MILLIS = 2 * 60 * 1000L

        fun hasLocationPermission(context: Context): Boolean {
            val fine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            return fine || coarse
        }
    }
}
