package com.granulyx.fm

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.granulyx.fm.cv.AnalysisPipeline
import com.granulyx.fm.data.*
import com.granulyx.fm.domain.ReportExporter
import com.granulyx.fm.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GranulyxApplication : Application() {
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) com.granulyx.fm.ui.DisplayImages.trim()
    }
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val storageGuard = StorageOperationGuard()
    val cleanerPreferences by lazy { CleanerPreferencesRepository(this) }
    val database by lazy { GranulyxDatabase.open(this) }
    val repository by lazy { RoomAnalysisRepository(database, File(filesDir, "analyses")) }
    val settings by lazy { SettingsRepository(this, database) }
    val guidePreferences by lazy { GuidePreferencesRepository(this) }
    val appearance by lazy { AppearancePreferencesRepository(this) }
    val pipeline by lazy { AnalysisPipeline() }
    internal val pilotStore by lazy { PilotStore(File(filesDir, "pilot-v1.json")) }
    val research by lazy { ResearchStore(database) }
    val drafts by lazy { DurableDrafts(File(filesDir, "drafts")) }
    val backups by lazy { BackupService(database, File(filesDir, "analyses"), File(filesDir,"references"), File(filesDir,"restore-staging")) }
    val initialization by lazy {
        applicationScope.async {
            storageGuard.operation().use {
            repository.recover()
            research.initialize()
            val imageReferences = database.analysisDao().legacyImages().map { it.imagePath }
            val draftProblem = runCatching { drafts.reconcile(database.analysisDao().ids().toSet(),imageReferences) }.exceptionOrNull()?.let { it.message ?: "Draft journal cannot be read." }
            backups.recover()
            val captureRoot = SafeStorage.child(cacheDir,"captures")
            captureRoot.listFiles()?.filter { it.isDirectory && it.canonicalFile.parentFile == captureRoot && !SafeStorage.isReferenced(it,imageReferences) }?.forEach { SafeStorage.remove(captureRoot,it) }
            draftProblem
            }
        }
    }
}
enum class Screen { HOME, SETUP, CAPTURE, REGION, ANALYSIS, RESULTS, HISTORY, COMPARE, SETTINGS, LIBRARY, TRAY, LAB, REPEAT, VERSIONS, REFERENCE, CLEANER }
/** Unsaved form values are UI state; they never change a capture profile by themselves. */
data class SettingsDraft(val darkTray: Boolean, val printVerified: Boolean, val debug: Boolean, val density: String, val thickness: String, val quickDark: Boolean = false) {
    companion object {
        fun from(value: UserSettings) = SettingsDraft(value.profile.background == Background.DARK, value.profile.printScaleVerified,
            value.debug, value.assumptions.densityKgPerM3.toString(), value.assumptions.thicknessFactor.toString(), value.quickProfile.background == Background.DARK)
    }
}
data class NavigationCommand(val screen: Screen, val reportId: String? = null, val id: String = UUID.randomUUID().toString())
data class AppState(
    val screen: Screen = Screen.HOME, val ready: Boolean = false,
    val settings: UserSettings = UserSettings(), val sampleId: String = "", val analysis: AnalysisState = AnalysisState.Idle,
    val result: AnalysisResult? = null, val saved: Boolean = false, val busy: Boolean = false,
    val message: String? = null, val history: List<AnalysisSummary> = emptyList(), val selected: Set<String> = emptySet(),
    val comparison: List<AnalysisResult> = emptyList(), val stagingDirectory: String? = null,
    val detailReport: AnalysisResult? = null, val detailId: String? = null,
    val pendingNavigation: NavigationCommand? = null, val replacementDestination: Screen? = null,
    val appearance: AppearancePreferences = AppearancePreferences(), val settingsDraft: SettingsDraft? = null,
    val projects: List<ProjectRecord> = emptyList(), val samples: List<SampleRecord> = emptyList(),
    val projectId: String = ResearchStore.DEFAULT_PROJECT, val sampleUuid: String? = null,
    val laboratories: List<LaboratoryRecord> = emptyList(), val verifications: List<TrayVerification> = emptyList(),
    val links: List<AnalysisLinkEntity> = emptyList(), val recoveredDraft: DraftSession? = null, val draftProblem: String? = null,
    val researchReport: AnalysisResult? = null, val repeatability: RepeatabilityResult? = null,
    val labPreview: Map<String, List<Double>>? = null, val labPreviewSource: String = "", val labPreviewConfiguration: SieveConfiguration? = null,
    val backupPreview: BackupPreview? = null, val referenceImage: com.granulyx.fm.cv.ReferenceImage? = null, val referenceTargetId: String? = null, val referenceSourcePath: String? = null,
    val captureProtocol: CaptureProtocol = CaptureProtocol.CONTROLLED_TRAY,
    val flatSurfaceConfirmed: Boolean = false, val quickDraft: DraftSession? = null,
    val pendingCaptureProtocol: CaptureProtocol? = null
) {
    val displayedReport: AnalysisResult? get() = if (detailId != null) detailReport else result
    val displayedSaved: Boolean get() = detailId != null || saved
    val captureSupported: Boolean get() = settings.configuration == DefaultCoarseConfiguration
    val captureProfile: CalibrationProfile get() = if(captureProtocol == CaptureProtocol.CONTROLLED_TRAY) settings.profile else settings.quickProfile
    val trayReady: Boolean get() = verifications.any { com.granulyx.fm.domain.TrayReadiness.matches(it, captureProfile) }
}
class GranulyxViewModel(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    internal val app = application as GranulyxApplication
    internal val mutable = MutableStateFlow(AppState(captureProtocol = runCatching { CaptureProtocol.valueOf(saved.get<String>("capture_protocol") ?: "CONTROLLED_TRAY") }.getOrDefault(CaptureProtocol.CONTROLLED_TRAY), flatSurfaceConfirmed = saved["quick_flat_confirmed"] ?: false, settingsDraft = if (saved.get<Boolean>("settings_draft_ready") == true)
        SettingsDraft(saved["draft_dark"] ?: true, saved["draft_verified"] ?: false, saved["draft_debug"] ?: false,
            saved["draft_density"] ?: "", saved["draft_thickness"] ?: "", saved["draft_quick_dark"] ?: false) else null))
    val state: StateFlow<AppState> = mutable.asStateFlow()
    // The NavController owns visible destinations; screen/detailId are observation
    // mirrors for workflow handlers. Suppress those mirrors in the UI stream.
    internal val presentation = mutable.distinctUntilChanged { old, new -> old.copy(screen = new.screen, detailId = new.detailId) == new }
        .stateIn(viewModelScope, SharingStarted.Eagerly, mutable.value)
    internal var job: Job? = null
    internal var regionUpdateJob: Job? = null
    private var reportNavigationJob: Job? = null
    internal val captureLeases = java.util.concurrent.ConcurrentHashMap<String,StorageOperationGuard.Lease>()
    internal val referenceLeases = java.util.concurrent.ConcurrentHashMap<String,StorageOperationGuard.Lease>()
    private var captureRequest: AnalysisRequest? = null
    init {
        viewModelScope.launch {
            try { app.appearance.preferences.collect { value -> mutable.update { it.copy(appearance = value) } } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(message = "Appearance preferences unavailable. Default appearance remains usable.") } }
        }
        viewModelScope.launch {
            try {
                val startupProblem = app.initialization.await()
                val recovered = runCatching { app.drafts.current() }
                val draftProblem = startupProblem ?: recovered.exceptionOrNull()?.let { it.message ?: "Draft journal cannot be read." }
                val settings = app.settings.load()
                // Ready means initial library observations are available. Otherwise a slow
                // device can publish an empty project/history and change it during a tour.
                val projects = app.research.observeProjects().first()
                val samples = app.research.observeSamples().first()
                val laboratories = app.research.observeLaboratory().first()
                val verifications = app.research.observeVerifications().first()
                val links = app.research.observeLinks().first()
                val history = app.repository.observeHistory().first()
                mutable.update { it.copy(settings = settings, ready = true, projects = projects, samples = samples,
                    laboratories = laboratories, verifications = verifications, links = links, history = history,
                    recoveredDraft = recovered.getOrNull(), draftProblem = draftProblem, sampleId = "Sample-01") }
                observeResearch()
                app.repository.observeHistory().collect { rows -> mutable.update { it.copy(history = rows) } }
            } catch (e: Exception) { error("Cannot initialize storage: ${e.message}") }
        }
    }
    /** Requests navigation; the NavController owns the actual back stack. */
    fun go(screen: Screen) { mutable.update { it.copy(screen = screen, message = null, detailId = null, detailReport = null, pendingNavigation = NavigationCommand(screen)) } }
    fun acknowledgeNavigation(id: String) { mutable.update { if (it.pendingNavigation?.id == id) it.copy(pendingNavigation = null) else it } }
    fun mainTabSelected() {
        reportNavigationJob?.cancel()
        mutable.update { it.copy(pendingNavigation = null) }
    }
    fun screenShown(screen: Screen, reportId: String? = null) {
        mutable.update { it.copy(screen = screen, detailId = reportId) }
    }
    fun requestNewAnalysis(destination: Screen = Screen.SETUP) {
        if (state.value.busy) return
        if (state.value.quickDraft != null) { go(Screen.REGION); return }
        if (state.value.result != null && !state.value.saved) mutable.update { it.copy(replacementDestination = destination) }
        else if (destination == Screen.CAPTURE) prepareSampleAndCamera() else { if(destination == Screen.SETUP && state.value.sampleUuid == null && state.value.sampleId == "Sample-01") newSample(); go(destination) }
    }
    fun keepDraft() { mutable.update { it.copy(replacementDestination = null, pendingCaptureProtocol = null) } }
    fun captureProtocol(value: CaptureProtocol) {
        val s = state.value
        if(s.busy || s.captureProtocol == value) return
        if(s.quickDraft != null || s.recoveredDraft != null || s.draftProblem != null) { mutable.update { it.copy(message = "Resume or discard the unfinished photograph before changing methods.") }; return }
        if(s.result != null && !s.saved) { mutable.update { it.copy(pendingCaptureProtocol = value,replacementDestination = Screen.SETUP) }; return }
        applyCaptureProtocol(value)
    }
    internal fun applyCaptureProtocol(value: CaptureProtocol) { saved["capture_protocol"] = value.name; saved["quick_flat_confirmed"] = false; mutable.update { it.copy(captureProtocol = value,flatSurfaceConfirmed = false,pendingCaptureProtocol = null) } }
    fun confirmFlatSurface(value: Boolean) { saved["quick_flat_confirmed"] = value; mutable.update { it.copy(flatSurfaceConfirmed = value) } }
    fun discardDraft() {
        val next = state.value.replacementDestination ?: return
        val stage = state.value.stagingDirectory
        val lease = try { app.storageGuard.operation() } catch(e: Exception) { mutable.update { it.copy(message = e.message) }; return }
        mutable.update { it.copy(busy = true) }
        launchStorage(lease) {
            try {
                withContext(Dispatchers.IO) {
                    stage?.let { path ->
                        val directory = File(path).canonicalFile
                        val root = File(app.drafts.root.path).canonicalFile
                        val legacyRoot = File(app.cacheDir, "captures").canonicalFile
                        check(directory.parentFile == root || directory.parentFile == legacyRoot) { "Invalid capture staging directory" }
                        val approved = if(directory.parentFile == root) root else legacyRoot
                        if(directory.exists()) SafeStorage.remove(approved,File(path))
                    }
                }
                app.drafts.current()?.let { app.drafts.discard(it.id) }
                state.value.pendingCaptureProtocol?.let(::applyCaptureProtocol)
                mutable.update { it.copy(result = null, saved = false, stagingDirectory = null, replacementDestination = null, busy = false) }
                go(next)
            } catch (e: Exception) { error("Discard failed: ${e.message}") }
        }
    }
    fun saveAppearance(value: AppearancePreferences) {
        viewModelScope.launch { try { app.appearance.save(value) } catch (e: Exception) { error("Appearance could not be saved: ${e.message}") } }
    }
    fun appearanceTheme(value: ThemePreference) = appearanceWrite { app.appearance.theme(value) }
    fun appearanceMotion(value: Boolean) = appearanceWrite { app.appearance.motion(value) }
    fun appearanceTransparency(value: Boolean) = appearanceWrite { app.appearance.transparency(value) }
    private fun appearanceWrite(write: suspend () -> Unit) {
        viewModelScope.launch {
            try { write() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(message = "Appearance could not be saved: ${e.message}") } }
        }
    }
    fun sampleId(value: String) { if (state.value.samples.find { it.id == state.value.sampleUuid }?.locked != true) mutable.update { it.copy(sampleId = value.take(120)) } }
    fun error(message: String) { mutable.update { it.copy(message = message, busy = false) } }
    fun clearMessage() { mutable.update { it.copy(message = null) } }
    fun initializeSettingsDraft() { if (state.value.ready && state.value.settingsDraft == null) editSettingsDraft { it } }
    fun editSettingsDraft(edit: (SettingsDraft) -> SettingsDraft) {
        val next = edit(state.value.settingsDraft ?: SettingsDraft.from(state.value.settings))
        saved["settings_draft_ready"] = true
        saved["draft_dark"] = next.darkTray; saved["draft_verified"] = next.printVerified; saved["draft_debug"] = next.debug
        saved["draft_density"] = next.density; saved["draft_thickness"] = next.thickness; saved["draft_quick_dark"] = next.quickDark
        mutable.update { it.copy(settingsDraft = next) }
    }
    @Synchronized fun beginCapture(cameraId: String = "back"): File? {
        val s = state.value
        if(s.quickDraft != null) { go(Screen.REGION); return null }
        if(s.busy) { mutable.update { it.copy(message = "Wait for the current operation to finish.") }; return null }
        if (!s.ready || s.sampleId.isBlank()) { error("Enter a physical sample ID before capture."); return null }
        if (!s.captureSupported) { error("Use the fixed coarse sieve configuration for this installed image-analysis algorithm."); return null }
        if (!s.trayReady) { error("Record ruler measurements in the tray wizard before capture."); return null }
        if (s.captureProtocol == CaptureProtocol.QUICK_REFERENCE && !s.flatSurfaceConfirmed) { error("Confirm both cards and stones are on the same flat matte surface."); return null }
        val sample = s.samples.find { it.id == s.sampleUuid } ?: run { error("Select or create a physical sample first."); return null }
        if (s.recoveredDraft != null || s.draftProblem != null) { error("Resume or discard the recovered draft first."); return null }
        if (s.result != null && !s.saved) { mutable.update { it.copy(replacementDestination = Screen.CAPTURE) }; return null }
        val id = UUID.randomUUID().toString()
        try { captureLeases[id] = app.storageGuard.operation() } catch(e: Exception) { mutable.update { it.copy(message = e.message) }; return null }
        val directory = app.drafts.directory(id)
        if (!directory.mkdirs()) { captureLeases.remove(id)?.close(); error("Cannot create capture storage. Check free space."); return null }
        val device = "${Build.MANUFACTURER} ${Build.MODEL} / API ${Build.VERSION.SDK_INT}"
        val p = RunProvenance(sample.id, sample.projectId, UUID.randomUUID().toString(), System.currentTimeMillis(), device, sample.notes, s.verifications.last { com.granulyx.fm.domain.TrayReadiness.matches(it, s.captureProfile) }.id)
        captureRequest = AnalysisRequest(id, sample.label, directory.path, device, cameraId, System.currentTimeMillis(), s.captureProfile.copy(printScaleVerified = true), s.settings.configuration, s.settings.assumptions, s.settings.debug, p, flatSurfaceConfirmed = s.flatSurfaceConfirmed)
        try { app.drafts.writeNow(DraftSession(id, captureRequest!!, DraftPhase.CAPTURE_PENDING)) } catch(e: Exception) { captureRequest = null; captureLeases.remove(id)?.close(); error("Cannot prepare durable capture: ${e.message}"); return null }
        try { runBlocking { app.research.lockSample(sample.id) } } catch(e: Exception) { captureRequest = null; captureLeases.remove(id)?.close(); error("Cannot lock specimen identity: ${e.message}"); return null }
        mutable.update { it.copy(analysis = AnalysisState.Capturing, busy = true, result = null, saved = false, detailId = null, detailReport = null, stagingDirectory = directory.path) }
        return File(directory, "original.partial.jpg")
    }
    fun captureFailed(id: String, message: String) {
        val lease = captureLeases.remove(id)
        if(captureRequest?.id != id) { lease?.close(); return }
        captureRequest = null
        launchStorage(lease) {
            try {
                val draft = app.drafts.current()?.copy(phase = DraftPhase.INTERRUPTED,explanation = message)
                draft?.let { app.drafts.put(it) }
                mutable.update { it.copy(busy = false,analysis = AnalysisState.Failed(message),message = message,recoveredDraft = draft) }
            } catch(e: Exception) { error("Capture recovery failed: ${e.message}") }
        }
    }

    fun captured(id: String) {
        val request = captureRequest ?: run { captureLeases.remove(id)?.close(); return }
        if(request.id != id) { captureLeases.remove(id)?.close(); return }
        captureRequest = null
        if(request.profile.protocol == CaptureProtocol.QUICK_REFERENCE) reviewQuickPhoto(request, publishPhoto = true) else runAnalysis(request, publishPhoto = true)
        captureLeases.remove(id)?.close()
    }
    fun cancel() {
        if (state.value.analysis == AnalysisState.Capturing) {
            val request=captureRequest
            captureRequest=null
            // Recovery publication must finish before another action can consume/discard the journal.
            mutable.update { it.copy(screen=Screen.ANALYSIS,analysis=AnalysisState.Cancelled,busy=true) }
            job=launchStorage {
                try {
                    val draft=app.drafts.current()?.takeIf { it.id == request?.id }?.copy(phase=DraftPhase.INTERRUPTED,explanation="Capture was cancelled; discard and recapture.")
                    draft?.let { app.drafts.put(it) }
                    mutable.update { it.copy(busy=false,recoveredDraft=draft) }
                } catch(e: Exception) {
                    mutable.update { it.copy(busy=false,message="Capture recovery failed: ${e.message}") }
                    if(e is CancellationException) throw e
                }
            }
        } else if(state.value.analysis != AnalysisState.Cancelled) job?.cancel()
    }
    fun save(replaceAfterSave: Boolean = false) {
        if (state.value.busy) return
        val report = state.value.result ?: return
        val stage = state.value.stagingDirectory ?: return
        val lease = try { app.storageGuard.operation() } catch(e: Exception) { mutable.update { it.copy(message = e.message) }; return }
        mutable.update { it.copy(busy = true) }
        launchStorage(lease) {
            try {
                app.repository.save(report, stage)
                app.drafts.current()?.takeIf { it.id == report.id }?.let { app.drafts.discard(it.id) }
                val next = if (replaceAfterSave) state.value.replacementDestination else null
                if (replaceAfterSave) state.value.pendingCaptureProtocol?.let(::applyCaptureProtocol)
                mutable.update { it.copy(saved = true, busy = false, replacementDestination = null, message = "Saved locally with image and measurement provenance.") }
                if (next == Screen.CAPTURE) prepareSampleAndCamera() else if (next != null) go(next)
            }
            catch (e: Exception) { error("Save failed: ${e.message}") }
        }
    }
    fun open(id: String) {
        reportNavigationJob?.cancel()
        reportNavigationJob = viewModelScope.launch {
            try {
                val stored = app.repository.get(id) ?: error("Saved report was not found.").let { return@launch }
                mutable.update { it.copy(screen = Screen.RESULTS, detailReport = stored.report, detailId = id, message = stored.unavailableReason, pendingNavigation = NavigationCommand(Screen.RESULTS, id)) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error("Open failed: ${e.message}") }
        }
    }
    fun loadDetail(id: String) {
        viewModelScope.launch {
            try {
                val stored = app.repository.get(id)
                if (state.value.detailId == id) mutable.update { it.copy(detailReport = stored?.report, message = stored?.unavailableReason ?: if (stored == null) "Saved report was not found." else null) }
            } catch (e: Exception) { error("Open failed: ${e.message}") }
        }
    }
    fun imageFile(report: AnalysisResult, name: String): File = if (report.id == state.value.result?.id && !state.value.saved) File(state.value.stagingDirectory ?: "", name) else File(app.repository.directory(report.id), name)
    fun select(id: String) { mutable.update { it.copy(selected = if (id in it.selected) it.selected - id else (it.selected + id).toList().takeLast(2).toSet()) } }
    fun compare() {
        reportNavigationJob?.cancel()
        reportNavigationJob = viewModelScope.launch {
            try {
                val reports = state.value.selected.mapNotNull { app.repository.get(it)?.report }
                if (reports.size != 2) { error("Select two complete saved reports."); return@launch }
                val a = reports[0]; val b = reports[1]
                val crossMethod = a.calibration.profile.protocol != b.calibration.profile.protocol && a.distribution.configuration == b.distribution.configuration
                if (!crossMethod && !com.granulyx.fm.domain.ReportCompatibility.compatible(a,b)) { error("Comparison requires matching capture protocol, profiles, sieve configuration, coverage, mass assumptions, method and versions."); return@launch }
                mutable.update { it.copy(screen = Screen.COMPARE, comparison = reports, pendingNavigation = NavigationCommand(Screen.COMPARE)) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error("Comparison failed: ${e.message}") }
        }
    }
    fun saveSettings(value: UserSettings) {
        launchStorage {
            try { val verified = state.value.verifications.any { com.granulyx.fm.domain.TrayReadiness.matches(it, value.profile) }; val quickVerified = state.value.verifications.any { com.granulyx.fm.domain.TrayReadiness.matches(it, value.quickProfile) }; val actual = value.copy(profile = value.profile.copy(printScaleVerified = verified),quickProfile = value.quickProfile.copy(printScaleVerified = quickVerified)); app.settings.save(actual); mutable.update { it.copy(settings = actual, message = "Settings saved. Existing results keep their original assumptions.") } }
            catch (e: Exception) { error("Settings could not be saved: ${e.message}") }
        }
    }
    fun export(uri: Uri?, format: String, reportId: String? = state.value.displayedReport?.id) {
        if (uri == null) return
        val currentId = reportId ?: return
        launchStorage {
            try {
                withContext(Dispatchers.IO) {
                    val saved = app.repository.get(currentId)?.report ?: throw IllegalStateException("Save this analysis before exporting")
                    app.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                        when (format) {
                            "csv" -> output.write(ReportExporter.csv(saved).toByteArray(Charsets.UTF_8))
                            "json" -> output.write(ReportJson.encodeToString(saved).toByteArray(Charsets.UTF_8))
                            "pdf" -> ResearchPdfExporter.write(saved,output)
                            "zip" -> ZipOutputStream(output).use { zip ->
                                zip.putNextEntry(ZipEntry("${saved.id}/report.json"))
                                zip.write(ReportJson.encodeToString(saved).toByteArray(Charsets.UTF_8)); zip.closeEntry()
                                saved.imageFiles.forEach { name ->
                                    zip.putNextEntry(ZipEntry("${saved.id}/$name"))
                                    File(app.repository.directory(saved.id),name).inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                                }
                            }
                            else -> throw IllegalArgumentException("Unsupported export format")
                        }
                    } ?: throw IllegalStateException("Export destination is unavailable")
                }
                mutable.update { it.copy(message = "Export complete.") }
            } catch (e: Exception) { error("Export failed: ${e.message}") }
        }
    }
    fun exportTray(uri: Uri?) {
        if(uri == null) return
        val activeProfile=state.value.captureProfile
        val variant=activeProfile.background.name.lowercase()
        launchStorage {
            try {
                withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri,"wt")?.use { output -> app.assets.open(if(activeProfile.protocol == CaptureProtocol.QUICK_REFERENCE) "trays/granulyx-quick-reference-$variant-v1.pdf" else "trays/granulyx-tray-$variant-v1.pdf").use { it.copyTo(output) } } ?: throw IllegalStateException("Destination unavailable") }
                mutable.update { it.copy(message="Tray exported. Print at actual size / 100%, then measure the scale and markers.") }
            } catch(e:Exception) { error("Tray export failed: ${e.message}") }
        }
    }
}
