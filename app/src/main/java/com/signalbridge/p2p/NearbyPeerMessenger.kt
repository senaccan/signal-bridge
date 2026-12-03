package com.signalbridge.p2p

import android.content.Context
import android.os.Build
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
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
import kotlin.random.Random

/**
 * Nearby Connections ile internetsiz telefonlar arası mesajlaşma.
 *
 * Akış: her telefon aynı anda hem yayın (advertising) yapar hem keşif (discovery) yapar.
 * Bir telefon diğerini bulunca bağlantı isteği gönderir, iki taraf da otomatik kabul eder.
 * Bağlantı kurulunca broadcast() bütün bağlı telefonlara JSON mesajı gönderir.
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

    private val connectedEndpoints = mutableSetOf<String>()

    private val _incoming = MutableSharedFlow<EmergencyMessage>(extraBufferCapacity = 32)
    override val incoming: Flow<EmergencyMessage> = _incoming.asSharedFlow()

    /** Hata ayıklama ekranı için durum yazısı (arayüzün parçası değil). */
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
            client.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.isSuccess) {
                connectedEndpoints += endpointId
                Log.i(TAG, "Bağlandı: $endpointId")
            } else {
                Log.w(TAG, "Bağlantı başarısız: $endpointId, ${result.status.statusCode}")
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
            if (endpointId in connectedEndpoints) return
            // İki telefon birbirini aynı anda bulur. İkisi birden istek gönderirse çakışır;
            // bu yüzden yalnızca adı alfabetik olarak küçük olan taraf istek gönderir.
            if (localName > info.endpointName) return
            client.requestConnection(localName, endpointId, connectionLifecycle)
                .addOnFailureListener { Log.w(TAG, "Bağlantı isteği başarısız: $endpointId", it) }
        }

        override fun onEndpointLost(endpointId: String) = Unit
    }

    override fun start() {
        _status.value = "Başlatılıyor ($localName)"
        client.startAdvertising(
            localName, serviceId, connectionLifecycle,
            AdvertisingOptions.Builder().setStrategy(strategy).build()
        ).addOnFailureListener {
            Log.e(TAG, "Yayın başlatılamadı", it)
            _status.value = "Yayın hatası: ${it.message}"
        }
        client.startDiscovery(
            serviceId, discoveryCallback,
            DiscoveryOptions.Builder().setStrategy(strategy).build()
        ).addOnSuccessListener {
            updateStatus()
        }.addOnFailureListener {
            Log.e(TAG, "Keşif başlatılamadı", it)
            _status.value = "Keşif hatası: ${it.message}"
        }
    }

    override fun stop() {
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        connectedEndpoints.clear()
        _status.value = "Kapalı"
    }

    override fun broadcast(message: EmergencyMessage) {
        if (connectedEndpoints.isEmpty()) {
            Log.w(TAG, "Bağlı cihaz yok, mesaj gönderilmedi")
            return
        }
        val bytes = EmergencyMessageJson.encode(message).toByteArray(Charsets.UTF_8)
        client.sendPayload(connectedEndpoints.toList(), Payload.fromBytes(bytes))
            .addOnFailureListener { Log.w(TAG, "Gönderim başarısız", it) }
    }

    private fun updateStatus() {
        _status.value = "Aranıyor ($localName) · Bağlı cihaz: ${connectedEndpoints.size}"
    }

    private companion object {
        const val TAG = "NearbyPeerMessenger"
    }
}
