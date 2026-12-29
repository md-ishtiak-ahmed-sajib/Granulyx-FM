package com.granulyx.fm

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.granulyx.fm.domain.PilotStudy
import com.granulyx.fm.model.*
import java.util.Locale
import java.util.UUID

private fun Double?.display() = this?.let { "%.3f".format(Locale.ROOT, it) } ?: "unavailable"
private fun CaptureProtocol.title() = if (this == CaptureProtocol.CONTROLLED_TRAY) "Controlled tray" else "Quick photo"
private fun uuid() = UUID.randomUUID().toString()

@Composable internal fun PilotEntry(app: AppState) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton({ open = true }, Modifier.fillMaxWidth().testTag("pilotEntry")) { Text("Research pilot") }
    if (open) Dialog({ open = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
                TextButton({ open = false }) { Text("Close pilot") }
                PilotPanel(app)
            }
        }
    }
}

@Composable internal fun PilotPanel(app: AppState, vm: PilotViewModel = viewModel()) {
    val ui by vm.state.collectAsState()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let(vm::export)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let(vm::preview)
    }
    ui.preview?.let { plan ->
        AlertDialog(onDismissRequest = vm::cancelPreview,
            title = { Text("Review pilot restore") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("All projects · ${plan.additions} new records · ${plan.duplicates} identical · ${plan.conflicts.size} conflicts")
                Text("File contains ${plan.incoming.sheets.size} worksheets, ${plan.incoming.attempts.size} attempts and ${plan.incoming.corrections.size} corrections.")
                if (plan.conflicts.isNotEmpty()) Text("Nothing will be restored. Keep both copies for review.")
                plan.conflicts.forEach { Text(it) }
                if (plan.additions > 0 && plan.conflicts.isEmpty()) Text("New revisions can change the dashboard. Existing records are preserved.")
                if (ui.notice.isNotEmpty()) Text(ui.notice)
            } },
            dismissButton = { TextButton(vm::cancelPreview, enabled = !ui.busy) { Text("Cancel") } },
            confirmButton = { Button(vm::restore, enabled = !ui.busy && plan.additions > 0 && plan.conflicts.isEmpty()) {
                Text("Confirm restore")
            } })
    }
    val samples = app.samples.filter { app.projectId.isBlank() || it.projectId == app.projectId }
    var selected by rememberSaveable { mutableStateOf("") }
    val sample = samples.find { it.id == selected }
    val book = ui.book
    if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (ui.notice.isNotBlank()) Text(ui.notice, Modifier.heightIn(max = 88.dp).verticalScroll(rememberScrollState()))
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Research pilot", style = MaterialTheme.typography.headlineSmall)
        Text("Practice only · Single-batch specimens. Lab FM and mass acceptance are locked until procedure review.")
        if (book == null) {
            OutlinedButton(vm::refresh, enabled = !ui.busy) { Text("Reload pilot") }
            return@Column
        }
        var section by rememberSaveable { mutableStateOf("Validation") }
        for (name in listOf("Validation", "Worksheet", "Attempts")) {
            FilterChip(section == name, { section = name }, { Text(name) }, enabled = !ui.busy)
        }
        if (samples.isEmpty()) Text("Create a physical sample under Projects and samples first.")
        if (section == "Validation") PilotDashboard(book, samples)
        else {
            Text("Choose one specimen. Changing specimen or section clears unsaved fields.")
            samples.forEach { s ->
                val project = app.projects.find { it.id == s.projectId }?.name.orEmpty()
                FilterChip(selected == s.id, { selected = s.id }, { Text("$project · ${s.label}") }, enabled = !ui.busy)
            }
            if (sample != null) key(sample.id) {
                if (section == "Worksheet") Worksheet(sample, app.samples, vm, ui)
                else Attempts(sample, app, vm, ui)
            }
        }
        HorizontalDivider()
        Text("Private records stay on this device outside library backups. JSON includes all projects and IDs. Keep it private.")
        Text("Restore your library first. Select a trusted pilot export up to 4 MiB. Review before merging.")
        OutlinedButton({ restore.launch(arrayOf("*/*")) }, enabled = !ui.busy) { Text("Restore pilot JSON") }
        OutlinedButton({ export.launch("pilot-private.json") }, enabled = !ui.busy) { Text("Export all pilot JSON") }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable private fun Entry(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, { change(it.take(160)) }, Modifier.fillMaxWidth().testTag(label),
        label = { Text(label) }, singleLine = true)
}

@Composable private fun Worksheet(s: SampleRecord, samples: List<SampleRecord>, vm: PilotViewModel, ui: PilotUi) {
    val revisions = ui.book!!.sheets.filter { it.sample == s.id }
    var unit by rememberSaveable { mutableStateOf("g") }
    var start by rememberSaveable { mutableStateOf("") }
    var reference by rememberSaveable { mutableStateOf("") }
    var masses by rememberSaveable { mutableStateOf(List(5) { "" }) }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) vm.importCsv(it, s, samples)
    }
    LaunchedEffect(ui.imported) {
        ui.imported?.takeIf { it.first == s.id }?.second?.let { values ->
            unit = "kg"; masses = values.map { it.toString() }; start = ""; confirmed = false
            vm.consumed()
        }
    }
    Text("Practice revisions: ${revisions.size}. Latest saved revision feeds Validation.")
    revisions.lastOrNull()?.let { Text("${it.reference} · start ${it.start} ${it.unit} · retained and pan ${it.retained}") }
    OutlinedButton({ picker.launch(arrayOf("*/*")) }, enabled = !ui.busy) { Text("Preview CSV in kg") }
    Text("Import replaces fields. Use sample_id, aperture_um, mass, unit. Enter zero only when measured.")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (u in listOf("g","kg")) FilterChip(unit == u, {
            if (unit != u) { unit = u; start = ""; masses = List(5) { "" }; confirmed = false }
        }, { Text(u) })
    }
    Text("Changing units clears mass fields.")
    Entry("Worksheet reference", reference) { reference = it; confirmed = false }
    Entry("Starting dry mass ($unit)", start) { start = it; confirmed = false }
    val labels = PilotStudy.apertures.map { "${it / 1000.0} mm" } + "Pan"
    labels.forEachIndexed { i, label ->
        Entry("$label ($unit)", masses[i]) { v -> masses = masses.toMutableList().also { it[i] = v }; confirmed = false }
    }
    val sheet = PilotSheet("", s.id, 0, unit, start.toDoubleOrNull() ?: Double.NaN,
        masses.map { it.toDoubleOrNull() ?: Double.NaN }, reference.trim(), PilotStudy.apertures, true)
    val preview = runCatching { PilotStudy.balance(sheet) }.getOrNull()
    if (preview == null) Text("Complete every field. Use a decimal point, positive totals and non-negative readings.")
    else {
        Text("Recovered ${preview.recovered.display()} $unit · recovered minus start ${preview.difference.display()} $unit")
        Text("Practice percentages use recovered total including pan. No balance verdict.")
        preview.rows.forEachIndexed { i, row ->
            Text("${labels[i]} · retained ${row.percentRetained.display()}% · cumulative ${row.cumulativePercentRetained.display()}% · passing ${row.percentPassing.display()}%")
        }
        FilterChip(confirmed, { confirmed = !confirmed }, { Text("I checked the same complete specimen and units") })
    }
    Button({ vm.save(sheet.copy(id = uuid(), timestamp = System.currentTimeMillis())) },
        enabled = !ui.busy && preview != null && confirmed) { Text("Save practice revision") }
}

@Composable private fun Attempts(s: SampleRecord, app: AppState, vm: PilotViewModel, ui: PilotUi) {
    var method by rememberSaveable { mutableStateOf(CaptureProtocol.CONTROLLED_TRAY) }
    var repeat by rememberSaveable { mutableIntStateOf(1) }
    var reason by rememberSaveable { mutableStateOf("") }
    var setup by rememberSaveable { mutableStateOf("") }
    var processing by rememberSaveable { mutableStateOf("") }
    var report by rememberSaveable { mutableStateOf<String?>(null) }
    var attemptId by rememberSaveable { mutableStateOf(uuid()) }
    LaunchedEffect(ui.book?.attempts?.size) {
        if (ui.book?.attempts?.any { it.id == attemptId } == true) attemptId = uuid()
        if (ui.notice == "Attempt recorded.") { reason = ""; setup = ""; processing = ""; report = null }
    }
    val reports = app.links.filter { it.sampleUuid == s.id }.map { it.reportId }.toSet()

    Text("Log every attempt in order. Use one complete rearrangement per repeat. Retry a failed attempt under the same number.")
    CaptureProtocol.entries.forEach { m ->
        FilterChip(method == m, { method = m; report = null }, { Text(m.title()) })
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (n in 1..3) FilterChip(repeat == n, { repeat = n; report = null }, { Text("$n") })
    }
    Text("Repeat $repeat · choose a saved photo or record a rejection.")
    FilterChip(report == null, { report = null }, { Text("Rejected attempt") })
    app.history.filter { it.id in reports }.forEach { r ->
        FilterChip(report == r.id, { report = r.id }, { Text("${java.util.Date(r.createdAtEpochMs)} · ${r.id.take(8)}") })
    }
    if (report == null) Entry("Reason for rejection", reason) { reason = it }
    Entry("Setup seconds (optional)", setup) { setup = it }
    Entry("Processing seconds (optional)", processing) { processing = it }
    val valid = listOf(setup, processing).all { it.isBlank() || it.toDoubleOrNull()?.let { n -> n.isFinite() && n >= 0 } == true }
    if (!valid) Text("Enter non-negative seconds or leave blank.")
    Button({
        vm.record(PilotAttempt(attemptId, s.id, System.currentTimeMillis(), method, repeat,
            if (report == null) reason.trim() else "", setupSeconds = setup.toDoubleOrNull(),
            processingSeconds = processing.toDoubleOrNull()), report)
    }, enabled = valid && !ui.busy && (report != null || reason.isNotBlank())) { Text("Record attempt") }
    val book = ui.book!!
    book.attempts.filter { it.sample == s.id && it.protocol == method }.forEach { a ->
        key(a.id,a.reportId) {
            Text("Repeat ${a.repeat} · ${a.blocked ?: a.reportId ?: a.reason}")
            if (a.reportId != null) {
                var editing by remember { mutableStateOf(false) }
                var target by remember { mutableStateOf<String?>(null) }
                var explanation by rememberSaveable { mutableStateOf("") }
                var review by remember { mutableStateOf(false) }
                if (!editing) {
                    OutlinedButton({ editing = true }, enabled = !ui.busy) { Text("Correct repeat ${a.repeat}") }
                } else {
                    Text("Choose a replacement from the same specimen and method, or reopen the repeat. No photographs will be deleted.")
                    FilterChip(target == "", { target = "" }, { Text("Remove mistaken link and reopen repeat") })
                    app.history.filter { it.id in reports && it.id != a.reportId }.forEach { r ->
                        FilterChip(target == r.id, { target = r.id }, {
                            Text("${java.util.Date(r.createdAtEpochMs)} · ${r.id.take(8)}")
                        })
                    }
                    Entry("Correction reason",explanation) { explanation = it }
                    Button({ review = true }, enabled = !ui.busy && target != null && explanation.isNotBlank()) {
                        Text("Review correction")
                    }
                    TextButton({ editing = false; explanation = ""; target = null }) { Text("Cancel correction") }
                    if (review) AlertDialog(onDismissRequest = { review = false },
                        title = { Text("Correct repeat ${a.repeat}?") },
                        text = { Text("${s.label} · ${method.title()}\n${a.reportId} → ${target.orEmpty().ifEmpty { "Reopen repeat" }}\n$explanation\nValidation will use the updated attempts. The original remains in the audit history.", Modifier.verticalScroll(rememberScrollState())) },
                        dismissButton = { TextButton({ review = false }) { Text("Cancel") } },
                        confirmButton = { Button({
                            review = false
                            vm.correct(a,target?.takeIf { it.isNotEmpty() },explanation)
                        }, enabled = !ui.busy) { Text("Confirm correction") } })
                }
            }
        }
    }
    book.corrections.filter { it.before.sample == s.id && it.before.protocol == method }.forEach { c ->
        Text("Correction · ${java.util.Date(c.timestamp)} · repeat ${c.before.repeat}\n${c.before.reportId} → ${c.after?.reportId ?: "Reopened"}\n${c.reason}")
    }


}

@Composable private fun PilotDashboard(book: PilotBook, samples: List<SampleRecord>) {
    var source by rememberSaveable { mutableStateOf<String?>(null) }
    Text("History project filter · current sample source")
    FilterChip(source == null, { source = null }, { Text("All sources") })
    samples.map { it.notes.source }.distinct().forEach { name ->
        FilterChip(source == name, { source = name }, { Text(name.ifBlank { "Unknown source" }) })
    }
    val selected = samples.filter { source == null || it.notes.source == source }
    Text("Visible coarse only · pan excluded. Practice errors use the latest sheet without a balance verdict. Log every attempt manually. Missing logs do not establish yield.")
    for (method in CaptureProtocol.entries) {
        val rows = remember(book, selected, method) { selected.map { PilotStudy.stats(book, it.id, method) } }
        HorizontalDivider()
        Text(method.title(), style = MaterialTheme.typography.titleLarge)
        Text("Specimens with comparison: ${rows.count { it.mae != null }} · mean absolute error ${PilotStudy.meanMae(rows).display()} pp")
        if (rows.mapNotNull { if (it.mae != null) it.cohort else null }.distinct().size > 1) Text("Incompatible settings. Pooled error withheld.")
        if (rows.none { it.started > 0 }) Text("Yield unavailable. No attempts logged.")
        rows.filter { it.started > 0 }.forEach { row ->
            Text(selected.first { it.id == row.sample }.label, style = MaterialTheme.typography.titleMedium)
            Text("${row.attempts} attempts · first accepted ${row.firstAccepted}/${row.started} started · ${row.accepted}/3 repeats saved · ${row.usable}/3 eligible photos")
            Text(row.blocked ?: "Retained MAE ${row.mae.display()} pp · cumulative MAE ${row.cumulativeMae.display()} pp")
            if (row.bias.isNotEmpty() || row.sd.isNotEmpty()) PilotStudy.apertures.forEachIndexed { i, um ->
                Text("${um / 1000.0} mm · bias ${row.bias.getOrNull(i).display()} pp · repeat SD ${row.sd.getOrNull(i).display()} pp")
            }
        }
    }
}
