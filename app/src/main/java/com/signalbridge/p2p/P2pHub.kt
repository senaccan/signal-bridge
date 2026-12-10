package com.signalbridge.p2p

import android.content.Context
import android.os.Build
import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.contracts.MessageDirection
import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.di.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Collections
import java.util.UUID

/**
 * P2P modülünün tek giriş noktası. Ekranlar mesajı doğrudan PeerMessenger'a değil buraya gönderir.
 *
 * Görevleri:
 *  - P2P'yi bir kez başlatmak (ekran yeniden açılsa da ikinci kez başlatmaz)
 *  - Gelen her mesajı günlüğe yazmak, "Yardım lazım" ise bildirim göstermek (aynı mesaj bir kez)
 *  - Uygulama ekranda mı arka planda mı, P2P'ye bildirmek (keşif kipi)
 *  - Giden mesajı tıbbi kart ve konumdan oluşturup göndermek ve günlüğe yazmak
 */
object P2pHub {

    /** Acil mesaj konumu en fazla bu kadar bekler. */
    private const val LOCATION_TIMEOUT_MILLIS = 3_000L

    /** Yeni konum zamanında gelmezse bundan daha eski olmayan son konum kullanılır. */
    private const val LOCATION_MAX_AGE_MILLIS = 15 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var listenJob: Job? = null
    private var notifier: EmergencyNotifier? = null

    /**
     * Alınan mesajların kimlikleri. Gönderen telefon son 10 dakikanın mesajlarını yeniden bağlanan
     * telefonlara tekrar gönderdiği için aynı mesaj iki kez gelebilir; ikinci kez bildirim gösterilmez.
     */
    private val seenMessageIds: MutableSet<String> = Collections.synchronizedSet(LinkedHashSet())

    /** Başarıyla alınan son konum. GPS yavaş kaldığında mesaj konumsuz gitmesin diye saklanır. */
    @Volatile
    private var lastGoodLocation: GeoPoint? = null

    fun start(context: Context) {
        if (listenJob?.isActive == true) return
        notifier = EmergencyNotifier(context)

        val messenger = AppContainer.peerMessenger
        val log = AppContainer.messageLogRepository

        messenger.start()
        listenJob = scope.launch {
            messenger.incoming.collect { message ->
                if (!rememberSeen(message.id)) return@collect      // Daha önce alınmış mesaj
                log.add(MessageLogEntry(direction = MessageDirection.INCOMING, message = message))
                if (message.status == EmergencyStatus.NEED_HELP) {
                    notifier?.showHelpRequest(message)
                }
            }
        }

        // Konumu önceden ısıt: ilk "Yardım lazım" mesajında GPS'i sıfırdan beklemek gerekmesin.
        scope.launch { refreshLocation() }
    }

    /**
     * Kullanıcının durumunu gönderir. Mesaj, A'nın tıbbi kartından ve D'nin konumundan oluşturulur.
     * Tıbbi özet yalnızca "Yardım lazım" mesajına eklenir (gizlilik).
     *
     * Konum: Yeni konum en fazla 3 saniye beklenir. Gelmezse son 15 dakika içinde alınmış konum kullanılır,
     * o da yoksa mesaj konumsuz gider; acil mesaj GPS'i beklerken takılmaz.
     * Konum isteği hub'ın kendi kapsamında (scope) çalıştığı için 3 saniye dolunca iptal edilmez;
     * geç gelse bile bir sonraki mesaj için saklanır.
     */
    suspend fun sendStatus(status: EmergencyStatus) {
        val card = AppContainer.medicalCardRepository.getCard().first()

        val pendingLocation = scope.async { refreshLocation() }
        val location = withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) { pendingLocation.await() }
            ?: recentCachedLocation()

        val message = EmergencyMessage(
            id = UUID.randomUUID().toString(),
            senderName = card?.fullName?.takeIf { it.isNotBlank() } ?: Build.MODEL,
            status = status,
            medicalSummary = if (status == EmergencyStatus.NEED_HELP) card?.toSummary() else null,
            location = location
        )
        send(message)
    }

    /**
     * Uygulama ekrana gelince true, ekrandan çıkınca false (MainActivity.onStart / onStop).
     * Ekrandayken keşif sürekli açık; arka planda yalnızca yayın yapılır, böylece pil az harcanır.
     */
    fun setAppVisible(visible: Boolean) {
        AppContainer.peerMessenger.setActiveMode(visible)
    }

    /** Mesaj ilk kez geliyorsa true döner. Bellek şişmesin diye en fazla 500 kimlik tutulur. */
    private fun rememberSeen(id: String): Boolean = synchronized(seenMessageIds) {
        if (!seenMessageIds.add(id)) return false
        if (seenMessageIds.size > 500) seenMessageIds.remove(seenMessageIds.first())
        true
    }

    private suspend fun refreshLocation(): GeoPoint? {
        val fresh = try {
            AppContainer.locationProvider.lastKnown()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (fresh != null) lastGoodLocation = fresh
        return fresh
    }

    private fun recentCachedLocation(): GeoPoint? =
        lastGoodLocation?.takeIf { System.currentTimeMillis() - it.timestampMillis <= LOCATION_MAX_AGE_MILLIS }

    private fun send(message: EmergencyMessage) {
        AppContainer.peerMessenger.broadcast(message)
        scope.launch {
            AppContainer.messageLogRepository.add(
                MessageLogEntry(direction = MessageDirection.OUTGOING, message = message)
            )
        }
    }

    fun stop() {
        listenJob?.cancel()
        listenJob = null
        AppContainer.peerMessenger.stop()
    }
}
