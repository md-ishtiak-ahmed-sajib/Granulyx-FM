package com.granulyx.fm

import android.os.Bundle
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.granulyx.fm.data.UserSettings
import com.granulyx.fm.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.*
import kotlin.math.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { GranulyxApp() } }
}
private fun number(value: Double?, decimals: Int = 2) = value?.let { String.format(Locale.US, "%.${decimals}f", it) } ?: "Unknown"
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun GranulyxApp(vm: GranulyxViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { vm.export(it, "csv") }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { vm.export(it, "json") }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { vm.export(it, "pdf") }
    val bundle = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { vm.export(it, "zip") }
    val tray = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf"), vm::exportTray)
    BackHandler(state.screen != Screen.HOME) { if (state.busy) vm.cancel() else vm.go(Screen.HOME) }
    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF164B70), secondary = Color(0xFFA76109), surface = Color(0xFFF8F8F4), background = Color(0xFFF8F8F4))) {
        Scaffold(topBar = { TopAppBar(title = { Text("Granulyx FM") }, navigationIcon = { if (state.screen != Screen.HOME) TextButton(onClick = { if (state.busy) vm.cancel() else vm.go(Screen.HOME) }) { Text("Home") } }) }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                state.message?.let { message -> ElevatedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { Column(Modifier.padding(12.dp)) { Text(message); TextButton(onClick = vm::clearMessage) { Text("Dismiss") } } } }
                when (state.screen) {
                    Screen.HOME -> Home(state, vm)
                    Screen.CAPTURE -> CaptureScreen(state, vm)
                    Screen.ANALYSIS -> AnalysisScreen(state, vm)
                    Screen.RESULTS -> ResultsScreen(state, vm, { csv.launch("granulyx-${state.result?.id}.csv") }, { json.launch("granulyx-${state.result?.id}.json") }, { bundle.launch("granulyx-${state.result?.id}.zip") }, { pdf.launch("granulyx-${state.result?.id}.pdf") })
                    Screen.HISTORY -> HistoryScreen(state, vm)
                    Screen.COMPARE -> ComparisonScreen(state)
                    Screen.SETTINGS -> SettingsScreen(state.settings, vm::saveSettings, vm::error) { tray.launch("granulyx-tray-${state.settings.profile.background.name.lowercase()}-v1.pdf") }
                }
            }
        }
    }
}
@Composable private fun Home(state: AppState, vm: GranulyxViewModel) {
    Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Coarse aggregate research", style = MaterialTheme.typography.headlineMedium)
        Text("Estimate gradation of a photographed 4.75–20 mm specimen. Use the A4 four-marker tray, dry separated particles and diffuse lighting.")
        OutlinedTextField(state.sampleId, vm::sampleId, label = { Text("Physical sample ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("${state.settings.configuration.name}: ${state.settings.configuration.sieves.joinToString { number(it.apertureMm) }} mm + pan")
        Text("Research use only. Geometric mass is an uncalibrated estimate. Fine aggregate capture and laboratory-equivalent claims are unavailable.", style = MaterialTheme.typography.bodyMedium)
        if (!state.settings.profile.printScaleVerified) Text("First print the tray at 100%, verify the 100 mm scale with a ruler, then confirm in Settings.", color = MaterialTheme.colorScheme.error)
        Button(onClick = { vm.go(Screen.CAPTURE) }, enabled = state.ready && state.sampleId.isNotBlank() && state.settings.profile.printScaleVerified, modifier = Modifier.fillMaxWidth()) { Text("Capture specimen") }
        OutlinedButton(onClick = { vm.go(Screen.SETTINGS) }, modifier = Modifier.fillMaxWidth()) { Text("Capture and measurement settings") }
        OutlinedButton(onClick = { vm.go(Screen.HISTORY) }, enabled = state.ready, modifier = Modifier.fillMaxWidth()) { Text("Saved history and comparison") }
        Text("Offline • Android 10+ • Algorithm $ALGORITHM_VERSION", style = MaterialTheme.typography.labelMedium)
    }
}
@Composable private fun AnalysisScreen(state: AppState, vm: GranulyxViewModel) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Analysis", style = MaterialTheme.typography.headlineMedium)
        when (val analysis = state.analysis) {
            is AnalysisState.Processing -> { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()); Text(analysis.stage.name.lowercase().replaceFirstChar { it.titlecase() }); Text("Checking a captured photograph with its calibration profile.") }
            is AnalysisState.Rejected -> { Text("Capture rejected: ${analysis.code}", color = MaterialTheme.colorScheme.error); Text(analysis.message); Text(analysis.action) }
            is AnalysisState.Failed -> { Text("Analysis failed", color = MaterialTheme.colorScheme.error); Text(analysis.message); Text("No measurement was accepted. Retry after checking storage and capture conditions.") }
            AnalysisState.Cancelled -> Text("Analysis cancelled. No result was saved.")
            else -> Text("Checking capture…")
        }
        if (state.busy) OutlinedButton(onClick = vm::cancel) { Text("Cancel analysis") }
        else Button(onClick = { vm.go(Screen.CAPTURE) }) { Text("Recapture") }
    }
}
@Composable private fun ResultsScreen(state: AppState, vm: GranulyxViewModel, exportCsv: () -> Unit, exportJson: () -> Unit, exportBundle: () -> Unit, exportPdf: () -> Unit) {
    val r = state.result
    if (r == null) { Text("A complete report is unavailable. See the explanation above.", Modifier.padding(20.dp)); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text(r.sampleId, style = MaterialTheme.typography.headlineMedium); Text("${r.particles.size} accepted particles • ${r.exclusions.size} excluded contours") }
        item { ElevatedCard { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${r.distribution.method} mass estimate", style = MaterialTheme.typography.titleLarge)
            Text(r.researchStatus)
            Text("Scope: ${r.distribution.scopeLabel}")
            Text("FM estimate: ${r.fm.fm?.let { number(it) } ?: "Unavailable"}", style = MaterialTheme.typography.titleMedium)
            r.fm.unavailableReason?.let { Text(it) }
            Text("Confidence: quality evidence available; statistical uncertainty has not been calibrated.")
        } } }
        item { Text("Estimated gradation", style = MaterialTheme.typography.titleLarge); GradationChart(listOf(r)); SieveTable(r) }
        item { Text("Particle overlay", style = MaterialTheme.typography.titleLarge); Text("Green numbered outlines: accepted. Red outlines: excluded. Coordinates refer to the rectified ROI."); ReportImage(vm.imageFile(r, "overlay.jpg").path) }
        item { Text("Calibration and quality", style = MaterialTheme.typography.titleLarge)
            Text("Four markers verified • ${number(r.calibration.pixelsPerMm)} pixels/mm (${number(r.calibration.nativePixelsPerMm)} native)")
            Text("Held-out marker error: ${number(r.calibration.heldOutErrorPx)} px • focus variance: ${number(r.quality.focusVariance)}")
            Text("Density ${number(r.assumptions.densityKgPerM3, 0)} kg/m³ • thickness coefficient ${number(r.assumptions.thicknessFactor)}")
            Text("Algorithm ${r.algorithmVersion} • model ${r.model?.version ?: "geometric baseline / no trained model"}")
            (r.calibration.limitations + r.quality.warnings + r.distribution.warnings).forEach { Text("• $it", Modifier.padding(top = 4.dp)) }
        }
        if (r.exclusions.isNotEmpty()) item { Text("Exclusions", style = MaterialTheme.typography.titleLarge); r.exclusions.groupingBy { it.reason }.eachCount().forEach { (reason, count) -> Text("$count: $reason") } }
        item {
            if (!state.saved) Button(onClick = vm::save, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text(if (state.busy) "Saving…" else "Save analysis and images") }
            else Text("Saved offline with original assumptions and calibration.")
            OutlinedButton(onClick = exportCsv, enabled = state.saved, modifier = Modifier.fillMaxWidth()) { Text("Export CSV") }
            OutlinedButton(onClick = exportPdf, enabled = state.saved, modifier = Modifier.fillMaxWidth()) { Text("Export PDF report") }
            OutlinedButton(onClick = exportJson, enabled = state.saved, modifier = Modifier.fillMaxWidth()) { Text("Export complete research JSON") }
            OutlinedButton(onClick = exportBundle, enabled = state.saved, modifier = Modifier.fillMaxWidth()) { Text("Export photograph and report bundle") }
        }
    }
}
@Composable private fun ReportImage(path: String) {
    var bitmap by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(path) { bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 2 }) } }
    bitmap?.let { Image(it.asImageBitmap(), "Accepted and excluded particle outlines on rectified specimen", Modifier.fillMaxWidth().heightIn(max = 320.dp)) } ?: Text("Overlay file is unavailable.")
}
@Composable private fun SieveTable(r: AnalysisResult) {
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        Row { listOf("Sieve mm", "Mass kg", "Retained %", "Cumulative %", "Passing %").forEach { Text(it, Modifier.width(108.dp).padding(4.dp), style = MaterialTheme.typography.labelLarge) } }
        r.sieves.forEach { row -> Row { listOf(row.apertureUm?.let { number(it / 1000.0) } ?: "Pan", number(row.estimatedMassKg, 5), number(row.percentRetained), number(row.cumulativePercentRetained), number(row.percentPassing)).forEach { Text(it, Modifier.width(108.dp).padding(4.dp)) } } }
    }
}
@Composable private fun GradationChart(reports: List<AnalysisResult>) {
    val colors = listOf(Color(0xFF164B70), Color(0xFFA76109))
    val apertures = reports.flatMap { it.sieves.mapNotNull { row -> row.apertureUm?.toDouble() } }
    val minimum = ln(apertures.minOrNull() ?: 1.0); val maximum = ln(apertures.maxOrNull() ?: 2.0)
    Text("Percent passing (0–100%) • logarithmic sieve aperture, small → large")
    Canvas(Modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = "Estimated gradation chart. Exact sieve and percentage values are available in the accompanying table." }) {
        val left = 12f; val bottom = size.height - 12; val width = size.width - 24; val height = bottom - 12
        for (i in 0..4) { val y = bottom - height * i / 4; drawLine(Color.LightGray, Offset(left, y), Offset(left + width, y), 1f) }
        reports.forEachIndexed { index, r ->
            val points = r.sieves.filter { it.apertureUm != null && it.percentPassing != null }.sortedBy { it.apertureUm }.map { row -> Offset(left + ((ln(row.apertureUm!!.toDouble()) - minimum) / max(maximum-minimum, .001) * width).toFloat(), bottom - (row.percentPassing!! / 100 * height).toFloat()) }
            points.zipWithNext().forEach { (a, b) -> drawLine(colors[index % colors.size], a, b, 3f) }
            points.forEach { drawCircle(colors[index % colors.size], 5f, it) }
        }
    }
    reports.forEachIndexed { index, r -> Text("${if (index == 0) "Blue" else "Amber"}: ${r.sampleId}") }
}
@Composable private fun HistoryScreen(state: AppState, vm: GranulyxViewModel) {
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Saved history", style = MaterialTheme.typography.headlineMedium); Text("Select two compatible reports for comparison."); Button(onClick = vm::compare, enabled = state.selected.size == 2) { Text("Compare selected") } }
        if (state.history.isEmpty()) item { Text("No saved analyses yet. Capture and save an accepted specimen to create a record.") }
        items(state.history, key = { it.id }) { r -> OutlinedCard { Column(Modifier.padding(12.dp)) {
            Row { Checkbox(r.id in state.selected, { vm.select(r.id) }, enabled = !r.legacy); Text(r.sampleId, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium) }
            Text(DateFormat.getDateTimeInstance().format(Date(r.createdAtEpochMs))); Text("${r.particleCount} particles • ${r.method}")
            TextButton(onClick = { vm.open(r.id) }) { Text("Open report") }
        } } }
    }
}
@Composable private fun ComparisonScreen(state: AppState) {
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Compatible specimen comparison", style = MaterialTheme.typography.headlineMedium); Text("Both reports use the same assumptions and coverage. Differences are research estimates."); GradationChart(state.comparison) }
        items(state.comparison) { r -> Text(r.sampleId, style = MaterialTheme.typography.titleLarge); SieveTable(r) }
    }
}
@Composable private fun SettingsScreen(initial: UserSettings, save: (UserSettings) -> Unit, error: (String) -> Unit, exportTray: () -> Unit) {
    var dark by remember { mutableStateOf(initial.profile.background == Background.DARK) }
    var scale by remember { mutableStateOf(initial.profile.printScaleVerified) }
    var debug by remember { mutableStateOf(initial.debug) }
    var density by remember { mutableStateOf(initial.assumptions.densityKgPerM3.toString()) }
    var thickness by remember { mutableStateOf(initial.assumptions.thicknessFactor.toString()) }
    Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text("A4 landscape tray • 30 mm markers • DICT_4X4_50 IDs 0–3 • ROI 180 × 110 mm")
        OutlinedButton(onClick = exportTray) { Text("Export saved ${initial.profile.background.name.lowercase()} tray PDF") }
        Row { Switch(dark, { dark = it }); Text("Dark matte ROI (off = light)", Modifier.padding(12.dp)) }
        Row { Checkbox(scale, { scale = it }); Text("I measured the printed 100 mm scale and marker size at 100% print size.", Modifier.padding(8.dp)) }
        OutlinedTextField(density, { density = it }, label = { Text("Density kg/m³") }, singleLine = true)
        OutlinedTextField(thickness, { thickness = it }, label = { Text("Thickness / minor-axis coefficient (0–1)") }, singleLine = true)
        Text("Default coarse PSD: 19, 12.5, 9.5 and 4.75 mm plus unknown pan. FM is unavailable for incomplete specimen coverage.")
        Row { Switch(debug, { debug = it }); Text("Save developer mask artifact", Modifier.padding(12.dp)) }
        Text("Fine aggregate: future research mode. No trained regression artifact is bundled. Baseline mass assumptions require laboratory calibration.")
        Button(onClick = {
            try { save(initial.copy(profile = initial.profile.copy(background = if (dark) Background.DARK else Background.LIGHT, printScaleVerified = scale), assumptions = MassAssumptions(density.toDouble(), thickness.toDouble()), debug = debug)) }
            catch (e: Exception) { error("Enter positive finite density and thickness between 0 and 1.") }
        }, modifier = Modifier.fillMaxWidth()) { Text("Save settings") }
    }
}
