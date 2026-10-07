package com.granulyx.fm

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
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
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database by lazy { GranulyxDatabase.open(this) }
    val repository by lazy { RoomAnalysisRepository(database, File(filesDir, "analyses")) }
    val settings by lazy { SettingsRepository(this, database) }
    val pipeline by lazy { AnalysisPipeline() }
    val initialization by lazy {
        applicationScope.async {
            repository.recover()
            val captureRoot = File(cacheDir,"captures").canonicalFile
            captureRoot.listFiles()?.filter { it.isDirectory && it.canonicalFile.parentFile == captureRoot }?.forEach { it.deleteRecursively() }
        }
    }
}
enum class Screen { HOME, CAPTURE, ANALYSIS, RESULTS, HISTORY, COMPARE, SETTINGS }
data class AppState(
    val screen: Screen = Screen.HOME, val ready: Boolean = false,
    val settings: UserSettings = UserSettings(), val sampleId: String = "", val analysis: AnalysisState = AnalysisState.Idle,
    val result: AnalysisResult? = null, val saved: Boolean = false, val busy: Boolean = false,
    val message: String? = null, val history: List<AnalysisSummary> = emptyList(), val selected: Set<String> = emptySet(),
    val comparison: List<AnalysisResult> = emptyList(), val stagingDirectory: String? = null
)
class GranulyxViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GranulyxApplication
    private val mutable = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = mutable.asStateFlow()
    private var job: Job? = null
    private var captureRequest: AnalysisRequest? = null
    init {
        viewModelScope.launch {
            try {
                app.initialization.await()
                val settings = app.settings.load()
                mutable.update { it.copy(settings = settings, ready = true) }
                app.repository.observeHistory().collect { rows -> mutable.update { it.copy(history = rows) } }
            } catch (e: Exception) { error("Cannot initialize storage: ${e.message}") }
        }
    }
    fun go(screen: Screen) { mutable.update { it.copy(screen = screen, message = null) } }
    fun sampleId(value: String) { mutable.update { it.copy(sampleId = value.take(120)) } }
    fun error(message: String) { mutable.update { it.copy(message = message, busy = false) } }
    fun clearMessage() { mutable.update { it.copy(message = null) } }
    fun beginCapture(cameraId: String = "back"): File? {
        val s = state.value
        if (!s.ready || s.busy || s.sampleId.isBlank()) { error("Enter a physical sample ID before capture."); return null }
        val id = UUID.randomUUID().toString()
        val directory = File(app.cacheDir, "captures/$id")
        if (!directory.mkdirs()) { error("Cannot create capture storage. Check free space."); return null }
        captureRequest = AnalysisRequest(id, s.sampleId.trim(), directory.path, "${Build.MANUFACTURER} ${Build.MODEL} / API ${Build.VERSION.SDK_INT}", cameraId, System.currentTimeMillis(), s.settings.profile, s.settings.configuration, s.settings.assumptions, s.settings.debug)
        mutable.update { it.copy(analysis = AnalysisState.Capturing, busy = true, result = null, saved = false, stagingDirectory = directory.path) }
        return File(directory, "original.jpg")
    }
    fun captureFailed(id: String, message: String) { if (captureRequest?.id != id) return; captureRequest = null; mutable.update { it.copy(busy = false, analysis = AnalysisState.Failed(message), message = message) } }
    fun captured(id: String) {
        val request = captureRequest ?: return
        if(request.id != id) return
        captureRequest = null
        mutable.update { it.copy(screen = Screen.ANALYSIS, analysis = AnalysisState.Checking) }
        job = viewModelScope.launch {
            try {
                val result = app.pipeline.analyze(request) { stage -> mutable.update { it.copy(analysis = AnalysisState.Processing(stage)) } }
                mutable.update { it.copy(screen = Screen.RESULTS, analysis = AnalysisState.Completed(result), result = result, busy = false) }
            } catch (e: CancellationException) { mutable.update { it.copy(analysis = AnalysisState.Cancelled, busy = false) }; throw e }
            catch (e: AnalysisFailure) { mutable.update { it.copy(analysis = AnalysisState.Rejected(e.code, e.message ?: "Rejected", e.action), busy = false) } }
            catch (e: Exception) { mutable.update { it.copy(analysis = AnalysisState.Failed(e.message ?: "Analysis failed"), busy = false) } }
        }
    }
    fun cancel() {
        if (state.value.analysis == AnalysisState.Capturing) {
            captureRequest = null
            mutable.update { it.copy(screen = Screen.ANALYSIS, analysis = AnalysisState.Cancelled, busy = false) }
        } else job?.cancel()
    }
    fun save() {
        if (state.value.busy) return
        val report = state.value.result ?: return
        val stage = state.value.stagingDirectory ?: return
        mutable.update { it.copy(busy = true) }
        viewModelScope.launch {
            try { app.repository.save(report, stage); mutable.update { it.copy(saved = true, busy = false, message = "Saved locally with image and measurement provenance.") } }
            catch (e: Exception) { error("Save failed: ${e.message}") }
        }
    }
    fun open(id: String) {
        viewModelScope.launch {
            try {
                val stored = app.repository.get(id) ?: error("Saved report was not found.").let { return@launch }
                mutable.update { it.copy(screen = Screen.RESULTS, result = stored.report, saved = true, stagingDirectory = null, message = stored.unavailableReason, busy = false) }
            } catch (e: Exception) { error("Open failed: ${e.message}") }
        }
    }
    fun imageFile(report: AnalysisResult, name: String): File = if (state.value.saved) File(app.repository.directory(report.id), name) else File(state.value.stagingDirectory ?: "", name)
    fun select(id: String) { mutable.update { it.copy(selected = if (id in it.selected) it.selected - id else (it.selected + id).toList().takeLast(2).toSet()) } }
    fun compare() {
        viewModelScope.launch {
            try {
                val reports = state.value.selected.mapNotNull { app.repository.get(it)?.report }
                if (reports.size != 2) { error("Select two complete saved reports."); return@launch }
                val a = reports[0]; val b = reports[1]
                if (a.distribution.configuration != b.distribution.configuration || a.distribution.coverage != b.distribution.coverage || a.distribution.method != b.distribution.method || a.assumptions != b.assumptions || a.algorithmVersion != b.algorithmVersion || a.model != b.model) { error("Comparison requires matching sieve configuration, coverage, mass assumptions, method and versions."); return@launch }
                mutable.update { it.copy(screen = Screen.COMPARE, comparison = reports) }
            } catch (e: Exception) { error("Comparison failed: ${e.message}") }
        }
    }
    fun saveSettings(value: UserSettings) {
        viewModelScope.launch {
            try { app.settings.save(value); mutable.update { it.copy(settings = value, screen = Screen.HOME, message = "Settings saved. Existing results keep their original assumptions.") } }
            catch (e: Exception) { error("Settings could not be saved: ${e.message}") }
        }
    }
    fun export(uri: Uri?, format: String) {
        if (uri == null) return
        val current = state.value.result ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val saved = app.repository.get(current.id)?.report ?: throw IllegalStateException("Save this analysis before exporting")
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
        val variant=state.value.settings.profile.background.name.lowercase()
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri,"wt")?.use { output -> app.assets.open("trays/granulyx-tray-$variant-v1.pdf").use { it.copyTo(output) } } ?: throw IllegalStateException("Destination unavailable") }
                mutable.update { it.copy(message="Tray exported. Print at actual size / 100%, then measure the scale and markers.") }
            } catch(e:Exception) { error("Tray export failed: ${e.message}") }
        }
    }
}
