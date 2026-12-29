package com.granulyx.fm

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.*
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.granulyx.fm.data.*
import com.granulyx.fm.domain.CleanupPolicy
import com.granulyx.fm.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File

internal enum class CleanerPhase { IDLE, SCANNING, READY, DELETING, COMPLETED, FAILED }
internal data class CleanerUiState(val phase: CleanerPhase = CleanerPhase.IDLE, val scan: CleanupScan? = null,
    val selected: Set<String> = emptySet(), val folder: String? = null, val showAllBackups: Boolean = false,
    val outcomes: List<CleanupOutcome> = emptyList(), val confirmation: Boolean = false,
    val checked: Int = 0, val total: Int = 0, val message: String? = null) {
    val working get() = phase == CleanerPhase.SCANNING || phase == CleanerPhase.DELETING
    val visibleItems get() = scan?.items.orEmpty().filter { showAllBackups || CleanupPolicy.old(it,System.currentTimeMillis()) || !it.eligible }
    val selectedItems get() = scan?.items.orEmpty().filter { it.id in selected && it.eligible }
}
internal class StorageCleanerViewModel(private val owner: GranulyxViewModel, private val saved: SavedStateHandle) : ViewModel() {
    private val app = owner.app
    private val service = StorageCleanerService(app.cacheDir,app.filesDir,app.database,app.drafts,SafBackupDocuments(app.contentResolver),app.storageGuard,owner::cleanupProtection)
    private val mutable = MutableStateFlow(CleanerUiState(showAllBackups = saved["cleaner_show_all"] ?: false))
    val state = mutable.asStateFlow()
    @Volatile private var stopRequested = false
    private var job: Job? = null
    private val selectedFingerprints = (saved.get<List<String>>("cleaner_selected") ?: emptyList()).zip(saved.get<List<String>>("cleaner_fingerprints") ?: emptyList()).toMap().toMutableMap()
    init { viewModelScope.launch {
        try { app.initialization.await(); mutable.update { it.copy(folder = app.cleanerPreferences.folder(),outcomes = service.interruptedOutcomes()) } }
        catch(e: Exception) { mutable.update { it.copy(message = e.message ?: "Cleaner preferences unavailable.") } }
    } }
    fun scan(retryIds: Set<String> = emptySet()) {
        if(state.value.working) return
        mutable.update { it.copy(phase = CleanerPhase.SCANNING,confirmation = false,message = null,checked = 0,total = 0) }
        job = viewModelScope.launch {
            try {
                app.initialization.await()
                val folder = app.cleanerPreferences.folder()
                val result = service.scan(folder) { count,total -> mutable.update { it.copy(checked = count,total = total) } }
                val selected = result.items.filter { it.eligible && (selectedFingerprints[it.id] == it.fingerprint || it.id in retryIds) }.map { it.id }.toSet()
                selectedFingerprints.clear(); result.items.filter { it.id in selected }.forEach { selectedFingerprints[it.id] = it.fingerprint }; rememberSelection()
                mutable.update { it.copy(phase = CleanerPhase.READY,scan = result,folder = folder,selected = selected) }
            } catch(e: CancellationException) { mutable.update { it.copy(phase = CleanerPhase.IDLE) }; throw e }
            catch(e: Exception) { mutable.update { it.copy(phase = CleanerPhase.FAILED,message = e.message ?: "Scan failed.") } }
        }
    }
    private fun rememberSelection() { saved["cleaner_selected"] = selectedFingerprints.keys.toList(); saved["cleaner_fingerprints"] = selectedFingerprints.values.toList() }
    fun select(ids: Set<String>, checked: Boolean) {
        if(state.value.working) return
        state.value.visibleItems.filter { it.id in ids && it.eligible }.forEach { if(checked) selectedFingerprints[it.id] = it.fingerprint else selectedFingerprints.remove(it.id) }
        rememberSelection(); mutable.update { it.copy(selected = selectedFingerprints.keys.toSet(),confirmation = false) }
    }
    fun clearSelection() { if(state.value.working) return; selectedFingerprints.clear(); rememberSelection(); mutable.update { it.copy(selected = emptySet(),confirmation = false) } }
    fun showAll(value: Boolean) { saved["cleaner_show_all"] = value; mutable.update { it.copy(showAllBackups = value,confirmation = false) }; if(!value) { val visible = state.value.visibleItems.map { it.id }.toSet(); selectedFingerprints.keys.retainAll(visible); rememberSelection(); mutable.update { it.copy(selected = selectedFingerprints.keys.toSet()) } } }
    fun review() { if(!state.value.working && state.value.selectedItems.isNotEmpty()) mutable.update { it.copy(confirmation = true) } }
    fun cancelReview() { mutable.update { it.copy(confirmation = false) } }
    fun stop() { if(state.value.phase == CleanerPhase.SCANNING) job?.cancel() else stopRequested = true }
    fun deletePermanently() {
        val current = state.value
        if(!current.confirmation || current.working || current.selectedItems.isEmpty()) return
        val selection = CleanupSelection(current.scan?.id ?: return,current.selected)
        stopRequested = false
        mutable.update { it.copy(phase = CleanerPhase.DELETING,confirmation = false,checked = 0,total = current.selectedItems.size) }
        job = viewModelScope.launch {
            try {
                val outcomes = service.deleteConfirmed(selection,{ stopRequested }) { count,total -> mutable.update { it.copy(checked = count,total = total) } }
                owner.refreshRecoveredAfterCleanup()
                selectedFingerprints.clear(); rememberSelection()
                mutable.update { it.copy(phase = CleanerPhase.COMPLETED,outcomes = outcomes,selected = emptySet(),scan = null) }
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { mutable.update { it.copy(phase = CleanerPhase.FAILED,message = e.message ?: "Deletion failed. Scan again.") } }
        }
    }
    fun chooseFolder(uri: Uri?, flags: Int) {
        if(uri == null || state.value.working) return
        viewModelScope.launch {
            try {
                val grant = flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                require(grant and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0) { "Read access was not granted." }
                app.contentResolver.takePersistableUriPermission(uri,grant)
                val old = app.cleanerPreferences.folder()
                app.cleanerPreferences.setFolder(uri.toString())
                if(old != null && old != uri.toString()) releaseFolder(old)
                clearSelection(); mutable.update { it.copy(folder = uri.toString(),scan = null) }; scan()
            } catch(e: Exception) { mutable.update { it.copy(message = "Folder access failed: ${e.message}") } }
        }
    }
    private fun releaseFolder(folder: String) {
        val uri = Uri.parse(folder)
        app.contentResolver.persistedUriPermissions.find { it.uri == uri }?.let { grant ->
            val flags = (if(grant.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or (if(grant.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
            runCatching { app.contentResolver.releasePersistableUriPermission(uri,flags) }
        }
    }
    fun forgetFolder() {
        if(state.value.working) return
        viewModelScope.launch { try { state.value.folder?.let(::releaseFolder); app.cleanerPreferences.setFolder(null); clearSelection(); mutable.update { it.copy(folder = null,scan = null) }; scan() } catch(e: Exception) { mutable.update { it.copy(message = e.message) } } }
    }
    fun retry() = scan(state.value.outcomes.filter { it.disposition != CleanupDisposition.DELETED }.map { it.itemId }.toSet())
    companion object { fun factory(owner: GranulyxViewModel) = viewModelFactory { initializer { StorageCleanerViewModel(owner,createSavedStateHandle()) } } }
}
