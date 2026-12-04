package com.signalbridge.ui.navigation

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import com.signalbridge.core.contracts.MedicalCard
import com.signalbridge.core.contracts.MessageDirection
import com.signalbridge.core.contracts.MessageLogEntry
import com.signalbridge.core.di.AppContainer
import com.signalbridge.medical.ui.MedicalScreen
import com.signalbridge.p2p.P2pDebugScreen
import com.signalbridge.ui.theme.SignalBridgeTheme
import com.signalbridge.ui.theme.SignalSafeGreen
import com.signalbridge.ui.theme.SignalWarningAmber
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * SinyalKöprüsü 4 sekmeli alt gezinme tanımları (M0 Altyapısı — D).
 */
enum class AppTab(
    val label: String,
    val topBarTitle: String,
    val icon: ImageVector
) {
    SOS("SOS", "SinyalKöprüsü", Icons.Filled.Sos),
    MEDICAL("Tıbbi Kart", "Tıbbi Kimlik", Icons.Filled.MedicalInformation),
    KIT("Çanta", "Afet Çantası", Icons.Filled.Inventory2),
    P2P("P2P Ağı", "Şebekesiz P2P Ağı", Icons.Filled.CellTower)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignalBridgeRoot(openQrTrigger: Int = 0) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.SOS) }

    // A'nın kilit ekranı bildirimine dokunulduğunda Tıbbi Kart sekmesine ve QR diyaloğuna geç.
    LaunchedEffect(openQrTrigger) {
        if (openQrTrigger > 0) {
            selectedTab = AppTab.MEDICAL
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = selectedTab.topBarTitle,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        alwaysShowLabel = true
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                AppTab.SOS -> SosPlaceholderScreen(
                    onNavigateToTab = { selectedTab = it }
                )
                AppTab.MEDICAL -> MedicalScreen(
                    modifier = Modifier.fillMaxSize(),
                    openQrTrigger = openQrTrigger
                )
                AppTab.KIT -> KitPlaceholderScreen()
                AppTab.P2P -> P2pDebugScreen(
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * D modülü (M1) tamamlanana kadar AppContainer sözleşmelerinden canlı/sahte veri gösteren
 * Ana Ekran / SOS yer tutucusu.
 */
@Composable
fun SosPlaceholderScreen(
    onNavigateToTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val readinessScore by AppContainer.kitRepository.readinessScore().collectAsState(initial = 0)
    val messages by AppContainer.messageLogRepository.getAll().collectAsState(initial = emptyList())
    val medicalCard by AppContainer.medicalCardRepository.getCard().collectAsState(initial = null)
    var lastLocation by remember { mutableStateOf<GeoPoint?>(null) }

    LaunchedEffect(Unit) {
        lastLocation = runCatching { AppContainer.locationProvider.lastKnown() }.getOrNull()
    }

    SosPlaceholderContent(
        readinessScore = readinessScore,
        latestMessage = messages.firstOrNull(),
        medicalCard = medicalCard,
        lastLocation = lastLocation,
        onNavigateToTab = onNavigateToTab,
        modifier = modifier
    )
}

@Composable
private fun SosPlaceholderContent(
    readinessScore: Int,
    latestMessage: MessageLogEntry?,
    medicalCard: MedicalCard?,
    lastLocation: GeoPoint?,
    onNavigateToTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Acil SOS Kartı (M1'de Mors flaş, 3-4 kHz düdük ve ekran karartma bağlanacak)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Tek Tuş SOS Modu",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Text(
                    text = "Mors kodlu flaş (··· — — — ···), 3–4 kHz enkaz düdüğü, ekran karartma ve SOS geçmişi M1 aşamasında bu alana bağlanacak.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        text = "M0 Yer Tutucu • D Modülü",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Hazırlık Puanı Özeti (B'nin sözleşmesi üzerinden)
        val scoreColor = when {
            readinessScore >= 75 -> SignalSafeGreen
            readinessScore >= 40 -> SignalWarningAmber
            else -> MaterialTheme.colorScheme.primary
        }
        SummaryNavCard(
            title = "Afet Çantası Hazırlık Puanı",
            subtitle = "%$readinessScore hazır",
            extraText = "Çanta detaylarını ve kalemleri görmek için dokunun",
            onClick = { onNavigateToTab(AppTab.KIT) }
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (readinessScore.coerceIn(0, 100)) / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = scoreColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        // Son P2P Mesajı Özeti (C'nin sözleşmesi üzerinden)
        val messageSummary = if (latestMessage == null) {
            "Henüz mesaj yok"
        } else {
            val statusText = if (latestMessage.message.status == EmergencyStatus.NEED_HELP) {
                "Yardım Lazım"
            } else {
                "Güvendeyim"
            }
            val directionText = if (latestMessage.direction == MessageDirection.INCOMING) {
                "Gelen"
            } else {
                "Giden"
            }
            "$directionText • ${latestMessage.message.senderName}: $statusText"
        }
        SummaryNavCard(
            title = "Son P2P Mesajı",
            subtitle = messageSummary,
            extraText = "Şebekesiz mesajlaşma sekmesine gitmek için dokunun",
            onClick = { onNavigateToTab(AppTab.P2P) }
        )

        // Tıbbi Kimlik Özeti (A'nın sözleşmesi üzerinden)
        SummaryNavCard(
            title = "Tıbbi Kimlik Kartı",
            subtitle = medicalCard?.toSummary() ?: "Tıbbi kart henüz doldurulmadı",
            extraText = "Kartı düzenlemek veya QR kodunu açmak için dokunun",
            onClick = { onNavigateToTab(AppTab.MEDICAL) }
        )

        // Konum Durumu (M0'da FakeLocationProvider, M1'de FusedLocationProvider)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Column {
                    Text(
                        text = "Konum Sağlayıcı (M0 Sahte Veri)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (lastLocation != null) {
                            "%.4f, %.4f (±%.0f m)".format(
                                lastLocation.latitude,
                                lastLocation.longitude,
                                lastLocation.accuracyMeters ?: 0f
                            )
                        } else {
                            "Konum bilgisi bekleniyor"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryNavCard(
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

/**
 * B modülünün arayüzü main dalına birleşene kadar AppContainer.kitRepository verilerini
 * gösteren M0 yer tutucu ekranı.
 */
@Composable
fun KitPlaceholderScreen(modifier: Modifier = Modifier) {
    val items by AppContainer.kitRepository.getAll().collectAsState(initial = emptyList())
    val readinessScore by AppContainer.kitRepository.readinessScore().collectAsState(initial = 0)

    KitPlaceholderContent(
        items = items,
        readinessScore = readinessScore,
        modifier = modifier
    )
}

@Composable
private fun KitPlaceholderContent(
    items: List<KitItem>,
    readinessScore: Int,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Filled.Info, contentDescription = null)
                    Text(
                        text = "M0 Yer Tutucu Ekranı: Şu an sahte çanta verileri (KitRepository) gösteriliyor. B modülü birleştiğinde gerçek çanta ve SKT ekranı buraya yerleşecek.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Hazırlık Puanı: %$readinessScore",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (readinessScore.coerceIn(0, 100)) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                }
            }
        }

        items(items, key = { it.id }) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = item.category.toTurkishLabel(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (item.expiryDate != null) {
                            Text(
                                text = "SKT: ${item.expiryDate.format(dateFormatter)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "${item.quantity} ${item.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (item.quantity > 0) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        }
    }
}

private fun KitCategory.toTurkishLabel(): String = when (this) {
    KitCategory.WATER -> "Su"
    KitCategory.FOOD -> "Gıda"
    KitCategory.MEDICINE -> "İlaç"
    KitCategory.BATTERY -> "Pil / Enerji"
    KitCategory.HYGIENE -> "Hijyen"
    KitCategory.OTHER -> "Diğer"
}

@Preview(showBackground = true, name = "Light - SOS Placeholder")
@Composable
private fun SosPlaceholderLightPreview() {
    SignalBridgeTheme(darkTheme = false) {
        SosPlaceholderContent(
            readinessScore = 66,
            latestMessage = MessageLogEntry(
                direction = MessageDirection.INCOMING,
                message = EmergencyMessage(
                    id = "preview-1",
                    senderName = "Ayşe Yılmaz",
                    status = EmergencyStatus.NEED_HELP
                )
            ),
            medicalCard = MedicalCard(
                fullName = "Ahmet Demir",
                bloodType = "0 Rh+",
                allergies = listOf("Penisilin")
            ),
            lastLocation = GeoPoint(39.9043, 41.2679, 50f),
            onNavigateToTab = {}
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Dark - SOS Placeholder"
)
@Composable
private fun SosPlaceholderDarkPreview() {
    SignalBridgeTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SosPlaceholderContent(
                readinessScore = 66,
                latestMessage = null,
                medicalCard = null,
                lastLocation = GeoPoint(39.9043, 41.2679, 50f),
                onNavigateToTab = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Light - Kit Placeholder")
@Composable
private fun KitPlaceholderPreview() {
    SignalBridgeTheme(darkTheme = false) {
        KitPlaceholderContent(
            items = listOf(
                KitItem(1, "Su", KitCategory.WATER, 6, "litre", LocalDate.of(2027, 8, 1)),
                KitItem(2, "Konserve", KitCategory.FOOD, 4, "kutu", LocalDate.of(2026, 12, 9)),
                KitItem(3, "Pil (AA)", KitCategory.BATTERY, 0, "adet", null)
            ),
            readinessScore = 66
        )
    }
}
