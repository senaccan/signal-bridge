package com.signalbridge.core.fake

import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.contracts.PeerMessenger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Gerçek bağlantı kurmayan sahte P2P.
 * start() çağrılınca her 10 saniyede bir "Yardım lazım" mesajı yayar.
 * broadcast() gönderilen mesajı Logcat'e yazar; böylece diğer ekipler gönderme düğmesini test edebilir.
 */
class FakePeerMessenger(
    private val intervalMillis: Long = 10_000L
) : PeerMessenger {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loopJob: Job? = null

    private val _incoming = MutableSharedFlow<EmergencyMessage>(extraBufferCapacity = 16)
    override val incoming: Flow<EmergencyMessage> = _incoming.asSharedFlow()

    val sentMessages = mutableListOf<EmergencyMessage>()   // Testte kontrol etmek için

    override fun start() {
        if (loopJob?.isActive == true) return                // İki kez başlatılmasın
        loopJob = scope.launch {
            var counter = 1
            while (isActive) {
                delay(intervalMillis)
                _incoming.emit(
                    EmergencyMessage(
                        id = UUID.randomUUID().toString(),
                        senderName = "Sahte Cihaz $counter",
                        status = EmergencyStatus.NEED_HELP,
                        medicalSummary = "Sahte Kişi, Kan: 0 Rh-",
                        location = GeoPoint(39.9055, 41.2650)
                    )
                )
                counter++
            }
        }
    }

    override fun stop() {
        loopJob?.cancel()
        loopJob = null
    }

    override fun broadcast(message: EmergencyMessage) {
        sentMessages += message
        println("FakePeerMessenger gönderdi: $message")
    }
}
