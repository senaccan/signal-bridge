package com.signalbridge.p2p

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID

/**
 * Yalnızca C'nin test ekranı: izin ister, P2P'yi başlatır, mesaj gönderir ve gelenleri listeler.
 * Son uygulamada D'nin gezinme yapısındaki P2P sekmesi bunun yerini alacak.
 */
@Composable
fun P2pDebugScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val messenger = AppContainer.peerMessenger
    val nearby = messenger as? NearbyPeerMessenger                 // Sahte uygulamada null olur

    var permissionsOk by remember { mutableStateOf(NearbyPermissions.allGranted(context)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> permissionsOk = result.values.all { it } }

    val fakeStatus = remember { MutableStateFlow("Sahte P2P (AppContainer'da USE_REAL_P2P = false)") }
    val status by (nearby?.status ?: fakeStatus).collectAsState()
    val messages = remember { mutableStateListOf<String>() }

    LaunchedEffect(permissionsOk) {
        if (!permissionsOk) return@LaunchedEffect
        messenger.start()
        messenger.incoming.collect { msg ->
            messages.add(0, "${msg.senderName}: ${msg.status} · ${msg.medicalSummary ?: "-"}")
            if (messages.size > 50) messages.removeAt(messages.lastIndex)   // Liste sınırsız büyümesin
        }
    }

    Column(modifier.padding(24.dp)) {
        Text("Durum: $status")
        Spacer(Modifier.height(12.dp))

        if (!permissionsOk) {
            Button(onClick = { launcher.launch(NearbyPermissions.required()) }) {
                Text("İzinleri ver")
            }
        } else {
            Row {
                Button(onClick = { messenger.broadcast(testMessage(EmergencyStatus.NEED_HELP)) }) {
                    Text("Yardım lazım")
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { messenger.broadcast(testMessage(EmergencyStatus.SAFE)) }) {
                    Text("Güvendeyim")
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Gelen mesajlar:")
        messages.forEach { Text(it) }
    }
}

private fun testMessage(status: EmergencyStatus) = EmergencyMessage(
    id = UUID.randomUUID().toString(),
    senderName = android.os.Build.MODEL,
    status = status,
    medicalSummary = "Test, Kan: A Rh+"
)
