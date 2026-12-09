package com.signalbridge.sos.ui

import android.Manifest
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.contracts.MedicalCard
import com.signalbridge.core.contracts.MessageDirection
import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.database.SosEventEntity
import com.signalbridge.sos.hardware.MorseTorchState
import com.signalbridge.sos.hardware.WhistleState
import com.signalbridge.sos.location.FusedLocationProvider
import com.signalbridge.ui.theme.SignalBridgeTheme
import com.signalbridge.ui.theme.SignalSafeGreen
import com.signalbridge.ui.theme.SignalWarningAmber
import java.util.Locale

/**
 * Modül D nihai Ana Ekranı:
 * - Tek Tuş SOS başlat/durdur merkezi (Mors flaş, 3–4 kHz düdük, ekran karartma)
 * - Dashboard özeti (hazırlık puanı, son P2P mesajı, tıbbi kimlik)
 * - Gerçek GPS konum kartı (FusedLocationProvider)
 * - SOS geçmişi (Room CRUD)
 */
@Composable
fun SosDashboardScreen(
    onOpenMedicalTab: () -> Unit,
    onOpenKitTab: () -> Unit,
    onOpenP2pTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val viewModel: SosViewModel = viewModel(factory = SosViewModel.Factory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onLocationPermissionResult(FusedLocationProvider.hasLocationPermission(context))
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    ScreenDimmerEffect(dimEnabled = state.isDimOverlayActive)

    Box(modifier = modifier.fillMaxSize()) {
        SosDashboardContent(
            state = state,
            onToggleSos = viewModel::toggleSos,
            onToggleMorseChip = { viewModel.setMorseSelected(!state.morseSelected) },
            onToggleWhistleChip = { viewModel.setWhistleSelected(!state.whistleSelected) },
            onToggleDimChip = { viewModel.setDimOnStartSelected(!state.dimOnStartSelected) },
            onDimNow = { viewModel.setDimOverlayActive(true) },
            onRequestLocationPermission = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onRefreshLocation = viewModel::refreshLocation,
            onOpenMedicalTab = onOpenMedicalTab,
            onOpenKitTab = onOpenKitTab,
            onOpenP2pTab = onOpenP2pTab,
            onEditSosNote = viewModel::updateEventNote,
            onDeleteSosEvent = viewModel::deleteEvent,
            onClearSosHistory = viewModel::clearHistory,
            modifier = Modifier.fillMaxSize()
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        )

        if (state.isDimOverlayActive) {
            val morseText = if (state.torchState.lightOn && state.torchState.currentLetter.isNotEmpty()) {
                "${state.torchState.currentLetter} (${state.torchState.currentSymbol})"
            } else {
                "··· — — — ···"
            }
            EnkazDimOverlay(
                isMorseRunning = state.torchState.isRunning,
                isWhistleRunning = state.whistleState.isRunning,
                morseStatusText = morseText,
                onWakeScreen = { viewModel.setDimOverlayActive(false) },
                onStopAll = viewModel::stopSos
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SosDashboardContent(
    state: SosUiState,
    onToggleSos: () -> Unit,
    onToggleMorseChip: () -> Unit,
    onToggleWhistleChip: () -> Unit,
    onToggleDimChip: () -> Unit,
    onDimNow: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRefreshLocation: () -> Unit,
    onOpenMedicalTab: () -> Unit,
    onOpenKitTab: () -> Unit,
    onOpenP2pTab: () -> Unit,
    onEditSosNote: (SosEventEntity, String) -> Unit,
    onDeleteSosEvent: (Long) -> Unit,
    onClearSosHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Tek Tuş SOS Merkezi
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (state.isSosActive) "SOS MODU AKTİF" else "Tek Tuş SOS Merkezi",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )

                // Büyük Dairesel Tek Tuş SOS Butonu
                Button(
                    onClick = onToggleSos,
                    shape = CircleShape,
                    contentPadding = PaddingValues(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isSosActive) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (state.isSosActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    ),
                    modifier = Modifier.size(148.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (state.isSosActive) {
                                Icons.Filled.StopCircle
                            } else {
                                Icons.Filled.Sos
                            },
                            contentDescription = null,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (state.isSosActive) "SOS DURDUR" else "SOS BAŞLAT",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        if (state.isSosActive) {
                            Text(
                                text = formatElapsed(state.elapsedSeconds),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Canlı Donanım Sinyal Göstergeleri
                if (state.isSosActive && state.torchState.isRunning) {
                    val pulseColor = if (state.torchState.lightOn) {
                        Color(0xFFFFD54F)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                    val stepText = if (
                        state.torchState.lightOn && state.torchState.currentLetter.isNotEmpty()
                    ) {
                        "Mors: ${state.torchState.currentLetter} (${state.torchState.currentSymbol})"
                    } else {
                        "Mors: ··· — — — ···"
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(pulseColor)
                            )
                            Text(
                                text = stepText,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                if (state.isSosActive && state.whistleState.isRunning) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Enkaz Düdüğü: ${state.whistleState.frequencyLabel}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                // 3 Sinyal Seçim Çipi
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = state.morseSelected,
                        onClick = onToggleMorseChip,
                        label = { Text("Mors Flaş") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.FlashlightOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = state.whistleSelected,
                        onClick = onToggleWhistleChip,
                        label = { Text("3–4 kHz Düdük") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = state.dimOnStartSelected,
                        onClick = onToggleDimChip,
                        label = { Text("Ekran Karart") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.BrightnessLow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                Text(
                    text = if (state.torchState.hasFlashHardware) {
                        "Arka flaş hazır • Başlatıldığında GPS ve SOS geçmişi otomatik kaydedilir"
                    } else {
                        "Bu cihazda flaş yok — ekranda görsel Mors sinyali ve düdük çalışır"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center
                )

                if (!state.isDimOverlayActive) {
                    OutlinedButton(
                        onClick = onDimNow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BrightnessLow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ekranı Şimdi Karart (Pil Tasarrufu)")
                    }
                }

                state.torchState.errorMessage?.let { errorText ->
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                state.whistleState.errorMessage?.let { errorText ->
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // 2. Dashboard Özet Kartları
        val scoreColor = when {
            state.readinessScore >= 75 -> SignalSafeGreen
            state.readinessScore >= 40 -> SignalWarningAmber
            else -> MaterialTheme.colorScheme.primary
        }
        DashboardSummaryCard(
            title = "Afet Çantası Hazırlık Puanı",
            subtitle = "%${state.readinessScore} hazır",
            extraText = "Çanta envanterini ve SKT takibini açmak için dokunun",
            onClick = onOpenKitTab
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (state.readinessScore.coerceIn(0, 100)) / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = scoreColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        val messageSummary = state.latestMessage?.let { entry ->
            val statusText = if (entry.message.status == EmergencyStatus.NEED_HELP) {
                "Yardım Lazım"
            } else {
                "Güvendeyim"
            }
            val directionText = if (entry.direction == MessageDirection.INCOMING) {
                "Gelen"
            } else {
                "Giden"
            }
            "$directionText • ${entry.message.senderName}: $statusText"
        } ?: "Henüz mesaj yok"

        DashboardSummaryCard(
            title = "Son P2P Mesajı",
            subtitle = messageSummary,
            extraText = "Şebekesiz P2P mesajlaşma sekmesine gitmek için dokunun",
            onClick = onOpenP2pTab
        )

        DashboardSummaryCard(
            title = "Tıbbi Kimlik Kartı",
            subtitle = state.medicalCard?.toSummary() ?: "Tıbbi kart henüz doldurulmadı",
            extraText = "Kartı düzenlemek veya QR kodunu açmak için dokunun",
            onClick = onOpenMedicalTab
        )

        // 3. GPS Konum Kartı (FusedLocationProvider)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Konum Sağlayıcı (GPS — Fused Location)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = when {
                                !state.hasLocationPermission ->
                                    "Konum izni verilmedi. GPS almak için izin verin."
                                state.isLoadingLocation ->
                                    "GPS konumu alınıyor..."
                                state.lastLocation != null ->
                                    String.format(
                                        Locale.US,
                                        "%.5f, %.5f (±%.0f m)",
                                        state.lastLocation.latitude,
                                        state.lastLocation.longitude,
                                        state.lastLocation.accuracyMeters ?: 0f
                                    )
                                else ->
                                    "Konum henüz alınamadı (emülatörde konum gönderip yenileyin)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!state.hasLocationPermission) {
                    Button(onClick = onRequestLocationPermission) {
                        Text("Konum İzni Ver")
                    }
                } else {
                    OutlinedButton(
                        onClick = onRefreshLocation,
                        enabled = !state.isLoadingLocation
                    ) {
                        Text(if (state.isLoadingLocation) "Alınıyor..." else "Konumu Yenile")
                    }
                }
            }
        }

        // 4. SOS Geçmişi (Room CRUD)
        SosHistorySection(
            events = state.sosHistory,
            onEditNote = onEditSosNote,
            onDelete = onDeleteSosEvent,
            onClearAll = onClearSosHistory
        )
    }
}

@Composable
private fun DashboardSummaryCard(
    title: String,
    subtitle: String,
    extraText: String,
    onClick: () -> Unit,
    bottomContent: @Composable (() -> Unit)? = null
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            bottomContent?.invoke()
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = extraText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatElapsed(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
}

@Preview(showBackground = true, name = "Light - SOS Dashboard Idle")
@Composable
private fun SosDashboardIdleLightPreview() {
    SignalBridgeTheme(darkTheme = false) {
        SosDashboardContent(
            state = SosUiState(
                isSosActive = false,
                hasLocationPermission = true,
                lastLocation = GeoPoint(39.9043, 41.2679, 18f),
                readinessScore = 66,
                latestMessage = MessageLogEntry(
                    direction = MessageDirection.INCOMING,
                    message = EmergencyMessage(
                        id = "prev-1",
                        senderName = "Ayşe Yılmaz",
                        status = EmergencyStatus.NEED_HELP
                    )
                ),
                medicalCard = MedicalCard(
                    fullName = "Ahmet Demir",
                    bloodType = "0 Rh+",
                    allergies = listOf("Penisilin")
                ),
                torchState = MorseTorchState(hasFlashHardware = true),
                sosHistory = listOf(
                    SosEventEntity(
                        id = 1,
                        timestampMillis = 1_764_930_000_000L,
                        latitude = 39.9043,
                        longitude = 41.2679,
                        accuracyMeters = 18f,
                        durationSeconds = 24,
                        morseEnabled = true,
                        whistleEnabled = true,
                        note = "2. kat batı cephe"
                    )
                )
            ),
            onToggleSos = {},
            onToggleMorseChip = {},
            onToggleWhistleChip = {},
            onToggleDimChip = {},
            onDimNow = {},
            onRequestLocationPermission = {},
            onRefreshLocation = {},
            onOpenMedicalTab = {},
            onOpenKitTab = {},
            onOpenP2pTab = {},
            onEditSosNote = { _, _ -> },
            onDeleteSosEvent = {},
            onClearSosHistory = {}
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Dark - SOS Dashboard Active"
)
@Composable
private fun SosDashboardActiveDarkPreview() {
    SignalBridgeTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SosDashboardContent(
                state = SosUiState(
                    isSosActive = true,
                    elapsedSeconds = 14,
                    hasLocationPermission = true,
                    lastLocation = GeoPoint(37.4220, -122.0840, 5f),
                    readinessScore = 80,
                    torchState = MorseTorchState(
                        isRunning = true,
                        lightOn = true,
                        currentLetter = "O",
                        currentSymbol = "—",
                        hasFlashHardware = true
                    ),
                    whistleState = WhistleState(isRunning = true)
                ),
                onToggleSos = {},
                onToggleMorseChip = {},
                onToggleWhistleChip = {},
                onToggleDimChip = {},
                onDimNow = {},
                onRequestLocationPermission = {},
                onRefreshLocation = {},
                onOpenMedicalTab = {},
                onOpenKitTab = {},
                onOpenP2pTab = {},
                onEditSosNote = { _, _ -> },
                onDeleteSosEvent = {},
                onClearSosHistory = {}
            )
        }
    }
}
