package com.signalbridge.kit.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import com.signalbridge.kit.work.ExpiryCheckWorker
import com.signalbridge.kit.work.ExpiryNotifier
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import com.signalbridge.kit.ReadinessCalculator
import java.time.format.DateTimeFormatter

private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** Kategori adlarının Türkçe karşılığı. Ekleme penceresi de bunu kullanır. */
internal fun categoryLabel(category: KitCategory): String = when (category) {
    KitCategory.WATER -> "Su"
    KitCategory.FOOD -> "Gıda"
    KitCategory.MEDICINE -> "İlaç"
    KitCategory.BATTERY -> "Pil"
    KitCategory.HYGIENE -> "Hijyen"
    KitCategory.OTHER -> "Diğer"
}

/**
 * Modül B ana ekranı: afet çantası envanteri, hazırlık puanı ve SKT takibi.
 *
 * Kendi Scaffold'unu içermez; D'nin alt menülü gezinmesine sekme olarak takılabilir.
 */
@Composable
fun KitScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val viewModel: KitViewModel = viewModel(factory = KitViewModel.Factory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val scope = rememberCoroutineScope()
    val notifier = remember { ExpiryNotifier(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) ExpiryCheckWorker.checkNow(context)
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) "SKT kontrolü çalıştırıldı" else "Bildirim izni verilmedi"
            )
        }
    }

    val runExpiryCheck: () -> Unit = {
        if (notifier.hasNotificationPermission()) {
            ExpiryCheckWorker.checkNow(context)
            scope.launch { snackbarHostState.showSnackbar("SKT kontrolü çalıştırıldı") }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            scope.launch { snackbarHostState.showSnackbar("Bildirimler kapalı; ayarlardan açın") }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message -> snackbarHostState.showSnackbar(message) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReadinessCard(state = state, onChangeHousehold = viewModel::changeHouseholdSize)
            }

            if (state.missing.isNotEmpty()) {
                item { MissingCard(missing = state.missing) }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Çanta envanteri (${state.items.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(onClick = viewModel::openAddDialog) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("Kalem ekle", modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }

            item {
                TextButton(onClick = runExpiryCheck) {
                    Text("SKT kontrolünü şimdi çalıştır")
                }
            }

            if (state.items.isEmpty()) {
                item {
                    Text(
                        text = "Çantan henüz boş. Su, gıda, ilaç ve pil gibi kalemleri ekleyerek başla.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(state.items, key = { it.id }) { item ->
                    KitItemRow(
                        item = item,
                        onEdit = { viewModel.openEditDialog(item) },
                        onDelete = { viewModel.requestDelete(item) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    state.pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text("Kalemi sil?") },
            text = { Text("\"${item.name}\" çantadan silinecek.") },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) { Text("Sil") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) { Text("Vazgeç") }
            }
        )
    }

    state.editor?.let { editor ->
        KitEditorDialog(
            state = editor,
            onNameChange = viewModel::onNameChange,
            onCategoryChange = viewModel::onCategoryChange,
            onQuantityChange = viewModel::onQuantityChange,
            onUnitChange = viewModel::onUnitChange,
            onExpiryDateChange = viewModel::onExpiryDateChange,
            onSave = viewModel::save,
            onDismiss = viewModel::dismissEditor
        )
    }
}

@Composable
private fun ReadinessCard(state: KitUiState, onChangeHousehold: (Int) -> Unit) {
    val scoreColor = when {
        state.score >= 80 -> MaterialTheme.colorScheme.primary
        state.score >= 50 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Hazırlık puanı", style = MaterialTheme.typography.titleMedium)

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${state.score}",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = scoreColor
                )
                Text(
                    text = " / 100",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            LinearProgressIndicator(
                progress = { state.score / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = scoreColor
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Hane kişi sayısı", style = MaterialTheme.typography.bodyLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onChangeHousehold(-1) },
                        enabled = state.householdSize > ReadinessCalculator.MIN_HOUSEHOLD
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Kişi sayısını azalt")
                    }
                    Text("${state.householdSize}", style = MaterialTheme.typography.titleLarge)
                    IconButton(
                        onClick = { onChangeHousehold(1) },
                        enabled = state.householdSize < ReadinessCalculator.MAX_HOUSEHOLD
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Kişi sayısını artır")
                    }
                }
            }

            Text(
                text = "Hedef: kişi başı 3 günlük su ve gıda. Su litre olarak girilmelidir.",
                style = MaterialTheme.typography.bodySmall
            )

            if (state.expiredCount > 0) {
                Text(
                    text = "${state.expiredCount} kalemin son kullanma tarihi geçmiş; puana sayılmıyor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun MissingCard(missing: List<ReadinessCalculator.MissingItem>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Eksik malzemeler", style = MaterialTheme.typography.titleMedium)
            missing.forEach { m ->
                Text(
                    text = "• ${m.label}: ${m.have} / ${m.needed} ${m.unit} (${m.shortfall} ${m.unit} eksik)",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun KitItemRow(item: KitItem, onEdit: () -> Unit, onDelete: () -> Unit) {
    val days = ReadinessCalculator.daysUntilExpiry(item)
    val (expiryText, expiryColor) = when {
        days == null -> "Son kullanma tarihi yok" to Color.Unspecified
        days < 0L -> "SKT geçti: ${item.expiryDate?.format(dateFormatter)}" to MaterialTheme.colorScheme.error
        days <= 7L -> "SKT: ${item.expiryDate?.format(dateFormatter)} ($days gün kaldı)" to MaterialTheme.colorScheme.error
        else -> "SKT: ${item.expiryDate?.format(dateFormatter)}" to Color.Unspecified
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${item.quantity} ${item.unit} · ${categoryLabel(item.category)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(expiryText, style = MaterialTheme.typography.bodySmall, color = expiryColor)
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Düzenle")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Sil")
            }
        }
    }
}