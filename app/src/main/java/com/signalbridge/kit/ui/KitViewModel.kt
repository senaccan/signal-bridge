package com.signalbridge.kit.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import com.signalbridge.core.contracts.KitRepository
import com.signalbridge.core.di.AppContainer
import com.signalbridge.kit.ReadinessCalculator
import com.signalbridge.kit.data.HouseholdSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Kalem ekleme/düzenleme penceresinin durumu. Pencere kapalıysa [KitUiState.editor] null'dır. */
data class KitEditorState(
    val id: Long = 0,
    val name: String = "",
    val category: KitCategory = KitCategory.WATER,
    val quantityText: String = "1",
    val unit: String = defaultUnitFor(KitCategory.WATER),
    val expiryDate: LocalDate? = null,
    val nameError: Boolean = false,
    val quantityError: Boolean = false
) {
    val isEditing: Boolean get() = id != 0L
}

/** Ekranın tek seferde çizdiği bütün veri. */
data class KitUiState(
    val items: List<KitItem> = emptyList(),
    val householdSize: Int = 2,
    val score: Int = 0,
    val missing: List<ReadinessCalculator.MissingItem> = emptyList(),
    val expiredCount: Int = 0,
    val editor: KitEditorState? = null,
    val pendingDelete: KitItem? = null
)

/** Su litre, diğer kategoriler adet olarak başlar; kullanıcı birimi değiştirebilir. */
fun defaultUnitFor(category: KitCategory): String =
    if (category == KitCategory.WATER) "litre" else "adet"

/**
 * Afet çantası ekranının mantığı (Modül B).
 *
 * Envanter (Room) ve hane kişi sayısı (HouseholdSettings) birlikte izlenir; ikisinden biri
 * değişince puan ve eksik malzeme listesi kendiliğinden yeniden hesaplanır.
 */
class KitViewModel(
    private val repository: KitRepository,
    private val settings: HouseholdSettings
) : ViewModel() {

    private val editor = MutableStateFlow<KitEditorState?>(null)
    private val pendingDelete = MutableStateFlow<KitItem?>(null)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val uiState: StateFlow<KitUiState> = combine(
        repository.getAll(),
        settings.householdSize,
        editor,
        pendingDelete
    ) { items, size, editorState, deleteTarget ->
        val readiness = ReadinessCalculator.calculate(items, size)
        KitUiState(
            items = items,
            householdSize = size,
            score = readiness.score,
            missing = readiness.missing,
            expiredCount = readiness.expiredCount,
            editor = editorState,
            pendingDelete = deleteTarget
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KitUiState())

    // ---- Hane kişi sayısı ----

    /** +1 / -1 düğmeleri için. Sınırları (1–20) HouseholdSettings kendisi korur. */
    fun changeHouseholdSize(delta: Int) {
        settings.setHouseholdSize(settings.householdSize.value + delta)
    }

    // ---- Ekleme / düzenleme penceresi ----

    fun openAddDialog() {
        editor.value = KitEditorState()
    }

    fun openEditDialog(item: KitItem) {
        editor.value = KitEditorState(
            id = item.id,
            name = item.name,
            category = item.category,
            quantityText = item.quantity.toString(),
            unit = item.unit,
            expiryDate = item.expiryDate
        )
    }

    fun dismissEditor() {
        editor.value = null
    }

    fun onNameChange(value: String) {
        editor.value = editor.value?.copy(name = value, nameError = false)
    }

    fun onCategoryChange(category: KitCategory) {
        val current = editor.value ?: return
        // Birim hâlâ eski kategorinin varsayılanıysa yeni kategorinin varsayılanına geç.
        val newUnit =
            if (current.unit == defaultUnitFor(current.category)) defaultUnitFor(category) else current.unit
        editor.value = current.copy(category = category, unit = newUnit)
    }

    fun onQuantityChange(value: String) {
        editor.value = editor.value?.copy(
            quantityText = value.filter { it.isDigit() }.take(4),
            quantityError = false
        )
    }

    fun onUnitChange(value: String) {
        editor.value = editor.value?.copy(unit = value)
    }

    fun onExpiryDateChange(date: LocalDate?) {
        editor.value = editor.value?.copy(expiryDate = date)
    }

    fun save() {
        val current = editor.value ?: return
        val name = current.name.trim()
        val quantity = current.quantityText.toIntOrNull()

        if (name.isEmpty() || quantity == null || quantity < 1) {
            editor.value = current.copy(
                nameError = name.isEmpty(),
                quantityError = quantity == null || quantity < 1
            )
            return
        }

        viewModelScope.launch {
            repository.upsert(
                KitItem(
                    id = current.id,
                    name = name,
                    category = current.category,
                    quantity = quantity,
                    unit = current.unit.trim().ifEmpty { defaultUnitFor(current.category) },
                    expiryDate = current.expiryDate
                )
            )
            editor.value = null
            _events.tryEmit(if (current.isEditing) "Kalem güncellendi" else "Kalem eklendi")
        }
    }

    // ---- Silme (onaylı) ----

    fun requestDelete(item: KitItem) {
        pendingDelete.value = item
    }

    fun cancelDelete() {
        pendingDelete.value = null
    }

    fun confirmDelete() {
        val target = pendingDelete.value ?: return
        viewModelScope.launch {
            repository.delete(target)
            pendingDelete.value = null
            _events.tryEmit("Kalem silindi")
        }
    }

    class Factory(context: Context) : ViewModelProvider.Factory {
        private val appContext = context.applicationContext

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            KitViewModel(AppContainer.kitRepository, HouseholdSettings.get(appContext)) as T
    }
}