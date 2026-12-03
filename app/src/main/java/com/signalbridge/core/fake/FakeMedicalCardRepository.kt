package com.signalbridge.core.fake

import com.signalbridge.core.contracts.MedicalCard
import com.signalbridge.core.contracts.MedicalCardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Bellekte tutulan sahte tıbbi kart. Uygulama kapanınca sıfırlanır. */
class FakeMedicalCardRepository : MedicalCardRepository {

    private val card = MutableStateFlow<MedicalCard?>(
        MedicalCard(
            fullName = "Deneme Kullanıcı",
            bloodType = "A Rh+",
            allergies = listOf("Penisilin"),
            chronicMedications = listOf("Astım spreyi"),
            emergencyNote = "Sahte veri"
        )
    )

    override fun getCard(): Flow<MedicalCard?> = card.asStateFlow()

    override suspend fun save(card: MedicalCard) {
        this.card.value = card
    }
}
