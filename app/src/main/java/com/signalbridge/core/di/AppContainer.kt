package com.signalbridge.core.di

import android.content.Context
import com.signalbridge.core.contracts.KitRepository
import com.signalbridge.core.contracts.LocationProvider
import com.signalbridge.core.contracts.MedicalCardRepository
import com.signalbridge.core.contracts.MessageLogRepository
import com.signalbridge.core.contracts.PeerMessenger
import com.signalbridge.core.fake.FakeKitRepository
import com.signalbridge.core.fake.FakeLocationProvider
import com.signalbridge.core.fake.FakeMedicalCardRepository
import com.signalbridge.core.fake.FakeMessageLogRepository
import com.signalbridge.core.fake.FakePeerMessenger
import com.signalbridge.p2p.NearbyPeerMessenger

/**
 * Bağımlılık kutusu: hangi arayüzün sahte, hangisinin gerçek uygulamayı kullandığı yalnızca burada seçilir.
 *
 * Gerçek uygulamaya geçiş:
 *   1. İlgili bayrağı true yap.
 *   2. Altındaki TODO satırını gerçek sınıfla değiştir, ör. RoomMedicalCardRepository(appContext).
 * Ekranlar her zaman AppContainer.medicalCardRepository gibi buradan alır; sınıf adını hiçbir ekran bilmez.
 */
object AppContainer {

    // ---- Geçiş bayrakları: false = sahte, true = gerçek ----
    private const val USE_REAL_MEDICAL = false      // A
    private const val USE_REAL_KIT = false          // B
    private const val USE_REAL_P2P = true           // C
    private const val USE_REAL_LOCATION = false     // D
    private const val USE_REAL_MESSAGE_LOG = false  // C: A'nın AppDatabase'i hazır olunca Room'a geçilecek

    private lateinit var appContext: Context

    /** SignalBridgeApp.onCreate() içinde bir kez çağrılır. */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    val medicalCardRepository: MedicalCardRepository by lazy {
        if (USE_REAL_MEDICAL) TODO("A: RoomMedicalCardRepository(appContext)")
        else FakeMedicalCardRepository()
    }

    val kitRepository: KitRepository by lazy {
        if (USE_REAL_KIT) TODO("B: RoomKitRepository(appContext)")
        else FakeKitRepository()
    }

    val peerMessenger: PeerMessenger by lazy {
        if (USE_REAL_P2P) NearbyPeerMessenger(appContext)
        else FakePeerMessenger()
    }

    val locationProvider: LocationProvider by lazy {
        if (USE_REAL_LOCATION) TODO("D: FusedLocationProvider(appContext)")
        else FakeLocationProvider()
    }

    val messageLogRepository: MessageLogRepository by lazy {
        if (USE_REAL_MESSAGE_LOG) TODO("C: RoomMessageLogRepository(appContext)")
        else FakeMessageLogRepository()
    }
}
