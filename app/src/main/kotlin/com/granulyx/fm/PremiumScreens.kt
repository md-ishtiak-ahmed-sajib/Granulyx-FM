@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.granulyx.fm

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import com.granulyx.fm.data.*
import com.granulyx.fm.guide.*
import com.granulyx.fm.model.*
import com.granulyx.fm.ui.*
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.update

@Composable internal fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        CompositionLocalProvider(LocalTourScroll provides scroll) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().verticalScroll(scroll).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
        }
    }
}
@Composable internal fun DashboardScreen(state: AppState, vm: GranulyxViewModel, guideState: GuideUiState, guide: GuideViewModel) {
    Page {
        Text("OFFLINE RESEARCH", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        SectionTitle("From stones to insight.", "Capture a specimen. Explore its estimated gradation.")
        RecoveryCard(state,vm)
        if(!state.captureSupported) PremiumPanel {
            Text("This installed algorithm supports the fixed coarse sieve configuration only.")
            TextButton({ vm.saveSettings(state.settings.copy(configuration = DefaultCoarseConfiguration)) }) { Text("Use coarse research configuration") }
        }
        PremiumPanel(glass = true) {
            Text("Your next specimen", style = MaterialTheme.typography.titleLarge)
            Text("Coarse stones · about 4.75–20 mm", color = MaterialTheme.colorScheme.onSurfaceVariant)
            PrimaryAction(onClick = { vm.requestNewAnalysis() }, enabled = state.ready && !state.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("newAnalysis")) { Text("New analysis") }
            Text("Results are research estimates. Check them with physical sieve testing.", style = MaterialTheme.typography.bodyMedium)
        }
        if (state.result != null && !state.saved) PremiumPanel {
            Text("An unsaved result is ready", style = MaterialTheme.typography.titleMedium)
            Text(state.result.sampleId)
            OutlinedButton({ vm.go(Screen.RESULTS) }, Modifier.fillMaxWidth().testTag("resumeResult")) { Text("Resume unsaved result") }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusRow(if (state.trayReady) "References ready · ${state.verifications.lastOrNull { com.granulyx.fm.domain.TrayReadiness.matches(it,state.captureProfile) }?.trayId ?: "recorded print"}" else "Prepare your references",
                status = if (state.trayReady) ResearchStatus.SUCCESS else ResearchStatus.WARNING)
            Text(if (state.trayReady) "${state.captureProfile.background.name.lowercase().replaceFirstChar { it.titlecase() }} matte sample area · ${if(state.captureProtocol == CaptureProtocol.QUICK_REFERENCE) "two marker cards" else "four markers"}" else "Print at 100%. Record the 100 mm scale and all marker edges in the wizard.")
            TextButton({ vm.go(Screen.SETTINGS) }) { Text("Capture and measurement settings") }
        }
        if (state.history.isNotEmpty()) {
            Text("Recent specimens", style = MaterialTheme.typography.titleLarge)
            state.history.take(3).forEach { report -> ReportCard(report, { vm.open(report.id) }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(guide::openHelp, Modifier.heightIn(min = 48.dp).testTag("homeHelp")) { Text("How to use") }
            OutlinedButton(guide::startTour, Modifier.heightIn(min = 48.dp).testTag("homeTour")) { Text("Start tour") }
            TextButton({ vm.go(Screen.HISTORY) }, Modifier.heightIn(min = 48.dp)) { Text("Saved history and comparison") }
        }
        if (guideState.invitationVisible) GuideInvitation(guide::startTour, guide::skipInvitation)
        if (guideState.preferenceFailed) Text("Your guide preference could not be saved. Help remains available.")
        Text("Geometric mass is an uncalibrated estimate. FM is unavailable in coarse capture mode.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable internal fun CaptureSetupScreen(state: AppState, vm: GranulyxViewModel) {
    val tour = LocalScreenTour.current
    val ready = state.ready && state.sampleId.isNotBlank() && state.trayReady && (state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY || state.flatSurfaceConfirmed) && state.quickDraft == null && !state.busy && state.recoveredDraft == null && state.draftProblem == null && state.captureSupported
    Page {
        SectionTitle("Set up your sample", "Coarse stones · about 4.75–20 mm")
        CaptureMethodChooser(state,vm)
        if(state.quickDraft != null) OutlinedButton({ vm.go(Screen.REGION) },Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("resumeQuickPhoto")) { Text(stringResource(R.string.quick_resume)) }
        RecoveryCard(state,vm)
        if(!state.captureSupported) PremiumPanel {
            Text("This installed algorithm supports the fixed coarse sieve configuration only.")
            TextButton({ vm.saveSettings(state.settings.copy(configuration = DefaultCoarseConfiguration)) }) { Text("Use coarse research configuration") }
        }
        PremiumPanel {
            TourTarget(ScreenTourTarget.SAMPLE_ID) {
                OutlinedTextField(state.sampleId, vm::sampleId, enabled = tour.allows(ScreenTourTarget.SAMPLE_ID) && state.samples.find { it.id == state.sampleUuid }?.locked != true, label = { Text("Physical sample ID") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("sampleId"))
            }
        }
        Box(Modifier.tourBackground(tour)) { SampleControls(state,vm) }
        if (state.ready) ScreenTourEntry(ScreenTourPhase.SETUP)
        PremiumPanel {
            Text(if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) "${state.captureProfile.background.name.lowercase().replaceFirstChar { it.titlecase() }} matte tray · four 30 mm markers" else stringResource(R.string.quick_setup_description), style = MaterialTheme.typography.titleMedium)
            TourTarget(ScreenTourTarget.PLACEMENT) { Column { Text("Use dry stones. Leave gaps. Keep every stone inside the sample area."); if(state.captureProtocol == CaptureProtocol.QUICK_REFERENCE) SettingSwitch(stringResource(R.string.quick_flat_confirm),state.flatSurfaceConfirmed,vm::confirmFlatSurface,"quickFlatSurface",tour.allows(ScreenTourTarget.PLACEMENT)) } }
        }
        TourTarget(ScreenTourTarget.TRAY_STATUS) { PremiumPanel {
            Text(stringResource(R.string.yellow_readiness), style = MaterialTheme.typography.titleMedium)
            StatusRow(stringResource(if (state.trayReady) R.string.yellow_capture_ready else R.string.yellow_capture_blocked),
                status = if (state.trayReady) ResearchStatus.SUCCESS else ResearchStatus.WARNING)
            Text("Print at actual size. Measure the scale and all marker widths with a ruler.")
            TextButton({ vm.go(Screen.SETTINGS) }, enabled = tour.allows(ScreenTourTarget.TRAY_STATUS)) { Text("Review tray settings") }
        } }
        TourTarget(ScreenTourTarget.CONTINUE_CAMERA, enabled = ready, info = if (ready) null else stringResource(R.string.st_setup_blocked)) {
            PrimaryAction({ vm.requestNewAnalysis(Screen.CAPTURE) }, enabled = ready && tour.allows(ScreenTourTarget.CONTINUE_CAMERA), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("continueCapture")) { Text("Continue to camera") }
        }
        if(state.captureProtocol == CaptureProtocol.QUICK_REFERENCE) { QuickImportAction(state,vm,ready); Text(stringResource(R.string.quick_limits)) }
        if (state.sampleId.isBlank()) Text("Enter a sample ID to continue.")
        if (!state.trayReady) Text("Record your measured tray in Settings to continue.")
        if (state.result != null && !state.saved) OutlinedButton({ vm.go(Screen.RESULTS) }, Modifier.fillMaxWidth().tourBackground(tour), enabled = !tour.open) { Text("Resume unsaved result") }
        Text("Only the photographed specimen is estimated. Fine material and the whole bulk sample are not measured here.", style = MaterialTheme.typography.bodyMedium)
    }
}
@Composable internal fun ProcessingScreen(state: AppState, vm: GranulyxViewModel) {
    Page {
        SectionTitle("Checking your specimen")
        RecoveryCard(state,vm)
        if(!state.captureSupported) PremiumPanel {
            Text("This installed algorithm supports the fixed coarse sieve configuration only.")
            TextButton({ vm.saveSettings(state.settings.copy(configuration = DefaultCoarseConfiguration)) }) { Text("Use coarse research configuration") }
        }
        PremiumPanel {
            when (val analysis = state.analysis) {
                is AnalysisState.Processing -> {
                    if (!LocalReduceMotion.current) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(stringResource(R.string.yellow_current_stage), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StatusRow(analysis.stage.name.lowercase().replace('_', ' ').replaceFirstChar { it.titlecase() },
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Text("Full-resolution image processing. Each measurement stage must pass its checks.")
                }
                is AnalysisState.Rejected -> { Text("Capture rejected", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleLarge); StatusRow(analysis.message, status = ResearchStatus.ERROR); Text(analysis.action) }
                is AnalysisState.Failed -> { Text("Analysis failed", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleLarge); StatusRow(analysis.message, status = ResearchStatus.ERROR); Text("Check storage and capture conditions, then try again.") }
                AnalysisState.Cancelled -> { Text("Analysis cancelled", style = MaterialTheme.typography.titleLarge); Text("No result was saved.") }
                else -> Text("Checking capture…", style = MaterialTheme.typography.titleLarge)
            }
        }
        if (state.busy) OutlinedButton(vm::cancel, Modifier.fillMaxWidth()) { Text("Cancel analysis") }
        else PrimaryAction({ vm.go(Screen.SETUP) }, Modifier.fillMaxWidth()) { Text("Recapture") }
    }
}
@Composable internal fun PremiumResultsScreen(report: AnalysisResult?, saved: Boolean, busy: Boolean, vm: GranulyxViewModel, export: () -> Unit) {
    if (report == null) { Page { SectionTitle("Report unavailable"); Text("A complete report is unavailable. Check the explanation above or recapture.") }; return }
    var tab by rememberSaveable(report.id) { mutableIntStateOf(0) }
    val pages = rememberSaveableStateHolder()
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val compact = maxHeight < 420.dp || (LocalDensity.current.fontScale > 1.5f && maxHeight < 600.dp)
    val header: @Composable () -> Unit = { Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) { Text(report.sampleId, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(if (saved) "Saved specimen · research estimate" else "Unsaved specimen · research estimate", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    Column(Modifier.fillMaxSize()) {
        if (!compact) header()
        ScrollableTabRow(tab, edgePadding = 8.dp, containerColor = MaterialTheme.colorScheme.background) {
            listOf("Summary", "Gradation", "Particles", "Details").forEachIndexed { index, name -> Tab(tab == index, { tab = index }, text = { Text(name) }, modifier = Modifier.heightIn(min = 48.dp).testTag("resultTab$index")) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        pages.SaveableStateProvider("${report.id}:$tab") {
        if (tab == 2) ParticleInspector(report, vm) else Page {
            if (compact) header()
            when (tab) {
                0 -> {
                    PremiumPanel {
                        Text("${report.particles.size} accepted particles", style = MaterialTheme.typography.titleLarge)
                        EvidenceRow(stringResource(R.string.yellow_excluded), report.exclusions.size.toString())
                        EvidenceRow(stringResource(R.string.yellow_mass_method), stringResource(if(report.distribution.method == MassMethod.GEOMETRIC) R.string.yellow_geometric else R.string.yellow_regression))
                        EvidenceRow(stringResource(R.string.yellow_calibration), if(report.calibration.profile.protocol == CaptureProtocol.CONTROLLED_TRAY) "four markers verified" else stringResource(R.string.quick_label))
                        Text("FM estimate: ${report.fm.fm?.let { number(it) } ?: "Unavailable"}", style = MaterialTheme.typography.titleMedium)
                        report.fm.unavailableReason?.let { Text(it) }
                    }
                    PremiumPanel {
                        Text("What this result means", style = MaterialTheme.typography.titleLarge)
                        StatusRow(report.researchStatus, status = ResearchStatus.WARNING)
                        EvidenceRow(stringResource(R.string.yellow_scope), report.distribution.scopeLabel)
                        EvidenceRow(stringResource(R.string.yellow_model), report.model?.version ?: "geometric baseline / no trained model")
                        EvidenceRow(stringResource(R.string.yellow_confidence), "Quality evidence is available. Statistical uncertainty has not been calibrated.")
                        Text("A clear photo does not guarantee an accurate mass estimate.")
                    }
                    Text("Use Gradation for the table and chart. Use Particles to review accepted and excluded outlines.")
                }
                1 -> { Text("Estimated gradation", style = MaterialTheme.typography.titleLarge); GradationChart(listOf(report)); SieveTable(report); Text("Unknown is not zero. Pan and unobserved material are not silently added to this specimen.") }
                3 -> {
                    report.provenance?.let { p -> Text("Physical sample UUID ${p.sampleUuid}\nSource capture ${p.captureId}\nProcessing ${p.processingDevice} at ${p.processedAtEpochMs}\nParent ${p.parentRunId ?: "original run"}\nNotes snapshot: ${p.notes.source} · ${p.notes.operator} · ${p.notes.lighting} · ${p.notes.preparation} · ${p.notes.text}") }
                    if(saved) {
                        TextButton({ vm.researchPage(Screen.LAB,report) }) { Text("Laboratory comparison") }
                        TextButton({ vm.researchPage(Screen.REPEAT,report) }) { Text("Repeatability") }
                        TextButton({ vm.researchPage(Screen.VERSIONS,report) }) { Text("Reanalysis and version history") }
                        if(report.provenance == null) TextButton({ vm.researchPage(Screen.LIBRARY,report) }) { Text("Associate physical sample") }
                    }
                    PremiumPanel {
                        Text("Calibration and quality", style = MaterialTheme.typography.titleLarge)
                        Text(if(report.calibration.profile.protocol == CaptureProtocol.QUICK_REFERENCE) stringResource(R.string.quick_two_marker_scale,number(report.calibration.pixelsPerMm)) else "Four markers verified · ${number(report.calibration.pixelsPerMm)} pixels/mm")
                        Text("Native resolution: ${number(report.calibration.nativePixelsPerMm)} pixels/mm")
                        if(report.calibration.profile.protocol == CaptureProtocol.CONTROLLED_TRAY) Text("Held-out marker error: ${number(report.calibration.heldOutErrorPx)} px") else Text(stringResource(R.string.quick_dimension_error,number(report.calibration.referenceDimensionError?.times(100))))
                        if(!report.capture.acquisitionTimeKnown) Text(stringResource(R.string.quick_unknown_acquisition))
                        Text("Capture protocol: ${report.calibration.profile.protocol}; profile ${report.calibration.profile.id} v${report.calibration.profile.version}")
                        Text("Focus variance: ${number(report.quality.focusVariance)}")
                    }
                    PremiumPanel {
                        Text("Assumptions and versions", style = MaterialTheme.typography.titleLarge)
                        Text("Density ${number(report.assumptions.densityKgPerM3, 0)} kg/m³")
                        Text("Thickness coefficient ${number(report.assumptions.thicknessFactor)}")
                        Text("Algorithm ${report.algorithmVersion}")
                        Text("Model ${report.model?.version ?: "geometric baseline / no trained model"}")
                        Text("Dataset ${report.model?.datasetVersion ?: "no laboratory calibration dataset"}")
                        Text("Profile ${report.calibration.profile.version}")
                        Text("Report schema ${report.schemaVersion} · ${report.distribution.configuration.name}")
                    }
                    PremiumPanel {
                        Text("Source photograph", style = MaterialTheme.typography.titleLarge)
                        Text("Sample ${report.sampleId}")
                        Text(report.capture.device)
                        Text("${report.capture.nativeWidth} × ${report.capture.nativeHeight} native pixels · camera ${report.capture.cameraId}")
                        Text(DateFormat.getDateTimeInstance().format(Date(report.capture.createdAtEpochMs)))
                        Text("Original orientation ${report.capture.exifOrientation}")
                        report.capture.sourceSha256?.let { Text("SHA-256 $it", style = MaterialTheme.typography.bodyMedium) }
                    }
                    (report.calibration.limitations + report.quality.warnings + report.distribution.warnings).forEach { Text("• $it") }
                }
            }
        }
        }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (!saved) Text("Save before exporting.", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrimaryAction({ vm.save() }, enabled = !saved && !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("saveReport")) { Text(if (saved) "Saved offline" else if (busy) "Saving…" else "Save result") }
                    OutlinedButton(export, enabled = saved, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("exportReport")) { Text("Export") }
                }
            }
        }
    }
}
}
@Composable private fun ReportCard(report: AnalysisSummary, open: () -> Unit, selected: Boolean? = null, select: () -> Unit = {}) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected != null) Checkbox(selected, { select() }, enabled = !report.legacy, modifier = Modifier.semantics { contentDescription = "Select ${report.sampleId} for comparison" })
            Text(report.sampleId, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        }
        Text(ReportDates.format(report.createdAtEpochMs), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("${report.particleCount} particles · ${if (report.legacy) "incomplete legacy record" else "research estimate"}")
        TextButton(open, Modifier.heightIn(min = 48.dp)) { Text("Open report") }
    }
    }
}
@Composable internal fun PremiumHistoryScreen(state: AppState, vm: GranulyxViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    val sampleProjects = remember(state.samples) { state.samples.associate { it.id to it.projectId } }
    val linkedProjects = remember(state.links, sampleProjects) { state.links.associate { it.reportId to sampleProjects[it.sampleUuid] } }
    val rows = remember(state.history, linkedProjects, state.projectId, query) {
        state.history.filter { it.sampleId.contains(query, ignoreCase = true) &&
            (state.projectId.isEmpty() || it.id !in linkedProjects || linkedProjects[it.id] == state.projectId) }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SectionTitle("Saved specimens", "Reopen your work or compare two compatible reports.") }
        item { OutlinedTextField(query, { query = it }, label = { Text("Search sample ID") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("historySearch")) }
        item { OutlinedButton({ vm.researchPage(Screen.LIBRARY,null) }) { Text("Projects and samples") }; FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(state.projectId == "",{ vm.mutable.update { it.copy(projectId = "") } },label = { Text("All projects") }); state.projects.forEach { p -> FilterChip(state.projectId == p.id,{ vm.mutable.update { it.copy(projectId = p.id) } },label = { Text(p.name) }) } } }
        item { PilotEntry(state) }
        item { OutlinedButton(vm::compare, enabled = state.selected.size == 2, modifier = Modifier.fillMaxWidth()) { Text("Compare selected (${state.selected.size}/2)") } }
        if (rows.isEmpty()) item { PremiumPanel { Text(if (query.isBlank()) "Your first specimen starts here" else "No matching sample IDs", style = MaterialTheme.typography.titleLarge); Text("Capture and save an accepted specimen to create a record.") } }
        items(rows, key = { it.id }) { r -> ReportCard(r, { vm.open(r.id) }, r.id in state.selected, { vm.select(r.id) }) }
    }
}
@Composable internal fun PremiumComparisonScreen(state: AppState) {
    Page {
        val compatible=state.comparison.size == 2 && com.granulyx.fm.domain.ReportCompatibility.compatible(state.comparison[0],state.comparison[1])
        SectionTitle("Compare specimens", if(compatible) "Matching assumptions and coverage. Differences are research estimates." else stringResource(R.string.quick_cross_method))
        GradationChart(state.comparison)
        state.comparison.forEach { report -> PremiumPanel { Text(report.sampleId, style = MaterialTheme.typography.titleLarge); Text("${report.calibration.profile.protocol} · ${report.calibration.profile.id} · ${report.algorithmVersion}"); SieveTable(report) } }
    }
}
@Composable internal fun PremiumSettingsScreen(state: AppState, vm: GranulyxViewModel, help: () -> Unit, exportTray: () -> Unit) {
    val tour = LocalScreenTour.current
    val initial = state.settings
    if (!state.ready) { Page { Text("Loading settings…") }; return }
    val draft = state.settingsDraft ?: SettingsDraft.from(initial)
    LaunchedEffect(Unit) { vm.initializeSettingsDraft() }
    Page {
        SectionTitle("Make it yours", "Appearance changes immediately. Save scientific settings explicitly.")
        ScreenTourEntry(ScreenTourPhase.SETTINGS)
        CaptureMethodChooser(state,vm)
        PremiumPanel {
            Text("Appearance", style = MaterialTheme.typography.titleLarge)
            TourTarget(ScreenTourTarget.THEME) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePreference.entries.forEach { value -> FilterChip(state.appearance.theme == value, { vm.appearanceTheme(value) }, enabled = tour.allows(ScreenTourTarget.THEME), label = { Text(value.name.lowercase().replaceFirstChar { it.titlecase() }) }, modifier = Modifier.heightIn(min = 48.dp).testTag("theme${value.name}")) }
            }
            }
            TourTarget(ScreenTourTarget.ACCESSIBILITY) { Column {
                SettingSwitch("Reduce motion", state.appearance.reduceMotion, vm::appearanceMotion, "reduceMotion", tour.allows(ScreenTourTarget.ACCESSIBILITY))
                SettingSwitch("Reduce transparency", state.appearance.reduceTransparency, vm::appearanceTransparency, "reduceTransparency", tour.allows(ScreenTourTarget.ACCESSIBILITY))
            } }
        }
        PremiumPanel {
            Text("Capture and tray", style = MaterialTheme.typography.titleLarge)
            Text(if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) "A4 landscape · 30 mm markers · DICT_4X4_50 IDs 0–3 · sample area 180 × 110 mm" else stringResource(R.string.quick_setup_description))
            val activeProfile=state.captureProfile
            val draftDark=if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) draft.darkTray else draft.quickDark
            val savedBackground = activeProfile.background.name.lowercase().replaceFirstChar { it.titlecase() }
            val exportInfo = stringResource(R.string.st_saved_background, savedBackground) + if (draftDark != (activeProfile.background == Background.DARK)) " " + stringResource(R.string.st_background_draft) else ""
            TourTarget(ScreenTourTarget.EXPORT_TRAY, info = exportInfo) {
                OutlinedButton(exportTray, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("exportTray"), enabled = tour.allows(ScreenTourTarget.EXPORT_TRAY)) { Text(if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) "Export saved ${initial.profile.background.name.lowercase()} tray PDF" else stringResource(R.string.quick_export_cards)) }
            }
            TourTarget(ScreenTourTarget.TRAY_BACKGROUND) { SettingSwitch(if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) "Dark matte ROI (off = light)" else stringResource(R.string.quick_background), draftDark, { value -> vm.editSettingsDraft { if(state.captureProtocol == CaptureProtocol.CONTROLLED_TRAY) it.copy(darkTray = value) else it.copy(quickDark = value) } }, enabled = tour.allows(ScreenTourTarget.TRAY_BACKGROUND)) }
            TourTarget(ScreenTourTarget.PRINT_VERIFICATION) {
                OutlinedButton({ vm.researchPage(Screen.TRAY,null) },enabled = tour.allows(ScreenTourTarget.PRINT_VERIFICATION),modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("printVerified")) { Text(if(state.trayReady) "Review recorded ruler measurements" else "Open tray verification wizard") }
            }
        }
        PremiumPanel {
            Text("Mass assumptions", style = MaterialTheme.typography.titleLarge)
            TourTarget(ScreenTourTarget.DENSITY) { OutlinedTextField(draft.density, { value -> vm.editSettingsDraft { it.copy(density = value) } }, enabled = tour.allows(ScreenTourTarget.DENSITY), label = { Text("Density kg/m³") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("densityInput")) }
            TourTarget(ScreenTourTarget.THICKNESS) { OutlinedTextField(draft.thickness, { value -> vm.editSettingsDraft { it.copy(thickness = value) } }, enabled = tour.allows(ScreenTourTarget.THICKNESS), label = { Text("Thickness / minor-axis coefficient (0–1)") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("thicknessInput")) }
            Text("19, 12.5, 9.5 and 4.75 mm plus unknown pan. FM is unavailable for incomplete specimen coverage.")
            Text("These assumptions need laboratory calibration. Saved results keep their original values.")
        }
        PremiumPanel { Text("Developer options", style = MaterialTheme.typography.titleLarge); TourTarget(ScreenTourTarget.DEBUG_MASK) { SettingSwitch("Save developer mask artifact", draft.debug, { value -> vm.editSettingsDraft { it.copy(debug = value) } }, enabled = tour.allows(ScreenTourTarget.DEBUG_MASK)) } }
        TourTarget(ScreenTourTarget.SAVE_SETTINGS) {
        PrimaryAction(onClick = {
            try { vm.saveSettings(initial.copy(profile = initial.profile.copy(background = if (draft.darkTray) Background.DARK else Background.LIGHT, printScaleVerified = draft.printVerified), assumptions = MassAssumptions(draft.density.toDouble(), draft.thickness.toDouble()), debug = draft.debug, quickProfile = initial.quickProfile.copy(background = if(draft.quickDark) Background.DARK else Background.LIGHT))) }
            catch (e: Exception) { vm.error("Enter positive finite density and thickness between 0 and 1.") }
        }, enabled = tour.allows(ScreenTourTarget.SAVE_SETTINGS), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("saveSettings")) { Text("Save settings") }
        }
        OutlinedButton(help, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settingsHelp").tourBackground(tour), enabled = !tour.open) { Text(androidx.compose.ui.res.stringResource(R.string.guide_settings)) }
        PremiumPanel(Modifier.tourBackground(tour)) {
            Text(stringResource(R.string.clean_storage),style = MaterialTheme.typography.titleLarge)
            OutlinedButton({ vm.go(Screen.CLEANER) },enabled = !tour.open && !state.busy,modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("openCleaner")) { Text(stringResource(R.string.clean_title)) }
        }
        Box(Modifier.tourBackground(tour)) { BackupControls(state,vm) }
        Text("Fine aggregate is future research. No trained regression model is bundled.", style = MaterialTheme.typography.bodyMedium)
    }
}
@Composable private fun SettingSwitch(label: String, checked: Boolean, change: (Boolean) -> Unit, tag: String = label, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Text(label, Modifier.weight(1f)); Switch(checked, change, Modifier.testTag(tag).semantics { contentDescription = label }, enabled = enabled) }
}
