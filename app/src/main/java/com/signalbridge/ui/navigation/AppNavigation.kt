package com.signalbridge.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.Sos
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import com.signalbridge.core.di.AppContainer
import com.signalbridge.kit.ui.KitScreen
import com.signalbridge.medical.ui.MedicalScreen
import com.signalbridge.p2p.P2pDebugScreen
import com.signalbridge.sos.ui.SosDashboardScreen
import com.signalbridge.ui.theme.SignalBridgeTheme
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
                AppTab.SOS -> SosDashboardScreen(
                    onOpenMedicalTab = { selectedTab = AppTab.MEDICAL },
                    onOpenKitTab = { selectedTab = AppTab.KIT },
                    onOpenP2pTab = { selectedTab = AppTab.P2P },
                    modifier = Modifier.fillMaxSize()
                )
                AppTab.MEDICAL -> MedicalScreen(
                    modifier = Modifier.fillMaxSize(),
                    openQrTrigger = openQrTrigger
                )
                AppTab.KIT -> KitScreen(modifier = Modifier.fillMaxSize())
                AppTab.P2P -> P2pDebugScreen(
                    modifier = Modifier.fillMaxSize()
                )
            }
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
