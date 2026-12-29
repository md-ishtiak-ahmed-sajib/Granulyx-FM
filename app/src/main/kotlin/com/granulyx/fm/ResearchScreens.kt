@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.granulyx.fm

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.granulyx.fm.data.*
import com.granulyx.fm.domain.*
import com.granulyx.fm.model.*
import com.granulyx.fm.ui.*
import kotlinx.serialization.encodeToString

@Composable internal fun ResearchPage(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement = Arrangement.spacedBy(16.dp)) { SectionTitle(title); content() }
}
@Composable internal fun RecoveryCard(state: AppState, vm: GranulyxViewModel) {
    state.draftProblem?.let { PremiumPanel {
        Text("The unfinished session cannot be read", style = MaterialTheme.typography.titleMedium)
        Text("Its files are preserved. Saved history is still available. Discard the unfinished session to capture again.")
        TextButton({ vm.discardRecovered() }, enabled = !state.busy, modifier = Modifier.testTag("discardRecovered")) { Text("Discard damaged draft") }
    } }
    state.recoveredDraft?.let { draft -> PremiumPanel {
        Text("An unfinished session was recovered", style = MaterialTheme.typography.titleMedium)
        Text("${draft.request.sampleId} · ${draft.phase.name.lowercase()}")
        draft.explanation?.let { Text(it) }
        Text("Resume uses the saved photograph and assumptions. A partial photograph needs recapture.")
        Row { TextButton({ vm.resumeRecovered() },enabled = !state.busy, modifier = Modifier.testTag("resumeRecovered")) { Text("Resume") }; TextButton({ vm.discardRecovered() },enabled = !state.busy, modifier = Modifier.testTag("discardRecovered")) { Text("Discard draft") } }
    } }
}
@Composable internal fun SampleControls(state: AppState, vm: GranulyxViewModel) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Project: ${state.projects.find { it.id == state.projectId }?.name ?: "My research"}", Modifier.testTag("sampleProject"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ vm.newSample() }, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp).testTag("newSample")) { Text("New sample") }
            TextButton({ vm.researchPage(Screen.LIBRARY,null) }, Modifier.heightIn(min = 48.dp).testTag("chooseSample")) { Text("Choose sample / project") }
        }
        if(state.samples.find { it.id == state.sampleUuid }?.locked == true) Text("Another photograph of ${state.sampleId}. Its ID stays the same.", Modifier.testTag("repeatSampleExplanation"))
    }
}
@Composable internal fun LibraryScreen(state: AppState, vm: GranulyxViewModel) {
    var projectName by rememberSaveable { mutableStateOf("") }
    var sampleLabel by rememberSaveable(state.projectId) { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var notesSource by rememberSaveable(selected) { mutableStateOf(state.samples.find { it.id == selected }?.notes?.source ?: "") }
    var operator by rememberSaveable(selected) { mutableStateOf(state.samples.find { it.id == selected }?.notes?.operator ?: "") }
    var lighting by rememberSaveable(selected) { mutableStateOf(state.samples.find { it.id == selected }?.notes?.lighting ?: "") }
    var preparation by rememberSaveable(selected) { mutableStateOf(state.samples.find { it.id == selected }?.notes?.preparation ?: "") }
    var note by rememberSaveable(selected) { mutableStateOf(state.samples.find { it.id == selected }?.notes?.text ?: "") }
    ResearchPage("Projects and samples") {
        OutlinedTextField(projectName,{ projectName = it },label = { Text("New project name") }, modifier = Modifier.fillMaxWidth())
        OutlinedButton({ vm.createProject(projectName) },enabled = projectName.isNotBlank()) { Text("Create project") }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { state.projects.forEach { project -> FilterChip(state.projectId == project.id,{ vm.newSample(project.id) },label = { Text(project.name) }) } }
        OutlinedTextField(sampleLabel,{ sampleLabel = it },label = { Text("New sample ID") },modifier = Modifier.fillMaxWidth())
        OutlinedButton({ vm.createSample(sampleLabel) }, enabled = sampleLabel.isNotBlank() && !state.busy && state.projects.any { it.id == state.projectId }) { Text("Add sample") }
        Text("You can add notes or laboratory data before its first photograph. Printing is checked when you capture.")
        Text("Choose a sample to reuse its physical identity. New stones need a new sample.")
        state.samples.filter { it.projectId == state.projectId }.forEach { sample -> PremiumPanel {
            Text(sample.label,style = MaterialTheme.typography.titleMedium)
            Text("${state.links.count { it.sampleUuid == sample.id }} saved reports · ${state.laboratories.count { it.sampleUuid == sample.id }} lab revisions")
            Row { TextButton({ vm.selectSample(sample); vm.requestNewAnalysis() }) { Text("Another photo") }; TextButton({ selected = sample.id }) { Text("Notes and reports") } }
            if(selected == sample.id) {
                listOf("Source" to (notesSource to { v: String -> notesSource = v }),"Operator" to (operator to { v: String -> operator = v }),"Lighting" to (lighting to { v: String -> lighting = v }),"Preparation" to (preparation to { v: String -> preparation = v }),"Notes" to (note to { v: String -> note = v })).forEach { (label, field) -> OutlinedTextField(field.first,field.second,label = { Text(label) },modifier = Modifier.fillMaxWidth()) }
                PrimaryAction({ vm.saveNotes(sample,SpecimenNotes(notesSource,operator,lighting,preparation,note)) }) { Text("Save notes") }
                TextButton({ vm.selectSample(sample); vm.researchPage(Screen.LAB,null) }) { Text("Laboratory records") }
                TextButton({ vm.selectSample(sample); vm.researchPage(Screen.REPEAT,null) }) { Text("Repeatability") }
                state.history.filter { row -> state.links.any { it.reportId == row.id && it.sampleUuid == sample.id } }.forEach { row -> TextButton({ vm.open(row.id) }) { Text("Open ${row.id.take(8)} · ${row.particleCount} particles") } }
            }
        } }
        if(state.researchReport?.provenance == null && state.researchReport != null) {
            Text("This older report has no physical sample UUID. Association is your explicit assertion, not a verified match.")
            state.samples.filter { it.projectId == state.projectId }.forEach { sample -> OutlinedButton({ vm.associate(state.researchReport,sample) }) { Text("Associate old report with ${sample.label}") } }
        }
    }
}
@Composable internal fun TrayWizardScreen(state: AppState, vm: GranulyxViewModel) {
    key(ReportJson.encodeToString(state.captureProfile.copy(printScaleVerified = false))) { TrayWizardContent(state,vm) }
}
@Composable private fun TrayWizardContent(state: AppState, vm: GranulyxViewModel) {
    var trayId by rememberSaveable { mutableStateOf("") }; var scale by rememberSaveable { mutableStateOf("") }
    var edges by rememberSaveable { mutableStateOf(List(if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) 8 else 4) { "" }) }; var confirmed by rememberSaveable { mutableStateOf(false) }
    val matching = state.verifications.filter { TrayReadiness.matches(it,state.captureProfile) }
    ResearchPage(if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) "Measure your printed tray" else androidx.compose.ui.res.stringResource(R.string.quick_wizard_title)) {
        Text("Saved tray: ${state.captureProfile.background.name.lowercase()}. Save a background change before exporting or verifying.")
        Text("Print at actual size / 100%. Use a ruler. Do not enter the expected number without measuring.")
        OutlinedTextField(trayId,{ trayId = it },label = { Text(if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) "Physical tray ID" else androidx.compose.ui.res.stringResource(R.string.quick_reference_id)) },modifier = Modifier.fillMaxWidth())
        OutlinedTextField(scale,{ scale = it },label = { Text("Measured 100 mm scale (mm)") },modifier = Modifier.fillMaxWidth())
        (if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) (0..3).toList() else listOf(10,11)).forEachIndexed { position, marker ->
            Text("Marker $marker · nominal 30 mm black outer edge")
            (0..1).forEach { axis -> val index = position*2+axis; OutlinedTextField(edges[index],{ v -> edges = edges.toMutableList().also { it[index] = v } },label = { Text(if(axis == 0) "Horizontal edge (mm)" else "Vertical edge (mm)") }, modifier = Modifier.fillMaxWidth()) }
        }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Checkbox(confirmed,{ confirmed = it }); Text("I measured this physical print with a ruler.") }
        Text("Provisional readiness: ±1% for each dimension. This does not prove measurement or mass accuracy.")
        PrimaryAction({ vm.verifyTray(trayId,scale,edges,confirmed) }, enabled = confirmed && trayId.isNotBlank(), modifier = Modifier.testTag("recordTray")) { Text("Record measurements") }
        matching.forEach { record -> PremiumPanel {
            Text("${record.trayId} · ruler measurements recorded")
            record.reference?.let { Text("Reference size error: ${number(it.errorMm)} mm. Planar check only.") } ?: Text("Independent reference check: not recorded.")
            if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) OutlinedButton({ vm.startReference(record) }) { Text("Optional reference photo check") } else Text(androidx.compose.ui.res.stringResource(R.string.quick_reference_future))
        } }
        state.referenceImage?.let { reference -> ReferencePointPicker(reference,vm) }
        Text("Existing reports keep their original verification. Density edits do not change print dimensions.")
    }
}
@Composable internal fun LaboratoryScreen(state: AppState, vm: GranulyxViewModel) {
    val report = state.researchReport; val sample = report?.let { state.associatedSample(it) } ?: state.sampleUuid
    val config = report?.distribution?.configuration ?: state.settings.configuration
    var masses by rememberSaveable(sample,config.id) { mutableStateOf(List(config.sieves.size+1) { "" }) }
    var unit by rememberSaveable { mutableStateOf("g") }; var confirmed by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { vm.previewLabCsv(it) }
    ResearchPage("Laboratory comparison") {
        Text("Sample: ${state.samples.find { it.id == sample }?.label ?: "Associate a physical sample first"}")
        Text("Enter the physical sieve masses of the same dry photographed specimen. Pan is required, including zero.")
        FlowRow { listOf("g","kg").forEach { value -> FilterChip(unit == value,{ unit = value }, label = { Text(value) }) } }
        SieveBinning.keys(config).forEachIndexed { index, key -> OutlinedTextField(masses[index],{ v -> masses = masses.toMutableList().also { it[index] = v } },label = { Text("${key?.let { "${it/1000.0} mm" } ?: "Pan"} mass ($unit)") }, modifier = Modifier.fillMaxWidth()) }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Checkbox(confirmed,{ confirmed = it }); Text("Same physical photographed specimen.") }
        PrimaryAction({ vm.saveLab(masses,unit,confirmed) },enabled = sample != null && confirmed) { Text("Save lab revision") }
        OutlinedButton({ picker.launch(arrayOf("text/csv","text/plain","application/octet-stream")) }) { Text("Import CSV for selected project") }
        Text("CSV: sample_id, aperture_um, mass, unit. Use integer micrometres or pan; g or kg. Samples must already exist.")
        state.labPreview?.let { preview -> PremiumPanel {
            Text("Preview: ${preview.size} physical samples · ${state.labPreviewConfiguration?.name ?: "unknown configuration"}")
            preview.forEach { (id, values) -> Text("${state.samples.find { it.id == id }?.label ?: id}: ${number(values.sum(),6)} kg total") }
            Text(state.labPreviewSource)
            PrimaryAction({ vm.commitLabCsv(confirmed) }, enabled = confirmed) { Text("Confirm import") }
        } }
        state.laboratories.filter { it.sampleUuid == sample }.sortedByDescending { it.createdAtEpochMs }.forEach { lab -> PremiumPanel {
            Text("Revision ${lab.id.take(8)} · ${lab.source}")
            val measured = GradationCalculator.rows(GradationCalculator.fromMasses(lab.configuration,lab.massesKg,Coverage.COMPLETE))
            SieveCurves(listOf("Physical full specimen" to measured) + (report?.let { listOf("Image visible coarse estimate" to it.sieves) } ?: emptyList()))
            measured.forEach { row -> Text("${row.apertureUm?.let { "${it/1000.0} mm" } ?: "Pan"}: ${number(row.estimatedMassKg,6)} kg · retained ${number(row.percentRetained)}% · cumulative ${number(row.cumulativePercentRetained)}% · passing ${number(row.percentPassing)}%") }
            if(report != null) {
                val result = LaboratoryComparisonCalculator.compare(report,lab,sample)
                Text(result.scope); result.unavailableReason?.let { Text("Numerical comparison unavailable: $it") }
                result.commonCoarseRows.forEach { row -> Text("${row.apertureUm!!/1000.0} mm: lab ${number(row.laboratoryPercent)}% · image ${number(row.imagePercent)}% · difference ${number(row.differencePp)} pp\nCumulative: lab ${number(row.laboratoryCumulativePercent)}% · image ${number(row.imageCumulativePercent)}% · difference ${number(row.cumulativeDifferencePp)} pp") }
            }
            Text("Image pan remains unknown. Full-specimen errors and coarse FM are unavailable.")
        } }
    }
}
@Composable internal fun RepeatabilityScreen(state: AppState, vm: GranulyxViewModel) {
    val sample = state.researchReport?.let { state.associatedSample(it) } ?: state.sampleUuid
    var ids by rememberSaveable(sample) { mutableStateOf(emptyList<String>()) }
    val rows = state.history.filter { r -> state.links.any { it.reportId == r.id && it.sampleUuid == sample } }
    ResearchPage("Repeatability") {
        Text("Choose compatible reports from at least two distinct photographs of the same stones. Reanalysis is not another photograph.")
        rows.forEach { r -> Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Checkbox(r.id in ids,{ ids = if(r.id in ids) ids-r.id else ids+r.id }); Text("${r.sampleId} · ${r.id.take(8)} · ${r.particleCount} particles") } }
        PrimaryAction({ vm.repeatability(ids.toSet()) },enabled = ids.size >= 2) { Text("Calculate repeatability") }
        state.repeatability?.let { result ->
            Text("${result.count} photographs. Sample standard deviation describes variation, not laboratory accuracy. Unknown fractions, including the image pan, are omitted.")
            result.rows.forEach { row -> Text("${row.apertureUm?.let { "${it/1000.0} mm" } ?: "Pan"} ${row.metric}: mean ${number(row.mean)}, SD ${number(row.standardDeviation)}, range ${number(row.minimum)}–${number(row.maximum)} pp") }
        }
    }
}
@Composable internal fun VersionsScreen(state: AppState, vm: GranulyxViewModel) {
    var reports by remember { mutableStateOf(emptyList<AnalysisResult>()) }
    val current = state.researchReport
    LaunchedEffect(current?.id,state.links) { if(current != null) {
        val capture = current.provenance?.captureId ?: state.links.find { it.reportId == current.id }?.captureId
        val ids = (state.links.filter { it.captureId == capture }.map { it.reportId } + current.id).toMutableSet()
        // Legacy associations used their report ID before source identities existed.
        // Follow both parent directions to retain those version families.
        do { val before = ids.size
            state.links.filter { it.reportId in ids || it.parentRunId in ids }.forEach { link -> ids += link.reportId; link.parentRunId?.let { ids += it } }
        } while(ids.size != before)
        reports = ids.mapNotNull { vm.app.repository.get(it)?.report }.sortedBy { it.provenance?.processedAtEpochMs ?: it.capture.createdAtEpochMs }
    } }
    ResearchPage("Analysis version history") {
        Text("A new run uses the saved original and recorded assumptions. Previous reports are immutable.")
        current?.let { PrimaryAction({ vm.reanalyze(it) },enabled = !state.busy) { Text("Reanalyze with installed algorithm") } }
        reports.forEach { report -> PremiumPanel {
            Text("${report.id.take(8)} · ${report.algorithmVersion} · ${report.particles.size} particles")
            Text("Parent: ${report.provenance?.parentRunId?.take(8) ?: "original run"}")
            Text("Acquisition: ${report.capture.device} · ${if(report.capture.acquisitionTimeKnown) report.capture.createdAtEpochMs.toString() else "unknown time"}")
            Text("Processing: ${report.provenance?.processingDevice ?: "not recorded in schema 2"} · ${report.provenance?.processedAtEpochMs ?: "unknown"}")
            TextButton({ vm.open(report.id) }) { Text("Open this report") }
            val parent = reports.find { it.id == report.provenance?.parentRunId }
            if(parent != null) { Text("Version comparison: ${parent.algorithmVersion} → ${report.algorithmVersion}. Same source photograph; not repeatability."); GradationChart(listOf(parent,report)); SieveTable(parent); SieveTable(report) }
        } }
    }
}
@Composable internal fun BackupControls(state: AppState, vm: GranulyxViewModel) {
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { vm.backup(it) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { vm.previewRestore(it) }
    PremiumPanel {
        Text("Offline backup",style = MaterialTheme.typography.titleLarge)
        Text("Saved records, photos and scientific profiles. Unfinished sessions and appearance preferences are excluded. This ZIP is unencrypted; choose where to keep it.")
        OutlinedButton({ export.launch("granulyx-library-backup.zip") },enabled = !state.busy) { Text("Export library backup") }
        OutlinedButton({ restore.launch(arrayOf("application/zip","application/octet-stream")) },enabled = !state.busy) { Text("Preview restore") }
        state.backupPreview?.let { preview ->
            Text("${preview.additions} additions · ${preview.duplicates} identical copies · ${preview.conflicts.size} conflicts")
            preview.conflicts.forEach { Text(it) }
            PrimaryAction({ vm.commitRestore() },enabled = preview.conflicts.isEmpty() && !state.busy) { Text("Merge saved library") }
            TextButton({ vm.dismissRestore() }) { Text("Cancel restore") }
        }
        val flow = remember(vm) { vm.importedProfiles() }
        val profiles by flow.collectAsState(initial = emptyList())
        profiles.forEach { profile -> TextButton({ vm.saveSettings(state.settings.copy(profile = profile.profile, assumptions = profile.assumptions, configuration = profile.configuration, quickProfile = profile.quickProfile ?: state.settings.quickProfile)) }) { Text("Apply imported ${profile.profile.background.name.lowercase()} profile · density ${number(profile.assumptions.densityKgPerM3,0)}") } }
    }
}
