package com.granulyx.fm.guide

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import com.granulyx.fm.GranulyxApplication
import com.granulyx.fm.data.ScreenTourKind
import com.granulyx.fm.data.ScreenTourPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ScreenTourPhase(val kind: ScreenTourKind) {
    SETTINGS(ScreenTourKind.SETTINGS), SETUP(ScreenTourKind.CAPTURE), CAMERA(ScreenTourKind.CAPTURE)
}

data class ScreenTourUiState(
    val phase: ScreenTourPhase? = null,
    val step: Int = 0,
    val externalPaused: Boolean = false,
    val settingsOffer: Boolean = false,
    val captureOffer: Boolean = false,
    val preferenceFailed: Boolean = false
) {
    val current: ScreenTourStep? get() = phase?.let { screenTourSteps.getValue(it).getOrNull(step) }
    val count: Int get() = phase?.let { screenTourSteps.getValue(it).size } ?: 0
}

/** Teaching state only. Scientific operations remain in the normal screen handlers. */
class ScreenTourViewModel(private val saved: SavedStateHandle, private val preferences: ScreenTourPreferences) : ViewModel() {
    private val restoredPhase = ScreenTourPhase.entries.firstOrNull { it.name == saved.get<String>("phase") }
    private val restoredStep = restoredPhase?.let { phase ->
        screenTourSteps.getValue(phase).indexOfFirst { it.id == saved.get<String>("step_id") }.coerceAtLeast(0)
    } ?: 0
    private val mutable = MutableStateFlow(ScreenTourUiState(restoredPhase, restoredStep, saved["external_paused"] ?: false))
    val state: StateFlow<ScreenTourUiState> = mutable.asStateFlow()
    private val handledInSession = mutableSetOf<ScreenTourKind>()

    init {
        ScreenTourKind.entries.forEach { kind -> viewModelScope.launch {
            try {
                val handled = preferences.screenTourHandled(kind) || kind in handledInSession
                mutable.value = when (kind) {
                    ScreenTourKind.SETTINGS -> mutable.value.copy(settingsOffer = !handled)
                    ScreenTourKind.CAPTURE -> mutable.value.copy(captureOffer = !handled)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = mutable.value.copy(preferenceFailed = true) }
        } }
    }
    private fun update(transform: (ScreenTourUiState) -> ScreenTourUiState) {
        val next = transform(mutable.value)
        saved["phase"] = next.phase?.name
        saved["step_id"] = next.current?.id
        saved["external_paused"] = next.externalPaused
        mutable.value = next
    }
    fun start(phase: ScreenTourPhase) {
        update { it.copy(phase = phase, step = 0, externalPaused = false) }
        skipOffer(phase.kind)
    }
    fun skipOffer(kind: ScreenTourKind) {
        handledInSession += kind
        update { if (kind == ScreenTourKind.SETTINGS) it.copy(settingsOffer = false) else it.copy(captureOffer = false) }
        viewModelScope.launch {
            try { preferences.setScreenTourHandled(kind, true) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = mutable.value.copy(preferenceFailed = true) }
        }
    }
    fun close() = update { it.copy(phase = null, step = 0, externalPaused = false) }
    fun next() { if (state.value.step >= state.value.count - 1) close() else update { it.copy(step = it.step + 1) } }
    fun back() { if (state.value.step == 0) close() else update { it.copy(step = it.step - 1) } }
    fun pauseExternal() { if (state.value.phase != null) update { it.copy(externalPaused = true) } }
    fun resumeExternal() = update { it.copy(externalPaused = false) }

    fun routeShown(route: String, capturingOrProcessing: Boolean) {
        if (capturingOrProcessing) { close(); return }
        when (state.value.phase) {
            ScreenTourPhase.SETTINGS -> if (route != "settings") close()
            ScreenTourPhase.SETUP -> when {
                route == "capture/setup" -> Unit
                route == "capture/camera" && state.value.step == state.value.count - 1 -> update { it.copy(phase = ScreenTourPhase.CAMERA, step = 0) }
                else -> close()
            }
            ScreenTourPhase.CAMERA -> if (route != "capture/camera") close()
            null -> Unit
        }
    }
    companion object {
        val Factory = viewModelFactory { initializer {
            ScreenTourViewModel(createSavedStateHandle(), (this[APPLICATION_KEY] as GranulyxApplication).guidePreferences)
        } }
    }
}
