package com.signalbridge.core.di

import com.signalbridge.kit.data.RoomKitRepository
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
import com.signalbridge.medical.data.RoomMedicalCardRepository
import com.signalbridge.p2p.NearbyPeerMessenger
import com.signalbridge.p2p.data.RoomMessageLogRepository
import com.signalbridge.sos.location.FusedLocationProvider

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
    private const val USE_REAL_MEDICAL = true       // A
    private const val USE_REAL_KIT = true          // B
    private const val USE_REAL_P2P = true           // C: emülatörde sahte mesaj testi için false yap
    private const val USE_REAL_LOCATION = true      // D
    private const val USE_REAL_MESSAGE_LOG = true   // C: A'nın AppDatabase'indeki message_logs tablosu

    private lateinit var appContext: Context

    /** SignalBridgeApp.onCreate() içinde bir kez çağrılır. */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    val medicalCardRepository: MedicalCardRepository by lazy {
        if (USE_REAL_MEDICAL) RoomMedicalCardRepository(appContext)
        else FakeMedicalCardRepository()
    }

    val kitRepository: KitRepository by lazy {
        if (USE_REAL_KIT) RoomKitRepository(appContext)
        else FakeKitRepository()
    }

    val peerMessenger: PeerMessenger by lazy {
        if (USE_REAL_P2P) NearbyPeerMessenger(appContext)
        else FakePeerMessenger()
    }

    val locationProvider: LocationProvider by lazy {
        if (USE_REAL_LOCATION) FusedLocationProvider(appContext)
        else FakeLocationProvider()
    }

    val messageLogRepository: MessageLogRepository by lazy {
        if (USE_REAL_MESSAGE_LOG) RoomMessageLogRepository(appContext)
        else FakeMessageLogRepository()
    }
}
