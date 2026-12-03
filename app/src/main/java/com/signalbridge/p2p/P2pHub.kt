package com.signalbridge.p2p

import android.content.Context
import android.os.Build
import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.MessageDirection
import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * P2P modülünün tek giriş noktası. Ekranlar mesajı doğrudan PeerMessenger'a değil buraya gönderir.
 *
 * Görevleri:
 *  - P2P'yi bir kez başlatmak (ekran yeniden açılsa da ikinci kez başlatmaz)
 *  - Gelen her mesajı günlüğe yazmak, "Yardım lazım" ise bildirim göstermek
 *  - Giden mesajı tıbbi kart ve konumdan oluşturup göndermek ve günlüğe yazmak
 */
object P2pHub {

    private const val LOCATION_TIMEOUT_MILLIS = 3_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var listenJob: Job? = null
    private var notifier: EmergencyNotifier? = null

    fun start(context: Context) {
        if (listenJob?.isActive == true) return
        notifier = EmergencyNotifier(context)

        val messenger = AppContainer.peerMessenger
        val log = AppContainer.messageLogRepository

        messenger.start()
        listenJob = scope.launch {
            messenger.incoming.collect { message ->
                log.add(MessageLogEntry(direction = MessageDirection.INCOMING, message = message))
                if (message.status == EmergencyStatus.NEED_HELP) {
                    notifier?.showHelpRequest(message)
                }
            }
        }
    }

    /**
     * Kullanıcının durumunu gönderir. Mesaj, A'nın tıbbi kartından ve D'nin konumundan oluşturulur.
     * Tıbbi özet yalnızca "Yardım lazım" mesajına eklenir (gizlilik).
     * Konum 3 saniyede gelmezse mesaj konumsuz gönderilir; acil mesaj GPS'i beklerken takılmaz.
     */
    suspend fun sendStatus(status: EmergencyStatus) {
        val card = AppContainer.medicalCardRepository.getCard().first()
        val location = withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) {
            runCatching { AppContainer.locationProvider.lastKnown() }.getOrNull()
        }

        val message = EmergencyMessage(
            id = UUID.randomUUID().toString(),
            senderName = card?.fullName?.takeIf { it.isNotBlank() } ?: Build.MODEL,
            status = status,
            medicalSummary = if (status == EmergencyStatus.NEED_HELP) card?.toSummary() else null,
            location = location
        )
        send(message)
    }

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