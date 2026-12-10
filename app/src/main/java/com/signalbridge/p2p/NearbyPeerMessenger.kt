package com.signalbridge.p2p

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.PeerMessenger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.random.Random

/**
 * Nearby Connections ile internetsiz telefonlar arası mesajlaşma.
 *
 * İki çalışma kipi (mod) vardır:
 *  - Etkin kip (uygulama ekranda): Yayın (advertising) + sürekli keşif (discovery).
 *    Yakındaki telefonlar birkaç saniyede bulunur.
 *  - Arka plan kipi (uygulama kapalı, P2pListenService çalışıyor): Yalnızca yayın.
 *    Yayın ucuzdur; telefon "buradayım" der ve keşif yapan telefon onu bulup bağlanır.
 *    Böylece alıcı telefon az pil harcar ama yardım çağrısı gönderen telefon ona ulaşabilir.
 *
 * Bağlantı isteğini karşıyı keşfeden taraf gönderir. İki telefon da keşif yapıyorsa ve birbirini
 * aynı anda bulursa ikisi birden istek göndermesin diye adı alfabetik olarak büyük olan 3 sn bekler;
 * bu sürede bağlantı kurulduysa istek göndermez.
 *
 * Son 10 dakikada gönderilen mesajlar sonradan bağlanan telefonlara da iletilir. Böylece
 * "Yardım lazım" düğmesine bağlantı kurulmadan basılsa da mesaj kaybolmaz.
 *
 * İzinler verilmeden start() çağrılırsa Nearby hata döndürür; önce NearbyPermissions istenmeli.
 */
class NearbyPeerMessenger(context: Context) : PeerMessenger {

    private val client = Nearby.getConnectionsClient(context.applicationContext)

    /** Aynı serviceId'yi kullanan uygulamalar birbirini bulur. */
    private val serviceId = "com.signalbridge.p2p"

    /** P2P_CLUSTER: herkes herkese bağlanabilir (çoktan çoğa). */
    private val strategy = Strategy.P2P_CLUSTER

    /** Aynı model iki telefonun adı çakışmasın diye sona rastgele 4 hane eklenir. */
    private val localName = "${Build.MODEL}-${Random.nextInt(1000, 9999)}"

    /** Nearby geri çağrıları ve kip değişiklikleri ana iş parçacığında (main thread) çalışır. */
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Eşzamanlı kümeler: broadcast() başka iş parçacığından çağrılabilir. */
    private val connectedEndpoints: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val pendingEndpoints: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Son gönderilen mesajlar (zaman, JSON baytları); sonradan bağlanan telefonlara da gönderilir. */
    private val recentOutgoing = ConcurrentLinkedQueue<Pair<Long, ByteArray>>()

    @Volatile private var running = false
    @Volatile private var activeMode = false
    @Volatile private var discovering = false

    private val _incoming = MutableSharedFlow<EmergencyMessage>(extraBufferCapacity = 32)
    override val incoming: Flow<EmergencyMessage> = _incoming.asSharedFlow()

    /** P2P sekmesi için durum yazısı (arayüzün parçası değil). */
    private val _status = MutableStateFlow("Kapalı")
    val status: StateFlow<String> = _status.asStateFlow()

    // ---- 1. Gelen veri ----
    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            runCatching { EmergencyMessageJson.decode(String(bytes, Charsets.UTF_8)) }
                .onSuccess { _incoming.tryEmit(it) }
                .onFailure { Log.w(TAG, "Bozuk mesaj geldi: $endpointId", it) }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    // ---- 2. Bağlantı yaşam döngüsü ----
    private val connectionLifecycle = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            // Acil durumda kullanıcıdan onay beklenmez: bağlantı otomatik kabul edilir.
            pendingEndpoints += endpointId
            client.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            pendingEndpoints -= endpointId
            if (result.status.isSuccess) {
                connectedEndpoints += endpointId
                Log.i(TAG, "Bağlandı: $endpointId")
                sendRecentTo(endpointId)
            } else {
                Log.w(TAG, "Bağlantı başarısız: $endpointId, ${result.status.statusCode}")
                // Keşif açıksa kısa ve rastgele bir beklemeden sonra bir kez daha dene.
                if (discovering) {
                    mainHandler.postDelayed(
                        { requestIfNeeded(endpointId, retriesLeft = 0) },
                        Random.nextLong(1_000, 4_000)
                    )
                }
            }
            updateStatus()
        }

        override fun onDisconnected(endpointId: String) {
            connectedEndpoints -= endpointId
            Log.i(TAG, "Koptu: $endpointId")
            updateStatus()
        }
    }

    // ---- 3. Keşif ----
    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (endpointId in connectedEndpoints || endpointId in pendingEndpoints) return
            // Karşı taraf arka plandaysa yalnızca yayın yapar, isteği biz göndermeliyiz.
            // Karşı taraf da keşif yapıyorsa çakışmasın diye adı büyük olan biraz bekler.
            val delay = if (localName < info.endpointName) 0L else REQUEST_DELAY_MILLIS
            mainHandler.postDelayed({ requestIfNeeded(endpointId, retriesLeft = 1) }, delay)
        }

        override fun onEndpointLost(endpointId: String) = Unit
    }

    private fun requestIfNeeded(endpointId: String, retriesLeft: Int) {
        if (!running || endpointId in connectedEndpoints || endpointId in pendingEndpoints) return
        pendingEndpoints += endpointId
        client.requestConnection(localName, endpointId, connectionLifecycle)
            .addOnFailureListener {
                pendingEndpoints -= endpointId
                Log.w(TAG, "Bağlantı isteği başarısız: $endpointId", it)
                if (retriesLeft > 0) {
                    mainHandler.postDelayed(
                        { requestIfNeeded(endpointId, retriesLeft - 1) },
                        Random.nextLong(1_000, 4_000)
                    )
                }
            }
    }

    override fun start() {
        mainHandler.post {
            if (running) return@post
            running = true
            startAdvertisingInternal()
            if (activeMode) startDiscoveryInternal()
            updateStatus()
        }
    }

    /**
     * true: uygulama ekranda, keşif sürekli açık.
     * false: uygulama arka planda, yalnızca yayın (keşif kapatılır, var olan bağlantılar korunur).
     */
    override fun setActiveMode(active: Boolean) {
        mainHandler.post {
            activeMode = active
            if (!running) return@post
            if (active && !discovering) {
                startDiscoveryInternal()
            } else if (!active && discovering) {
                client.stopDiscovery()
                discovering = false
            }
            updateStatus()
        }
    }

    private fun startAdvertisingInternal() {
        client.startAdvertising(
            localName, serviceId, connectionLifecycle,
            AdvertisingOptions.Builder().setStrategy(strategy).build()
        ).addOnFailureListener {
            if (it.statusCode() == ConnectionsStatusCodes.STATUS_ALREADY_ADVERTISING) return@addOnFailureListener
            Log.e(TAG, "Yayın başlatılamadı", it)
            _status.value = "Yayın hatası: ${it.message}"
        }
    }

    private fun startDiscoveryInternal() {
        discovering = true
        client.startDiscovery(
            serviceId, discoveryCallback,
            DiscoveryOptions.Builder().setStrategy(strategy).build()
        ).addOnSuccessListener {
            updateStatus()
        }.addOnFailureListener {
            if (it.statusCode() == ConnectionsStatusCodes.STATUS_ALREADY_DISCOVERING) return@addOnFailureListener
            discovering = false
            Log.e(TAG, "Keşif başlatılamadı", it)
            _status.value = "Keşif hatası: ${it.message}"
        }
    }

    override fun stop() {
        mainHandler.post {
            running = false
            discovering = false
            mainHandler.removeCallbacksAndMessages(null)
            client.stopAdvertising()
            client.stopDiscovery()
            client.stopAllEndpoints()
            connectedEndpoints.clear()
            pendingEndpoints.clear()
            _status.value = "Kapalı"
        }
    }

    override fun broadcast(message: EmergencyMessage) {
        val bytes = EmergencyMessageJson.encode(message).toByteArray(Charsets.UTF_8)
        rememberOutgoing(bytes)
        val targets = connectedEndpoints.toList()
        if (targets.isEmpty()) {
            Log.w(TAG, "Bağlı cihaz yok; mesaj saklandı, ilk bağlanan telefona gönderilecek")
            return
        }
        client.sendPayload(targets, Payload.fromBytes(bytes))
            .addOnFailureListener { Log.w(TAG, "Gönderim başarısız", it) }
    }

    private fun rememberOutgoing(bytes: ByteArray) {
        recentOutgoing += System.currentTimeMillis() to bytes
        pruneOutgoing()
    }

    private fun pruneOutgoing() {
        val oldest = System.currentTimeMillis() - RESEND_WINDOW_MILLIS
        while (recentOutgoing.peek()?.let { it.first < oldest } == true) recentOutgoing.poll()
        while (recentOutgoing.size > RESEND_MAX_MESSAGES) recentOutgoing.poll()
    }

    /** Yeni bağlanan telefona son 10 dakikanın mesajlarını gönderir. Alıcı aynı mesajı kimliğinden tanıyıp eler. */
    private fun sendRecentTo(endpointId: String) {
        pruneOutgoing()
        recentOutgoing.forEach { (_, bytes) ->
            client.sendPayload(endpointId, Payload.fromBytes(bytes))
                .addOnFailureListener { Log.w(TAG, "Bekleyen mesaj gönderilemedi: $endpointId", it) }
        }
    }

    private fun updateStatus() {
        if (!running) return
        val mode = if (discovering) "Aranıyor" else "Arka planda dinleniyor"
        _status.value = "$mode ($localName) · Bağlı cihaz: ${connectedEndpoints.size}"
    }

    private fun Exception.statusCode(): Int? = (this as? ApiException)?.statusCode

    private companion object {
        const val TAG = "NearbyPeerMessenger"
        const val REQUEST_DELAY_MILLIS = 3_000L
        const val RESEND_WINDOW_MILLIS = 10 * 60 * 1000L
        const val RESEND_MAX_MESSAGES = 20
    }
}
