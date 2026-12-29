package com.granulyx.fm.guide

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import com.granulyx.fm.GranulyxApplication
import com.granulyx.fm.data.GuidePreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class GuidePage { CLOSED, HELP, TOUR }
enum class DemoResultTab { TABLE, CHART, OVERLAY }
enum class DemoExport { CSV, PDF, JSON, ZIP }
data class GuideUiState(
    val page: GuidePage = GuidePage.CLOSED, val topic: Int = -1, val step: Int = 0,
    val returnToHelp: Boolean = false, val darkTray: Boolean = true,
    val touching: Boolean = false, val markerCovered: Boolean = false, val captureChecked: Boolean = false,
    val resultTab: DemoResultTab = DemoResultTab.TABLE, val demoSaved: Boolean = false,
    val demoReopened: Boolean = false, val selectA: Boolean = false, val selectB: Boolean = false,
    val compared: Boolean = false, val export: DemoExport? = null,
    val invitationVisible: Boolean = false, val preferenceFailed: Boolean = false
)

/** Owns learning state only; there is no camera, analysis, settings or report repository here. */
class GuideViewModel(private val saved: SavedStateHandle, private val preferences: GuidePreferences) : ViewModel() {
    private inline fun <reified T : Enum<T>> enumValue(key: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == saved.get<String>(key) } ?: fallback
    private val mutable = MutableStateFlow(GuideUiState(
        page = enumValue("page", GuidePage.CLOSED), topic = (saved.get<Int>("topic") ?: -1).coerceIn(-1, helpTopics.lastIndex),
        step = (saved.get<Int>("step") ?: 0).coerceIn(0, tourSteps.lastIndex), returnToHelp = saved["returnToHelp"] ?: false,
        darkTray = saved["darkTray"] ?: true, touching = saved["touching"] ?: false,
        markerCovered = saved["markerCovered"] ?: false, captureChecked = saved["captureChecked"] ?: false,
        resultTab = enumValue("resultTab", DemoResultTab.TABLE), demoSaved = saved["demoSaved"] ?: false,
        demoReopened = saved["demoReopened"] ?: false, selectA = saved["selectA"] ?: false,
        selectB = saved["selectB"] ?: false, compared = saved["compared"] ?: false,
        export = DemoExport.entries.firstOrNull { it.name == saved.get<String>("export") }
    ))
    val state: StateFlow<GuideUiState> = mutable.asStateFlow()
    private var handledInSession = false
    init {
        viewModelScope.launch {
            try {
                val handled = preferences.invitationHandled()
                mutable.value = mutable.value.copy(invitationVisible = !handled && !handledInSession)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.value = mutable.value.copy(preferenceFailed = true)
            }
        }
    }
    private fun update(transform: (GuideUiState) -> GuideUiState) {
        val next = transform(mutable.value)
        // Only primitive learning choices enter the activity's saved state.
        saved["page"] = next.page.name; saved["topic"] = next.topic; saved["step"] = next.step
        saved["returnToHelp"] = next.returnToHelp; saved["darkTray"] = next.darkTray
        saved["touching"] = next.touching; saved["markerCovered"] = next.markerCovered
        saved["captureChecked"] = next.captureChecked; saved["resultTab"] = next.resultTab.name
        saved["demoSaved"] = next.demoSaved; saved["demoReopened"] = next.demoReopened
        saved["selectA"] = next.selectA; saved["selectB"] = next.selectB; saved["compared"] = next.compared
        saved["export"] = next.export?.name
        mutable.value = next
    }
    fun openHelp() = update { it.copy(page = GuidePage.HELP) }
    fun topic(index: Int) = update { it.copy(topic = if (it.topic == index) -1 else index.coerceIn(0, helpTopics.lastIndex)) }
    fun startTour() {
        val before = mutable.value
        update { GuideUiState(page = GuidePage.TOUR, returnToHelp = before.page == GuidePage.HELP,
            topic = before.topic, preferenceFailed = before.preferenceFailed) }
        handleInvitation()
    }
    fun skipInvitation() = handleInvitation()
    private fun handleInvitation() {
        handledInSession = true
        mutable.value = mutable.value.copy(invitationVisible = false)
        viewModelScope.launch {
            try { preferences.setInvitationHandled(true) }
            catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.value = mutable.value.copy(preferenceFailed = true)
            }
        }
    }
    fun close() = update { it.copy(page = GuidePage.CLOSED) }
    fun endTour() = update { it.copy(page = if (it.returnToHelp) GuidePage.HELP else GuidePage.CLOSED) }
    fun back() {
        when {
            state.value.page == GuidePage.HELP -> close()
            state.value.step > 0 -> chapter(state.value.step - 1)
            else -> endTour()
        }
    }
    fun next() { if (state.value.step == tourSteps.lastIndex) endTour() else chapter(state.value.step + 1) }
    fun chapter(index: Int) = update { it.copy(step = index.coerceIn(0, tourSteps.lastIndex)) }
    fun darkTray(value: Boolean) = update { it.copy(darkTray = value) }
    fun touching(value: Boolean) = update { it.copy(touching = value) }
    fun markerCovered(value: Boolean) = update { it.copy(markerCovered = value, captureChecked = false) }
    fun demoCapture() = update { if (it.markerCovered) it.copy(captureChecked = true) else it.copy(step = 3, captureChecked = true) }
    fun resultTab(tab: DemoResultTab) = update { it.copy(resultTab = tab) }
    fun demoSave() = update { it.copy(demoSaved = true) }
    fun demoReopen() = update { it.copy(demoReopened = it.demoSaved) }
    fun selectA(value: Boolean) = update { it.copy(selectA = value, compared = false) }
    fun selectB(value: Boolean) = update { it.copy(selectB = value, compared = false) }
    fun demoCompare() = update { it.copy(compared = it.selectA && it.selectB) }
    fun demoExport(format: DemoExport) = update { it.copy(export = format) }

    companion object {
        val Factory = viewModelFactory { initializer {
            GuideViewModel(createSavedStateHandle(), (this[APPLICATION_KEY] as GranulyxApplication).guidePreferences)
        } }
    }
}
