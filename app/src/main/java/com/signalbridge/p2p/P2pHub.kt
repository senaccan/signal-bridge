package com.signalbridge.p2p

import android.content.Context
import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.MessageDirection
import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * P2P modülünün tek giriş noktası. Ekranlar mesajı doğrudan PeerMessenger'a değil buraya gönderir.
 *
 * Görevleri:
 *  - P2P'yi bir kez başlatmak (ekran yeniden açılsa da ikinci kez başlatmaz)
 *  - Gelen her mesajı günlüğe yazmak, "Yardım lazım" ise bildirim göstermek
 *  - Giden her mesajı günlüğe yazmak
 *
 * Ekrandan bağımsız çalıştığı için kullanıcı başka sekmeye geçse de mesajlar kaydedilir
 * (uygulama arka planda kapatılmadığı sürece).
 */
object P2pHub {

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

    fun send(message: EmergencyMessage) {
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
