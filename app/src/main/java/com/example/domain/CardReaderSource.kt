package com.example.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Abstraction separating credential tap input from gate/fare logic.
 * Currently backed by [ManualScreenCardReader] so cards and tokens can be selected on screen.
 * To add physical NFC later, implement [CardReaderSource] using Android's NfcAdapter / IsoDep
 * (or HCE) and emit [CardTapEvent] with [TapSource.NFC_ISO_DEP] without modifying gate rules.
 */
enum class TapSource(val label: String) {
    SCREEN_SELECTION("On-screen selector"),
    NFC_ISO_DEP("NFC reader (future)")
}

data class CardTapEvent(
    val credentialId: String,
    val source: TapSource = TapSource.SCREEN_SELECTION,
    val timestampMillis: Long = System.currentTimeMillis()
)

interface CardReaderSource {
    val activeSource: TapSource
    val tapEvents: Flow<CardTapEvent>
    suspend fun submitTap(credentialId: String)
}

class ManualScreenCardReader : CardReaderSource {
    override val activeSource: TapSource = TapSource.SCREEN_SELECTION

    private val _tapEvents = MutableSharedFlow<CardTapEvent>(extraBufferCapacity = 16)
    override val tapEvents: Flow<CardTapEvent> = _tapEvents.asSharedFlow()

    override suspend fun submitTap(credentialId: String) {
        _tapEvents.emit(
            CardTapEvent(
                credentialId = credentialId,
                source = activeSource,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }
}
