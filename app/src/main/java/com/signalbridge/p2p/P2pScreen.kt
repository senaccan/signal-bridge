package com.signalbridge.p2p

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.MessageDirection
import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * "P2P Ağı" sekmesi (C): P2P izinlerini ister, durumunu gösterir ("Bağlı cihaz: n"),
 * "Yardım lazım" / "Güvendeyim" gönderir ve mesaj günlüğünü listeler.
 * Günlükte CRUD: ekleme (gelen/giden mesaj), listeleme, güncelleme ("İlgilenildi"), silme.
 * "Arka planda dinle" anahtarı P2pListenService'i açıp kapatır.
 * D'nin AppNavigation.kt dosyasındaki alt menüden açılır.
 */
@Composable
fun P2pDebugScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val log = AppContainer.messageLogRepository
    val nearby = AppContainer.peerMessenger as? NearbyPeerMessenger   // Sahte uygulamada null olur
    val scope = rememberCoroutineScope()

    var permissionsOk by remember { mutableStateOf(NearbyPermissions.allGranted(context)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionsOk = NearbyPermissions.allGranted(context) }     // Bildirim reddedilse de P2P başlar

    // Bildirim izni ayrı istenir: P2P izinleri önceden verilmişse "İzinleri ver" düğmesi hiç çıkmaz.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Reddedilirse P2P yine çalışır, yalnızca bildirim gelmez */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val fakeStatus = remember { MutableStateFlow("Sahte P2P (AppContainer'da USE_REAL_P2P = false)") }
    val status by (nearby?.status ?: fakeStatus).collectAsState()
    val entries by log.getAll().collectAsState(initial = emptyList())

    LaunchedEffect(permissionsOk) {
        if (permissionsOk) {
            P2pHub.start(context)
            P2pListenService.start(context)      // Ayar açıksa arka planda dinlemeyi de başlatır
        }
    }

    var backgroundListen by remember { mutableStateOf(P2pSettings.isBackgroundListenEnabled(context)) }

    Column(modifier.padding(16.dp)) {
        Text("Durum: $status")
        Spacer(Modifier.height(8.dp))

        if (!permissionsOk) {
            Button(onClick = { launcher.launch(NearbyPermissions.requiredWithNotifications()) }) {
                Text("İzinleri ver")
            }
        } else {
            Row {
                Button(onClick = { scope.launch { P2pHub.sendStatus(EmergencyStatus.NEED_HELP) } }) {
                    Text("Yardım lazım")
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { scope.launch { P2pHub.sendStatus(EmergencyStatus.SAFE) } }) {
                    Text("Güvendeyim")
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Arka planda dinle")
                Text(
                    "Uygulama kapalıyken de yardım çağrılarını alır. Bildirim çubuğunda sürekli bir bildirim görünür.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(
                checked = backgroundListen,
                onCheckedChange = {
                    backgroundListen = it
                    P2pSettings.setBackgroundListenEnabled(context, it)
                }
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mesaj günlüğü (${entries.size})", Modifier.weight(1f))
            TextButton(onClick = { scope.launch { log.clear() } }) { Text("Tümünü sil") }
        }

        LazyColumn {
            items(entries, key = { it.id }) { entry ->
                LogRow(
                    entry = entry,
                    onToggleHandled = { scope.launch { log.update(entry.copy(handled = !entry.handled)) } },
                    onDelete = { scope.launch { log.delete(entry) } }
                )
            }
        }
    }
}

@Composable
private fun LogRow(entry: MessageLogEntry, onToggleHandled: () -> Unit, onDelete: () -> Unit) {
    val message = entry.message
    val time = remember(message.timestampMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("tr")).format(Date(message.timestampMillis))
    }
    val direction = if (entry.direction == MessageDirection.INCOMING) "Gelen" else "Giden"
    val status = if (message.status == EmergencyStatus.NEED_HELP) "Yardım lazım" else "Güvende"

    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text("$time · $direction · ${message.senderName}: $status")
        message.medicalSummary?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        message.location?.let {
            Text(
                String.format(Locale.US, "Konum: %.5f, %.5f", it.latitude, it.longitude),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row {
            TextButton(onClick = onToggleHandled) {
                Text(if (entry.handled) "İlgilenildi ✓" else "İlgilenildi olarak işaretle")
            }
            TextButton(onClick = onDelete) { Text("Sil") }
        }
        HorizontalDivider()
    }
}


