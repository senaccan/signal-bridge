package com.signalbridge.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.signalbridge.kit.ui.KitScreen
import com.signalbridge.medical.ui.MedicalScreen
import com.signalbridge.p2p.P2pScreen
import com.signalbridge.sos.ui.SosDashboardScreen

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
                AppTab.P2P -> P2pScreen(
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
