package com.signalbridge.medical.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.signalbridge.core.contracts.MedicalCard
import com.signalbridge.core.contracts.MedicalCardRepository
import com.signalbridge.core.database.EmergencyContactEntity
import com.signalbridge.core.di.AppContainer
import com.signalbridge.medical.data.EmergencyContactRepository
import com.signalbridge.medical.notification.MedicalNotificationManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MedicalUiState(
    val savedCard: MedicalCard? = null,
    val fullName: String = "",
    val bloodType: String = BLOOD_TYPES.first(),
    val allergies: List<String> = emptyList(),
    val chronicMedications: List<String> = emptyList(),
    val emergencyNote: String = "",
    val allergyInput: String = "",
    val medicationInput: String = "",
    val contacts: List<EmergencyContactEntity> = emptyList(),
    val lockScreenNotificationEnabled: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val isSaving: Boolean = false,
    val isContactDialogVisible: Boolean = false,
    val editingContact: EmergencyContactEntity? = null,
    val isQrDialogVisible: Boolean = false
) {
    companion object {
        val BLOOD_TYPES = listOf(
            "0 Rh+", "0 Rh-",
            "A Rh+", "A Rh-",
            "B Rh+", "B Rh-",
            "AB Rh+", "AB Rh-"
        )
    }
}

class MedicalViewModel(
    private val medicalCardRepository: MedicalCardRepository,
    private val contactRepository: EmergencyContactRepository,
    private val notificationManager: MedicalNotificationManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MedicalUiState(
            lockScreenNotificationEnabled = notificationManager.isLockScreenNotificationEnabled() &&
                notificationManager.hasNotificationPermission()
        )
    )
    val uiState: StateFlow<MedicalUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var formInitializedFromStorage = false

    init {
        viewModelScope.launch {
            combine(
                medicalCardRepository.getCard(),
                contactRepository.observeContacts()
            ) { card, contacts -> card to contacts }
                .collect { (card, contacts) ->
                    _uiState.update { state ->
                        val shouldHydrateForm = card != null && (!formInitializedFromStorage || !state.hasUnsavedChanges)
                        if (card != null) {
                            formInitializedFromStorage = true
                        }
                        state.copy(
                            savedCard = card,
                            contacts = contacts,
                            fullName = if (shouldHydrateForm) card!!.fullName else state.fullName,
                            bloodType = if (shouldHydrateForm) card!!.bloodType.ifBlank { MedicalUiState.BLOOD_TYPES.first() } else state.bloodType,
                            allergies = if (shouldHydrateForm) card!!.allergies else state.allergies,
                            chronicMedications = if (shouldHydrateForm) card!!.chronicMedications else state.chronicMedications,
                            emergencyNote = if (shouldHydrateForm) card!!.emergencyNote else state.emergencyNote
                        )
                    }
                    if (_uiState.value.lockScreenNotificationEnabled && card != null) {
                        notificationManager.showOrUpdatePersistentNotification(card, contacts)
                    }
                }
        }
    }

    fun onFullNameChange(value: String) {
        _uiState.update { it.copy(fullName = value, hasUnsavedChanges = true) }
    }

    fun onBloodTypeSelect(value: String) {
        _uiState.update { it.copy(bloodType = value, hasUnsavedChanges = true) }
    }

    fun onEmergencyNoteChange(value: String) {
        _uiState.update { it.copy(emergencyNote = value, hasUnsavedChanges = true) }
    }

    fun onAllergyInputChange(value: String) {
        _uiState.update { it.copy(allergyInput = value) }
    }

    fun onMedicationInputChange(value: String) {
        _uiState.update { it.copy(medicationInput = value) }
    }

    fun addAllergiesFromInput() {
        _uiState.update { state ->
            val merged = mergeEntries(state.allergies, state.allergyInput)
            state.copy(
                allergies = merged,
                allergyInput = "",
                hasUnsavedChanges = merged != state.allergies || state.hasUnsavedChanges
            )
        }
    }

    fun removeAllergy(item: String) {
        _uiState.update { state ->
            state.copy(allergies = state.allergies - item, hasUnsavedChanges = true)
        }
    }

    fun addMedicationsFromInput() {
        _uiState.update { state ->
            val merged = mergeEntries(state.chronicMedications, state.medicationInput)
            state.copy(
                chronicMedications = merged,
                medicationInput = "",
                hasUnsavedChanges = merged != state.chronicMedications || state.hasUnsavedChanges
            )
        }
    }

    fun removeMedication(item: String) {
        _uiState.update { state ->
            state.copy(
                chronicMedications = state.chronicMedications - item,
                hasUnsavedChanges = true
            )
        }
    }

    fun saveMedicalCard() {
        val current = _uiState.value
        val trimmedName = current.fullName.trim()
        if (trimmedName.isBlank()) {
            _events.tryEmit("Lütfen ad soyad bilgisini girin.")
            return
        }

        val finalAllergies = mergeEntries(current.allergies, current.allergyInput)
        val finalMeds = mergeEntries(current.chronicMedications, current.medicationInput)
        val cardToSave = MedicalCard(
            fullName = trimmedName,
            bloodType = current.bloodType.trim(),
            allergies = finalAllergies,
            chronicMedications = finalMeds,
            emergencyNote = current.emergencyNote.trim()
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            medicalCardRepository.save(cardToSave)
            formInitializedFromStorage = true
            _uiState.update {
                it.copy(
                    savedCard = cardToSave,
                    fullName = cardToSave.fullName,
                    bloodType = cardToSave.bloodType,
                    allergies = cardToSave.allergies,
                    chronicMedications = cardToSave.chronicMedications,
                    emergencyNote = cardToSave.emergencyNote,
                    allergyInput = "",
                    medicationInput = "",
                    hasUnsavedChanges = false,
                    isSaving = false
                )
            }
            if (_uiState.value.lockScreenNotificationEnabled) {
                notificationManager.showOrUpdatePersistentNotification(
                    cardToSave,
                    _uiState.value.contacts
                )
            }
            _events.tryEmit("Tıbbi kimlik kartı kaydedildi.")
        }
    }

    fun openAddContactDialog() {
        _uiState.update { it.copy(isContactDialogVisible = true, editingContact = null) }
    }

    fun openEditContactDialog(contact: EmergencyContactEntity) {
        _uiState.update { it.copy(isContactDialogVisible = true, editingContact = contact) }
    }

    fun dismissContactDialog() {
        _uiState.update { it.copy(isContactDialogVisible = false, editingContact = null) }
    }

    fun saveContact(
        fullName: String,
        phoneNumber: String,
        relationship: String,
        isPrimary: Boolean
    ) {
        val cleanName = fullName.trim()
        val cleanPhone = phoneNumber.trim()
        if (cleanName.isBlank() || cleanPhone.isBlank()) {
            _events.tryEmit("Ad soyad ve telefon numarası zorunludur.")
            return
        }

        val existing = _uiState.value.editingContact
        val entity = EmergencyContactEntity(
            id = existing?.id ?: 0L,
            fullName = cleanName,
            phoneNumber = cleanPhone,
            relationship = relationship.trim(),
            isPrimary = isPrimary
        )

        viewModelScope.launch {
            contactRepository.saveContact(entity)
            _uiState.update { it.copy(isContactDialogVisible = false, editingContact = null) }
            _events.tryEmit(
                if (existing == null) "Acil durum kişisi eklendi."
                else "Acil durum kişisi güncellendi."
            )
        }
    }

    fun setPrimaryContact(contact: EmergencyContactEntity) {
        viewModelScope.launch {
            contactRepository.setPrimary(contact)
            _events.tryEmit("${contact.fullName} birincil acil kişi olarak ayarlandı.")
        }
    }

    fun deleteContact(contact: EmergencyContactEntity) {
        viewModelScope.launch {
            contactRepository.deleteContact(contact)
            _events.tryEmit("${contact.fullName} silindi.")
        }
    }

    fun hasNotificationPermission(): Boolean = notificationManager.hasNotificationPermission()

    fun setLockScreenNotificationEnabled(enabled: Boolean) {
        if (!enabled) {
            notificationManager.setLockScreenNotificationEnabled(false)
            notificationManager.cancelPersistentNotification()
            _uiState.update { it.copy(lockScreenNotificationEnabled = false) }
            _events.tryEmit("Kilit ekranı acil bilgi bildirimi kapatıldı.")
            return
        }

        val cardForNotification = resolveCardForDisplay()
        if (cardForNotification == null) {
            _events.tryEmit("Önce tıbbi kimlik kartında en azından ad soyad ve kan grubunu kaydedin.")
            return
        }

        if (!notificationManager.hasNotificationPermission()) {
            _events.tryEmit("Kilit ekranı bildirimi için bildirim izni gereklidir.")
            return
        }

        val shown = notificationManager.showOrUpdatePersistentNotification(
            card = cardForNotification,
            contacts = _uiState.value.contacts
        )
        notificationManager.setLockScreenNotificationEnabled(shown)
        _uiState.update { it.copy(lockScreenNotificationEnabled = shown) }
        _events.tryEmit(
            if (shown) "Kilit ekranı acil bilgi bildirimi aktifleştirildi."
            else "Bildirim gösterilemedi. Uygulama bildirim ayarlarını kontrol edin."
        )
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        if (granted) {
            setLockScreenNotificationEnabled(true)
        } else {
            notificationManager.setLockScreenNotificationEnabled(false)
            _uiState.update { it.copy(lockScreenNotificationEnabled = false) }
            _events.tryEmit("Bildirim izni verilmediği için kilit ekranı bildirimi açılamadı.")
        }
    }

    fun openQrDialog() {
        if (resolveCardForDisplay() == null) {
            _events.tryEmit("QR kod oluşturmak için önce ad soyad girip tıbbi kartı kaydedin.")
            return
        }
        _uiState.update { it.copy(isQrDialogVisible = true) }
    }

    fun dismissQrDialog() {
        _uiState.update { it.copy(isQrDialogVisible = false) }
    }

    fun resolveCardForDisplay(): MedicalCard? {
        val state = _uiState.value
        state.savedCard?.let { return it }
        if (state.fullName.isBlank()) return null
        return MedicalCard(
            fullName = state.fullName.trim(),
            bloodType = state.bloodType,
            allergies = state.allergies,
            chronicMedications = state.chronicMedications,
            emergencyNote = state.emergencyNote.trim()
        )
    }

    private fun mergeEntries(existing: List<String>, rawInput: String): List<String> {
        val additions = rawInput.split(',', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (additions.isEmpty()) return existing
        val result = existing.toMutableList()
        for (item in additions) {
            if (result.none { it.equals(item, ignoreCase = true) }) {
                result.add(item)
            }
        }
        return result
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appContext = context.applicationContext
            return MedicalViewModel(
                medicalCardRepository = AppContainer.medicalCardRepository,
                contactRepository = EmergencyContactRepository(appContext),
                notificationManager = MedicalNotificationManager(appContext)
            ) as T
        }
    }
}
