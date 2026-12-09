package com.signalbridge.sos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.signalbridge.core.database.SosEventEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * SOS aktivasyon geçmişi listesi ve not düzenleme / silme diyalogları (D modülü CRUD UI).
 */
@Composable
fun SosHistorySection(
    events: List<SosEventEntity>,
    onEditNote: (SosEventEntity, String) -> Unit,
    onDelete: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var eventPendingNote by remember { mutableStateOf<SosEventEntity?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var showClearAllDialog by remember { mutableStateOf(false) }

    val dateFormatter = remember {
        SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.forLanguageTag("tr"))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SOS Geçmişi (${events.size})",
                style = MaterialTheme.typography.titleMedium
            )
            if (events.isNotEmpty()) {
                TextButton(onClick = { showClearAllDialog = true }) {
                    Text("Tümünü Temizle")
                }
            }
        }

        if (events.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text(
                    text = "Henüz SOS kaydı yok. Mors flaş veya düdük başlattığınızda tarih, saat ve GPS koordinatı otomatik kaydedilir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            events.forEach { event ->
                SosEventRowCard(
                    event = event,
                    formattedDate = dateFormatter.format(Date(event.timestampMillis)),
                    onEditNoteClick = {
                        eventPendingNote = event
                        noteDraft = event.note
                    },
                    onDeleteClick = { onDelete(event.id) }
                )
            }
        }
    }

    eventPendingNote?.let { target ->
        AlertDialog(
            onDismissRequest = { eventPendingNote = null },
            title = { Text(if (target.note.isBlank()) "Durum Notu Ekle" else "Durum Notunu Düzenle") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("Durum Notu (örn. 2. kat, batı cephe)") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditNote(target, noteDraft)
                        eventPendingNote = null
                    }
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { eventPendingNote = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Tüm SOS Geçmişi Silinsin mi?") },
            text = { Text("Kayıtlı tüm SOS aktivasyonları kalıcı olarak silinecek.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAll()
                        showClearAllDialog = false
                    }
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun SosEventRowCard(
    event: SosEventEntity,
    formattedDate: String,
    onEditNoteClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Süre: ${formatDuration(event.durationSeconds)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            val locationText = if (event.latitude != null && event.longitude != null) {
                val base = String.format(
                    Locale.US,
                    "Konum: %.5f, %.5f",
                    event.latitude,
                    event.longitude
                )
                if (event.accuracyMeters != null) {
                    String.format(Locale.US, "%s (±%.0f m)", base, event.accuracyMeters)
                } else {
                    base
                }
            } else {
                "Konum: Alınamadı"
            }
            Text(
                text = locationText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Sinyaller: ${formatSignals(event.morseEnabled, event.whistleEnabled)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            if (event.note.isNotBlank()) {
                Text(
                    text = "Not: ${event.note}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEditNoteClick) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (event.note.isBlank()) "Not Ekle" else "Notu Düzenle")
                }
                TextButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sil")
                }
            }
        }
    }
}

private fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

private fun formatSignals(morseEnabled: Boolean, whistleEnabled: Boolean): String = when {
    morseEnabled && whistleEnabled -> "Flaş + Düdük"
    morseEnabled -> "Flaş"
    whistleEnabled -> "Düdük"
    else -> "Manuel SOS"
}
