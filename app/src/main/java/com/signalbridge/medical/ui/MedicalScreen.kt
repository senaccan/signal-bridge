package com.signalbridge.medical.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.signalbridge.core.database.EmergencyContactEntity

/**
 * Modül A ana ekranı:
 * - Kilit ekranı kalıcı "Acil Bilgi" bildirimi ve çevrimdışı QR kodlu tıbbi kart
 * - Tıbbi Kimlik Kartı formu (CRUD)
 * - Acil Durum Kişileri listesi (CRUD + arama kısayolu)
 */
@Composable
fun MedicalScreen(
    modifier: Modifier = Modifier,
    openQrTrigger: Int = 0
) {
    val context = LocalContext.current
    val viewModel: MedicalViewModel = viewModel(factory = MedicalViewModel.Factory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var contactPendingDelete by remember { mutableStateOf<EmergencyContactEntity?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onNotificationPermissionResult(granted)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(openQrTrigger, state.savedCard) {
        if (openQrTrigger > 0 && state.savedCard != null) {
            viewModel.openQrDialog()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MedicalSummaryHeader(
                state = state,
                onOpenQr = viewModel::openQrDialog,
                onToggleLockScreenNotification = { enabled ->
                    if (enabled &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !viewModel.hasNotificationPermission()
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.setLockScreenNotificationEnabled(enabled)
                    }
                }
            )

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Tıbbi Kimlik") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Acil Kişiler (${state.contacts.size})") }
                )
            }

            if (selectedTab == 0) {
                MedicalCardFormSection(
                    state = state,
                    onFullNameChange = viewModel::onFullNameChange,
                    onBloodTypeSelect = viewModel::onBloodTypeSelect,
                    onAllergyInputChange = viewModel::onAllergyInputChange,
                    onAddAllergy = viewModel::addAllergiesFromInput,
                    onRemoveAllergy = viewModel::removeAllergy,
                    onMedicationInputChange = viewModel::onMedicationInputChange,
                    onAddMedication = viewModel::addMedicationsFromInput,
                    onRemoveMedication = viewModel::removeMedication,
                    onEmergencyNoteChange = viewModel::onEmergencyNoteChange,
                    onSave = viewModel::saveMedicalCard
                )
            } else {
                EmergencyContactsSection(
                    contacts = state.contacts,
                    onAddContact = viewModel::openAddContactDialog,
                    onEditContact = viewModel::openEditContactDialog,
                    onSetPrimary = viewModel::setPrimaryContact,
                    onRequestDelete = { contactPendingDelete = it },
                    onDialContact = { phone ->
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                        context.startActivity(intent)
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        )
    }

    if (state.isQrDialogVisible) {
        val cardForQr = viewModel.resolveCardForDisplay()
        if (cardForQr != null) {
            QrMedicalCardDialog(
                card = cardForQr,
                contacts = state.contacts,
                onDismiss = viewModel::dismissQrDialog
            )
        }
    }

    if (state.isContactDialogVisible) {
        ContactEditorDialog(
            initialContact = state.editingContact,
            onDismiss = viewModel::dismissContactDialog,
            onSave = viewModel::saveContact
        )
    }

    contactPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { contactPendingDelete = null },
            title = { Text("Acil Kişiyi Sil") },
            text = { Text("${target.fullName} acil durum kişileri listesinden silinsin mi?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteContact(target)
                        contactPendingDelete = null
                    }
                ) {
                    Text("Sil", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { contactPendingDelete = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun MedicalSummaryHeader(
    state: MedicalUiState,
    onOpenQr: () -> Unit,
    onToggleLockScreenNotification: (Boolean) -> Unit
) {
    val activeCard = state.savedCard
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.MedicalInformation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = activeCard?.fullName ?: "Tıbbi Kimlik Hazır Değil",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (activeCard == null) {
                                "Bilgilerinizi kaydedin, kilit ekranı ve QR kart aktif olsun."
                            } else {
                                "Kan Grubu: ${activeCard.bloodType} • ${activeCard.allergies.size} alerji"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.error
                ) {
                    Text(
                        text = activeCard?.bloodType ?: state.bloodType,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenQr,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("QR Kodlu Tıbbi Kartı Göster")
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Kilit Ekranında Acil Bilgi",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Telefon kilitliyken kan grubu ve alerjileri gösterir",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = state.lockScreenNotificationEnabled,
                        onCheckedChange = onToggleLockScreenNotification
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicalCardFormSection(
    state: MedicalUiState,
    onFullNameChange: (String) -> Unit,
    onBloodTypeSelect: (String) -> Unit,
    onAllergyInputChange: (String) -> Unit,
    onAddAllergy: () -> Unit,
    onRemoveAllergy: (String) -> Unit,
    onMedicationInputChange: (String) -> Unit,
    onAddMedication: () -> Unit,
    onRemoveMedication: (String) -> Unit,
    onEmergencyNoteChange: (String) -> Unit,
    onSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = state.fullName,
            onValueChange = onFullNameChange,
            label = { Text("Ad Soyad") },
            placeholder = { Text("Örn. Arda Enfal Abacı") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Kan Grubu",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MedicalUiState.BLOOD_TYPES.forEach { blood ->
                    FilterChip(
                        selected = state.bloodType == blood,
                        onClick = { onBloodTypeSelect(blood) },
                        label = { Text(blood) }
                    )
                }
            }
        }

        TagInputSection(
            title = "Alerjiler",
            inputValue = state.allergyInput,
            placeholder = "Örn. Penisilin, Fıstık",
            items = state.allergies,
            onInputChange = onAllergyInputChange,
            onAddClick = onAddAllergy,
            onRemoveItem = onRemoveAllergy
        )

        TagInputSection(
            title = "Kronik İlaçlar",
            inputValue = state.medicationInput,
            placeholder = "Örn. İnsülin, Astım spreyi",
            items = state.chronicMedications,
            onInputChange = onMedicationInputChange,
            onAddClick = onAddMedication,
            onRemoveItem = onRemoveMedication
        )

        OutlinedTextField(
            value = state.emergencyNote,
            onValueChange = onEmergencyNoteChange,
            label = { Text("Acil Durum Notu") },
            placeholder = { Text("Örn. Tip 1 diyabet, kalp pili mevcut") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = onSave,
            enabled = !state.isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (state.savedCard == null) "Tıbbi Kartı Kaydet" else "Tıbbi Kartı Güncelle"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagInputSection(
    title: String,
    inputValue: String,
    placeholder: String,
    items: List<String>,
    onInputChange: (String) -> Unit,
    onAddClick: () -> Unit,
    onRemoveItem: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = inputValue,
            onValueChange = onInputChange,
            label = { Text(title) },
            placeholder = { Text(placeholder) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAddClick() }),
            trailingIcon = {
                IconButton(
                    onClick = onAddClick,
                    enabled = inputValue.isNotBlank()
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "$title ekle")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (items.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items.forEach { item ->
                    InputChip(
                        selected = true,
                        onClick = { onRemoveItem(item) },
                        label = { Text(item) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "$item kaldır",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmergencyContactsSection(
    contacts: List<EmergencyContactEntity>,
    onAddContact: () -> Unit,
    onEditContact: (EmergencyContactEntity) -> Unit,
    onSetPrimary: (EmergencyContactEntity) -> Unit,
    onRequestDelete: (EmergencyContactEntity) -> Unit,
    onDialContact: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onAddContact,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.PersonAdd,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Yeni Acil Durum Kişisi Ekle")
        }

        if (contacts.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Henüz acil durum kişisi eklenmedi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Eklediğiniz kişiler QR tıbbi kartta ve kilit ekranı bildiriminde görünür.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            contacts.forEach { contact ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = contact.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (contact.isPrimary) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "Birincil",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (contact.relationship.isNotBlank()) {
                                Text(
                                    text = contact.relationship,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = contact.phoneNumber,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onDialContact(contact.phoneNumber) }) {
                                Icon(
                                    imageVector = Icons.Default.Call,
                                    contentDescription = "Ara",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onSetPrimary(contact) }) {
                                Icon(
                                    imageVector = if (contact.isPrimary) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "Birincil yap",
                                    tint = if (contact.isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onEditContact(contact) }) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Düzenle"
                                )
                            }
                            IconButton(onClick = { onRequestDelete(contact) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Sil",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContactEditorDialog(
    initialContact: EmergencyContactEntity?,
    onDismiss: () -> Unit,
    onSave: (fullName: String, phoneNumber: String, relationship: String, isPrimary: Boolean) -> Unit
) {
    var fullName by remember(initialContact) { mutableStateOf(initialContact?.fullName ?: "") }
    var phoneNumber by remember(initialContact) { mutableStateOf(initialContact?.phoneNumber ?: "") }
    var relationship by remember(initialContact) { mutableStateOf(initialContact?.relationship ?: "") }
    var isPrimary by remember(initialContact) { mutableStateOf(initialContact?.isPrimary ?: false) }

    val quickRoles = remember { listOf("Anne", "Baba", "Eş", "Kardeş", "Doktor") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialContact == null) "Acil Kişi Ekle" else "Acil Kişiyi Düzenle")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Ad Soyad") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("Telefon Numarası") },
                    placeholder = { Text("05XX XXX XX XX") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = relationship,
                    onValueChange = { relationship = it },
                    label = { Text("Yakınlık") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickRoles.forEach { role ->
                        AssistChip(
                            onClick = { relationship = role },
                            label = { Text(role) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = isPrimary,
                        onCheckedChange = { isPrimary = it }
                    )
                    Text(
                        text = "Birincil acil durum kişisi yap",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(fullName, phoneNumber, relationship, isPrimary) }
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}
