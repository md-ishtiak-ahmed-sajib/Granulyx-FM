package com.granulyx.fm

import android.net.Uri
import android.os.Build
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.granulyx.fm.data.*
import com.granulyx.fm.domain.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.security.MessageDigest
import java.util.UUID

internal fun GranulyxViewModel.launchStorage(lease: StorageOperationGuard.Lease? = null, block: suspend () -> Unit): Job {
    val task = viewModelScope.launch {
        try { (lease ?: app.storageGuard.operation()).use { block() } } catch(e: CancellationException) { throw e } catch(e: Exception) { mutable.update { it.copy(message = e.message ?: "Storage operation failed.") } }
    }
    if(lease != null) task.invokeOnCompletion { lease.close() }
    return task
}
internal fun GranulyxViewModel.researchAction(block: suspend () -> Unit) = launchStorage {
    try { block() } catch(e: CancellationException) { throw e } catch(e: Exception) { mutable.update { it.copy(message = e.message ?: "Operation failed. Your existing records are preserved.") } }
}
internal fun GranulyxViewModel.observeResearch() {
    viewModelScope.launch { app.research.observeProjects().collect { rows -> mutable.update { it.copy(projects = rows) } } }
    viewModelScope.launch { app.research.observeSamples().collect { rows -> mutable.update { it.copy(samples = rows) } } }
    viewModelScope.launch { app.research.observeLaboratory().collect { rows -> mutable.update { it.copy(laboratories = rows) } } }
    viewModelScope.launch { app.research.observeVerifications().collect { rows -> mutable.update { it.copy(verifications = rows) } } }
    viewModelScope.launch { app.research.observeLinks().collect { rows -> mutable.update { it.copy(links = rows) } } }
}
internal fun GranulyxViewModel.newSample(projectId: String = state.value.projectId) {
    val actualProject = if(state.value.projects.any { it.id == projectId }) projectId else ResearchStore.DEFAULT_PROJECT
    val used = state.value.samples.filter { it.projectId == actualProject }.map { it.label.lowercase(java.util.Locale.ROOT) }.toSet()
    val label = generateSequence(1) { it + 1 }.map { "Sample-${it.toString().padStart(2, '0')}" }.first { it.lowercase(java.util.Locale.ROOT) !in used }
    mutable.update { it.copy(projectId = actualProject, sampleUuid = null, sampleId = label) }
}
internal fun GranulyxViewModel.selectSample(sample: SampleRecord) { mutable.update { it.copy(projectId = sample.projectId, sampleUuid = sample.id, sampleId = sample.label, samples = it.samples.filterNot { row -> row.id == sample.id } + sample) } }
internal fun GranulyxViewModel.prepareSampleAndCamera() = researchAction {
    ensureCaptureSample()
    go(Screen.CAPTURE)
}
internal fun GranulyxViewModel.createSample(label: String) = researchAction {
    require(!state.value.busy) { "Wait for the current operation to finish." }
    val project = state.value.projectId
    val sample = SampleRecord(UUID.randomUUID().toString(),project,label.trim(),System.currentTimeMillis())
    app.research.saveSample(sample); selectSample(sample)
    mutable.update { it.copy(message = "Sample created. Add notes or lab data, or take its first photograph.") }
}
internal fun GranulyxViewModel.createProject(name: String) = researchAction { app.research.saveProject(ProjectRecord(UUID.randomUUID().toString(), name.trim(), System.currentTimeMillis())) }
internal fun GranulyxViewModel.saveNotes(sample: SampleRecord, notes: SpecimenNotes) = researchAction { app.research.saveSample(sample.copy(notes = notes)); mutable.update { it.copy(message = "Notes saved. Existing report snapshots are unchanged.") } }
internal fun GranulyxViewModel.associate(report: AnalysisResult, sample: SampleRecord) = researchAction { app.research.associate(report.id, sample.id); mutable.update { it.copy(message = "Report associated explicitly. Its original payload is unchanged.") } }
internal fun GranulyxViewModel.prepareImageCapture(cameraId: String, ready: (File) -> Unit) = researchAction {
    val file = withContext(Dispatchers.IO) { beginCapture(cameraId) }
    if (file != null) try { ready(file) } catch(e: Exception) { captureFailed(file.parentFile!!.name,"Capture could not start: ${e.message}") }
}
internal fun GranulyxViewModel.runAnalysis(request: AnalysisRequest, publishPhoto: Boolean = false) {
    val lease = app.storageGuard.operation()
    mutable.update { it.copy(screen = Screen.ANALYSIS, result = null, saved = false, detailId = null, detailReport = null, stagingDirectory = request.stagedDirectory, busy = true, analysis = AnalysisState.Checking, pendingNavigation = NavigationCommand(Screen.ANALYSIS), recoveredDraft = null, message = null) }
    job = launchStorage(lease) {
        try {
            withContext(Dispatchers.IO) {
                if (publishPhoto) {
                    val partial = File(request.stagedDirectory, "original.partial.jpg")
                    check(partial.isFile && partial.length() > 0) { "Photograph is incomplete. Recapture." }
                    java.io.RandomAccessFile(partial, "rw").use { it.fd.sync() }
                    check(partial.renameTo(File(request.stagedDirectory, "original.jpg"))) { "Cannot publish source photograph." }
                }
                app.drafts.put(DraftSession(request.id, request, DraftPhase.CAPTURED))
            }
            app.drafts.put(DraftSession(request.id, request, DraftPhase.PROCESSING))
            val report = app.pipeline.analyze(request) { stage -> mutable.update { it.copy(analysis = AnalysisState.Processing(stage)) } }
            app.drafts.put(DraftSession(request.id, request, DraftPhase.COMPLETED, report))
            mutable.update { it.copy(screen = Screen.RESULTS, result = report, analysis = AnalysisState.Completed(report), busy = false, pendingNavigation = NavigationCommand(Screen.RESULTS)) }
        } catch(e: Exception) {
            val interrupted = DraftSession(request.id, request, DraftPhase.INTERRUPTED, explanation = e.message ?: "Analysis interrupted.")
            withContext(NonCancellable) { runCatching { app.drafts.put(interrupted) } }
            mutable.update { it.copy(busy = false, recoveredDraft = interrupted, analysis = when(e) {
                is CancellationException -> AnalysisState.Cancelled
                is AnalysisFailure -> AnalysisState.Rejected(e.code, e.message ?: "Rejected", e.action)
                else -> AnalysisState.Failed(e.message ?: "Analysis failed")
            }) }
            if (e is CancellationException) throw e
        }
    }
}
internal fun GranulyxViewModel.resumeRecovered() = researchAction {
    val draft = app.drafts.current() ?: return@researchAction
    val recoveredResult = draft.result
    if (draft.phase == DraftPhase.COMPLETED && recoveredResult != null) {
        require(recoveredResult.imageFiles.all { File(draft.request.stagedDirectory, it).let { f -> f.isFile && f.length() > 0 } }) { "Draft images are missing. Discard and recapture." }
        val expected = recoveredResult.capture.sourceSha256 ?: throw IllegalStateException("Draft source checksum is missing.")
        val actual = withContext(Dispatchers.IO) { File(draft.request.stagedDirectory,"original.jpg").inputStream().use { input -> val digest = MessageDigest.getInstance("SHA-256"); val bytes = ByteArray(65536); while(true) { val n = input.read(bytes); if(n < 0) break; digest.update(bytes,0,n) }; digest.digest().joinToString("") { "%02x".format(it) } } }
        require(expected == actual) { "Draft source checksum changed. Discard and recapture." }
        mutable.update { it.copy(result = draft.result, stagingDirectory = draft.request.stagedDirectory, sampleId = draft.request.sampleId, sampleUuid = draft.request.provenance?.sampleUuid, projectId = draft.request.provenance?.projectId ?: it.projectId, saved = false, recoveredDraft = null) }
        go(Screen.RESULTS)
    } else if(draft.phase == DraftPhase.REGION_PENDING || (draft.request.profile.protocol == CaptureProtocol.QUICK_REFERENCE && draft.request.sampleRegion == null && File(draft.request.stagedDirectory,"original.jpg").isFile)) {
        reviewQuickPhoto(draft.request)
    } else {
        require(File(draft.request.stagedDirectory, "original.jpg").isFile) { "The photograph did not finish. Discard this draft and recapture." }
        runAnalysis(draft.request.copy(provenance = draft.request.provenance?.copy(processedAtEpochMs = System.currentTimeMillis())))
    }
}
internal fun GranulyxViewModel.discardRecovered() = researchAction {
    require(!state.value.busy)
    if(state.value.draftProblem != null) app.drafts.discardUnreadable() else app.drafts.current()?.let { app.drafts.discard(it.id) }
    mutable.update { it.copy(draftProblem = null, recoveredDraft = null, result = if(it.saved) it.result else null, stagingDirectory = null, analysis = AnalysisState.Idle) }
}
internal fun GranulyxViewModel.verifyTray(trayId: String, scale: String, edges: List<String>, confirmed: Boolean) = researchAction {
    val record = TrayVerification(UUID.randomUUID().toString(), trayId.trim(), state.value.captureProfile.copy(printScaleVerified = false), System.currentTimeMillis(), scale.toDouble(), edges.map { it.toDouble() }, confirmed)
    app.research.saveVerification(record)
    mutable.update { it.copy(verifications = it.verifications + record, message = "Ruler readings recorded. Print readiness is not proof of mass accuracy.") }
    saveSettings(state.value.settings.copy(profile = state.value.settings.profile.copy(printScaleVerified = true)))
}
internal fun AppState.associatedSample(report: AnalysisResult): String? = report.provenance?.sampleUuid ?: links.find { it.reportId == report.id }?.sampleUuid
internal fun GranulyxViewModel.researchPage(screen: Screen, report: AnalysisResult? = state.value.displayedReport) { mutable.update { it.copy(researchReport = report, repeatability = null) }; go(screen) }
internal fun GranulyxViewModel.saveLab(masses: List<String>, unit: String, confirmed: Boolean) = researchAction {
    val report = state.value.researchReport
    val sample = report?.let { state.value.associatedSample(it) } ?: state.value.sampleUuid ?: throw IllegalStateException("Choose a physical sample.")
    val configuration = report?.distribution?.configuration ?: state.value.settings.configuration
    val values = masses.map { text -> (text.toDoubleOrNull() ?: throw IllegalStateException("Every sieve and pan needs a mass, including zero.")) / if(unit == "g") 1000.0 else 1.0 }
    val previous = state.value.laboratories.filter { it.sampleUuid == sample && it.configuration == configuration }.maxByOrNull { it.createdAtEpochMs }
    app.research.saveLaboratory(LaboratoryRecord(UUID.randomUUID().toString(), sample, configuration, values, System.currentTimeMillis(), "Manual entry ($unit)", confirmed, previous?.id))
    mutable.update { it.copy(message = "Laboratory revision saved.") }
}
internal fun GranulyxViewModel.previewLabCsv(uri: Uri?) = researchAction {
    if (uri == null) return@researchAction
    val snapshot = state.value
    val text = withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)?.use { input -> val out = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192); while(true) { val n = input.read(buffer); if(n < 0) break; require(out.size() + n <= 2_000_000) { "CSV exceeds 2 MB." }; out.write(buffer,0,n) }; out.toString("UTF-8") } ?: throw IllegalStateException("File unavailable.") }
    val config = snapshot.researchReport?.distribution?.configuration ?: snapshot.settings.configuration
    val parsed = LaboratoryCsv.parse(text, config)
    val project = snapshot.researchReport?.provenance?.projectId ?: snapshot.samples.find { it.id == snapshot.researchReport?.let(snapshot::associatedSample) }?.projectId ?: snapshot.projectId
    val candidates = snapshot.samples.filter { it.projectId == project }
    val resolved = parsed.map { (key, values) ->
        val matches = candidates.filter { it.id == key || it.label == key }
        require(matches.size == 1) { "Sample '$key' is missing or ambiguous in the selected project. Create/select its sample first." }
        matches.single().id to values
    }.toMap()
    require(resolved.size == parsed.size) { "CSV names the same physical sample twice." }
    mutable.update { it.copy(labPreview = resolved, labPreviewConfiguration = config, labPreviewSource = "CSV SHA-256 ${MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { b -> "%02x".format(b) }}") }
}
internal fun GranulyxViewModel.commitLabCsv(confirmed: Boolean) = researchAction {
    require(!state.value.busy) { "Wait for the current operation to finish." }
    require(confirmed) { "Confirm that these are the same photographed specimens." }
    val s = state.value; val config = s.labPreviewConfiguration ?: throw IllegalStateException("Preview configuration is missing. Import again.")
    val entries = s.labPreview ?: throw IllegalStateException("Preview a CSV first.")
    mutable.update { it.copy(busy = true) }
    try { app.database.withTransaction {
        entries.forEach { (sample, masses) ->
            val parent = s.laboratories.filter { it.sampleUuid == sample && it.configuration == config }.maxByOrNull { it.createdAtEpochMs }
            app.research.saveLaboratory(LaboratoryRecord(UUID.randomUUID().toString(), sample, config, masses, System.currentTimeMillis(), s.labPreviewSource, true, parent?.id))
        }
    }
    mutable.update { it.copy(labPreview = null, labPreviewConfiguration = null, message = "CSV laboratory revisions saved.") }
    } finally { mutable.update { it.copy(busy = false) } }
}
internal fun GranulyxViewModel.repeatability(ids: Set<String>) = researchAction {
    val reports = ids.map { app.repository.get(it)?.report ?: throw IllegalStateException("A selected report is incomplete.") }
    val result = RepeatabilityCalculator.calculate(reports, state.value.links.associate { it.reportId to it.sampleUuid })
    mutable.update { it.copy(repeatability = result) }
}
internal fun GranulyxViewModel.reanalyze(report: AnalysisResult) = researchAction {
    require(!state.value.busy && (state.value.result == null || state.value.saved) && state.value.recoveredDraft == null && state.value.draftProblem == null) { "Save or discard the active draft first." }
    val sample = state.value.associatedSample(report)?.let { id -> state.value.samples.find { it.id == id } } ?: throw IllegalStateException("Associate this report with a physical sample first.")
    val hash = report.capture.sourceSha256 ?: throw IllegalStateException("The original hash is missing; reanalysis is unavailable.")
    val source = imageFile(report, "original.jpg")
    val id = UUID.randomUUID().toString(); val stage = app.drafts.directory(id)
    val request = ReanalysisUseCase().request(report,sample,stage.path,id,"${Build.MANUFACTURER} ${Build.MODEL} / API ${Build.VERSION.SDK_INT}",System.currentTimeMillis(),hash,state.value.settings.debug)
    mutable.update { it.copy(busy = true) }
    try { withContext(Dispatchers.IO) {
        require(source.isFile && source.inputStream().use { stream -> val digest = MessageDigest.getInstance("SHA-256"); val buffer = ByteArray(65536); while(true) { val n = stream.read(buffer); if(n < 0) break; digest.update(buffer,0,n) }; digest.digest().joinToString("") { "%02x".format(it) } } == hash) { "Original photograph is missing or its hash changed." }
        check(stage.mkdirs()); source.copyTo(File(stage, "original.jpg"))
    }
    app.drafts.put(DraftSession(id, request, DraftPhase.CAPTURED))
    runAnalysis(request)
    } catch(e: Exception) { mutable.update { it.copy(busy = false) }; throw e }
}
internal fun GranulyxViewModel.backup(uri: Uri?) = researchAction {
    if(uri == null) return@researchAction
    require(!state.value.busy) { "Wait for the current operation to finish." }
    val settings = state.value.settings
    mutable.update { it.copy(busy = true) }
    try {
        withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri,"wt")?.use { app.backups.export(it, ScientificProfileSnapshot(settings.profile,settings.assumptions,settings.configuration)) } ?: throw IllegalStateException("Destination unavailable.") }
        mutable.update { it.copy(message = "Saved library backup exported. Drafts are excluded.") }
    } finally { mutable.update { it.copy(busy = false) } }
}
internal fun GranulyxViewModel.previewRestore(uri: Uri?) = researchAction {
    if(uri == null) return@researchAction
    require(!state.value.busy) { "Wait until capture or saving finishes." }
    mutable.update { it.copy(busy = true) }
    try {
    state.value.backupPreview?.let { app.backups.dismiss(it) }
    val preview = withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)?.use { app.backups.preview(it) } ?: throw IllegalStateException("Backup unavailable.") }
    mutable.update { it.copy(backupPreview = preview) }
    } finally { mutable.update { it.copy(busy = false) } }
}
internal fun GranulyxViewModel.commitRestore() = researchAction {
    require(!state.value.busy)
    val preview = state.value.backupPreview ?: return@researchAction
    mutable.update { it.copy(busy = true) }
    try { app.backups.restore(preview); mutable.update { it.copy(message = "Backup merged. Current settings were preserved.") } }
    finally { mutable.update { it.copy(busy = false,backupPreview = null) } }
}
internal fun GranulyxViewModel.dismissRestore() = researchAction { state.value.backupPreview?.let { app.backups.dismiss(it) }; mutable.update { it.copy(backupPreview = null) } }
internal fun GranulyxViewModel.importedProfiles(): kotlinx.coroutines.flow.Flow<List<ScientificProfileSnapshot>> = app.database.analysisDao().observeResearch().map { rows -> rows.filter { it.kind == "profile" }.map { ReportJson.decodeFromString<ScientificProfileSnapshot>(it.payload) } }
internal fun GranulyxViewModel.startReference(record: TrayVerification) { mutable.update { it.copy(referenceTargetId = record.id, referenceImage = null, referenceSourcePath = null) }; go(Screen.REFERENCE) }
internal fun GranulyxViewModel.prepareReference(cameraId: String, ready: (File) -> Unit) = researchAction {
    require(!state.value.busy)
    val record = state.value.verifications.find { it.id == state.value.referenceTargetId } ?: throw IllegalStateException("Select a verified tray.")
    require(com.granulyx.fm.domain.TrayReadiness.valid(record))
    mutable.update { it.copy(busy = true) }
    val lease = app.storageGuard.operation()
    var prepared: File? = null
    try {
    val file = withContext(Dispatchers.IO) { File(app.cacheDir,"reference-capture/${UUID.randomUUID()}.jpg").also { check(it.parentFile!!.exists() || it.parentFile!!.mkdirs()) } }
    prepared = file; referenceLeases[file.path] = lease
    mutable.update { it.copy(busy = true, referenceSourcePath = file.path) }
    ready(file)
    } catch(e: Exception) { prepared?.let { referenceLeases.remove(it.path) }; lease.close(); cancelReference(); throw e }
}
internal fun GranulyxViewModel.cancelReference() { mutable.update { it.copy(busy = false,referenceSourcePath = null) } }
internal fun GranulyxViewModel.referenceFailed(file: File, reason: String) { referenceLeases.remove(file.path)?.close(); if(state.value.referenceSourcePath == file.path) { cancelReference(); error(reason) }; file.delete() }
internal fun GranulyxViewModel.referenceCaptured(file: File, cameraId: String) = researchAction {
    if(state.value.referenceSourcePath != file.path) { file.delete(); referenceLeases.remove(file.path)?.close(); return@researchAction }
    try {
        val record = state.value.verifications.find { it.id == state.value.referenceTargetId } ?: throw IllegalStateException("Verified tray missing.")
        val image = com.granulyx.fm.cv.ReferenceMeasurement.capture(file,record.profile.copy(printScaleVerified = true), cameraId,"${Build.MANUFACTURER} ${Build.MODEL} / API ${Build.VERSION.SDK_INT}")
        if(state.value.referenceSourcePath == file.path) { mutable.update { it.copy(referenceImage = image,busy = false,referenceSourcePath = null) }; go(Screen.TRAY) }
        else { file.delete(); File(image.rectifiedPath).delete() }
    } catch(e: Exception) { if(state.value.referenceSourcePath == file.path) cancelReference(); file.delete(); throw e } finally { referenceLeases.remove(file.path)?.close() }
}
internal fun GranulyxViewModel.saveReference(known: String, points: List<Point2>) = researchAction {
    val image = state.value.referenceImage ?: throw IllegalStateException("Capture a reference photograph.")
    val old = state.value.verifications.find { it.id == state.value.referenceTargetId } ?: throw IllegalStateException("Verified tray missing.")
    require(points.size == 2); val length = known.toDouble(); require(length.isFinite() && length > 0)
    val measured = com.granulyx.fm.cv.ReferenceMeasurement.length(image.calibration, points[0],points[1])
    require(measured > 0)
    val id = UUID.randomUUID().toString(); val relative = "$id/original.jpg"
    val target = File(app.filesDir,"references/$relative")
    withContext(Dispatchers.IO) { check(target.parentFile!!.mkdirs()); File(image.originalPath).copyTo(target) }
    val reference = ReferenceCheck(length,measured,relative,image.calibration,image.capture,points[0],points[1])
    try { app.research.saveVerification(old.copy(id = id, reference = reference, createdAtEpochMs = System.currentTimeMillis())) }
    catch(e: Exception) { withContext(Dispatchers.IO) { target.delete(); target.parentFile!!.delete() }; throw e }
    mutable.update { it.copy(referenceImage = null, message = "Reference recorded: signed size error ${number(reference.errorMm)} mm. No accuracy claim was enabled.") }
}

internal fun GranulyxViewModel.cleanupProtection(): CleanupProtection {
    val s = state.value
    val active = buildSet {
        if(s.stagingDirectory != null && !s.saved && s.recoveredDraft == null) add(s.stagingDirectory)
        s.referenceSourcePath?.let { add(it) }
        s.referenceImage?.let { add(it.originalPath); add(it.rectifiedPath) }
        s.backupPreview?.let { add(it.directory.path) }
    }
    return CleanupProtection(active,if(s.recoveredDraft == null && !s.saved) s.stagingDirectory?.let { File(it).name } else null)
}
internal suspend fun GranulyxViewModel.refreshRecoveredAfterCleanup() {
    val recovered = runCatching { app.drafts.current() }
    mutable.update { it.copy(recoveredDraft = recovered.getOrNull(),draftProblem = recovered.exceptionOrNull()?.message) }
}
