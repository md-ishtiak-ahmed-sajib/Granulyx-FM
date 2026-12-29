@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.granulyx.fm.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.granulyx.fm.ui.*
import com.granulyx.fm.R
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.toArgb
import kotlin.math.ln

@Composable fun GuideInvitation(start: () -> Unit, skip: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth().testTag("guideInvitation")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.guide_offer_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.guide_offer_body))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryAction(onClick = start, modifier = Modifier.heightIn(min = 48.dp).testTag("invitationStart")) { Text(stringResource(R.string.guide_start)) }
                TextButton(onClick = skip, modifier = Modifier.heightIn(min = 48.dp).testTag("invitationSkip")) { Text(stringResource(R.string.guide_skip)) }
            }
        }
    }
}

/** A separate window leaves the originating app content and its drafts composed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun GuideModal(state: GuideUiState, vm: GuideViewModel) {
    if (state.page == GuidePage.CLOSED) return
    Dialog(onDismissRequest = vm::back, properties = DialogProperties(dismissOnClickOutside = false)) {
        val window = (LocalView.current.parent as DialogWindowProvider).window
        val view = LocalView.current
        val surface = MaterialTheme.colorScheme.surface
        val light = MaterialTheme.colorScheme.onSurface.red < .5f
        // Compose 1.7's unrestricted Dialog measures from configuration, which includes
        // system bars on newer Android. Use the real window constraints to keep Next visible.
        DisposableEffect(window, view, surface, light) {
            window.setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT, android.view.WindowManager.LayoutParams.MATCH_PARENT)
            window.statusBarColor = surface.toArgb(); window.navigationBarColor = surface.toArgb()
            WindowCompat.getInsetsController(window, view).apply { isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light }
            onDispose { }
        }
        GuidePanel(state, vm, Modifier.fillMaxSize())
    }
}

@Composable fun GuidePanel(state: GuideUiState, vm: GuideViewModel, modifier: Modifier = Modifier) {
    if (state.page == GuidePage.CLOSED) return
    val title = stringResource(if (state.page == GuidePage.HELP) R.string.guide_help else R.string.guide_demo)
    Surface(modifier.testTag("guideModal").semantics { paneTitle = title }) {
        Scaffold(topBar = { Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = if (state.page == GuidePage.HELP) vm::close else vm::endTour,
                modifier = Modifier.heightIn(min = 48.dp).testTag("guideClose")) {
                Text(stringResource(if (state.page == GuidePage.HELP) R.string.guide_close else R.string.guide_skip_tour))
            }
        } }) { padding ->
            if (state.page == GuidePage.HELP) HelpScreen(state, vm, Modifier.padding(padding))
            else TourScreen(state, vm, Modifier.padding(padding))
        }
    }
}

@Composable private fun HelpScreen(state: GuideUiState, vm: GuideViewModel, modifier: Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.guide_scope))
        Text(stringResource(R.string.guide_research))
        PrimaryAction(vm::startTour, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("helpStartTour")) { Text(stringResource(R.string.guide_start)) }
        if (state.preferenceFailed) Text(stringResource(R.string.guide_preference_failed))
        helpTopics.forEachIndexed { index, topic ->
            val expanded = state.topic == index
            val description = stringResource(if (expanded) R.string.guide_expanded else R.string.guide_collapsed)
            OutlinedCard(onClick = { vm.topic(index) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .testTag("helpTopic$index").semantics { stateDescription = description }) {
                Text(stringResource(topic.title), Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
            }
            if (expanded) Bullets(topic.bullets)
        }
    }
}

@Composable private fun Bullets(array: Int) {
    stringArrayResource(array).forEach { text -> Text("• $text", Modifier.padding(vertical = 3.dp)) }
}

@Composable private fun TourScreen(state: GuideUiState, vm: GuideViewModel, modifier: Modifier) {
    var chapters by rememberSaveable { mutableStateOf(false) }
    // A different scroll state per chapter starts each new page at its heading.
    key(state.step) {
        Column(modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.guide_step, state.step + 1, tourSteps.size), Modifier.testTag("tourStep"), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(tourSteps[state.step].title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.guide_demo_note))
                TextButton(onClick = { chapters = !chapters }, modifier = Modifier.heightIn(min = 48.dp).testTag("tourChapters")) {
                    Text(stringResource(if (chapters) R.string.guide_hide_chapters else R.string.guide_chapters))
                }
                if (chapters) tourSteps.forEachIndexed { index, chapter ->
                    OutlinedButton(onClick = { vm.chapter(index); chapters = false }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("chapter$index")) {
                        Text(stringResource(R.string.guide_chapter_label, index + 1, stringResource(chapter.title)))
                    }
                }
                Bullets(tourSteps[state.step].bullets)
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (state.step) {
                            0 -> TrayExample(state, vm)
                            1 -> StonesExample(state, vm)
                            2 -> PhotoExample(state, vm)
                            3 -> ResultExample(state, vm)
                            4 -> SaveExample(state, vm)
                            5 -> CompareExample(state, vm)
                            6 -> ExportExample(state, vm)
                        }
                    }
                }
                Text(stringResource(R.string.guide_no_side_effects), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.guide_research), style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(vm::back, Modifier.weight(1f).heightIn(min = 48.dp).testTag("tourBack")) { Text(stringResource(R.string.guide_back)) }
                PrimaryAction(vm::next, Modifier.weight(1f).heightIn(min = 48.dp).testTag("tourNext")) {
                    Text(stringResource(if (state.step == tourSteps.lastIndex) R.string.guide_finish else R.string.guide_next))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Choices(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
}
@Composable private fun Choice(label: Int, selected: Boolean, tag: String, action: () -> Unit) {
    OutlinedButton(action, Modifier.heightIn(min = 48.dp).testTag(tag).semantics { this.selected = selected }) { Text(stringResource(label)) }
}
@Composable private fun TrayExample(state: GuideUiState, vm: GuideViewModel) {
    Choices {
        Choice(R.string.demo_dark, state.darkTray, "demoDark") { vm.darkTray(true) }
        Choice(R.string.demo_light, !state.darkTray, "demoLight") { vm.darkTray(false) }
    }
    val description = stringResource(R.string.demo_tray_description, stringResource(if (state.darkTray) R.string.demo_dark else R.string.demo_light))
    TrayDrawing(state.darkTray, false, false, description)
}
@Composable private fun StonesExample(state: GuideUiState, vm: GuideViewModel) {
    Choices {
        Choice(R.string.demo_separated, !state.touching, "demoSeparated") { vm.touching(false) }
        Choice(R.string.demo_touching, state.touching, "demoTouching") { vm.touching(true) }
    }
    val hint = stringResource(if (state.touching) R.string.demo_touching_hint else R.string.demo_separated_hint)
    TrayDrawing(state.darkTray, state.touching, false, stringResource(R.string.demo_stones_description, hint))
    Text(hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
@Composable private fun PhotoExample(state: GuideUiState, vm: GuideViewModel) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("demoCovered").toggleable(state.markerCovered, role = Role.Checkbox, onValueChange = vm::markerCovered), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Checkbox(state.markerCovered, null)
        Text(stringResource(R.string.demo_cover_marker))
    }
    val description = stringResource(if (state.markerCovered) R.string.demo_marker_hidden else R.string.demo_markers_visible)
    TrayDrawing(state.darkTray, false, state.markerCovered, description)
    Text(if (state.captureChecked && state.markerCovered) stringResource(R.string.demo_marker_rejected) else description,
        Modifier.testTag("demoCaptureGuidance").semantics { liveRegion = LiveRegionMode.Polite })
    PrimaryAction(vm::demoCapture, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("demoCapture")) { Text(stringResource(R.string.demo_capture)) }
}

/** Deliberately schematic squares, never machine-readable or suitable for printing. */
@Composable private fun TrayDrawing(dark: Boolean, touching: Boolean, covered: Boolean, description: String) {
    Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = description }) {
        val inset = size.width * .17f; val margin = 20f
        drawRect(Color.White)
        drawRect(if (dark) Color(0xFF343A40) else Color(0xFFE5DFC9), Offset(inset, margin), Size(size.width - inset * 2, size.height - margin * 2))
        val markerSize = size.width * .10f
        listOf(Offset(8f,8f),Offset(size.width-markerSize-8,8f),Offset(size.width-markerSize-8,size.height-markerSize-8),Offset(8f,size.height-markerSize-8)).forEachIndexed { index, point ->
            drawRect(if (covered && index == 0) Color(0xFFA76109) else Color.Black, point, Size(markerSize,markerSize))
            if (!(covered && index == 0)) drawRect(Color.White, point + Offset(markerSize*.3f,markerSize*.3f), Size(markerSize*.4f,markerSize*.4f))
        }
        val stone = if (dark) Color(0xFFE6D2AB) else Color(0xFF536474)
        listOf(Offset(.32f,.32f),Offset(if(touching) .39f else .60f,.34f),Offset(.44f,.68f),Offset(.68f,.68f)).forEach { p ->
            drawOval(stone, Offset(size.width*p.x-18, size.height*p.y-13), Size(36f,26f))
        }
    }
    Text(description, style = MaterialTheme.typography.bodySmall)
}

@Composable private fun ResultExample(state: GuideUiState, vm: GuideViewModel) {
    Choices {
        Choice(R.string.demo_table, state.resultTab == DemoResultTab.TABLE, "demoTable") { vm.resultTab(DemoResultTab.TABLE) }
        Choice(R.string.demo_chart, state.resultTab == DemoResultTab.CHART, "demoChart") { vm.resultTab(DemoResultTab.CHART) }
        Choice(R.string.demo_overlay, state.resultTab == DemoResultTab.OVERLAY, "demoOverlay") { vm.resultTab(DemoResultTab.OVERLAY) }
    }
    Text(stringResource(R.string.demo_distribution))
    when (state.resultTab) {
        DemoResultTab.TABLE -> DemoTable(DemoReports.a)
        DemoResultTab.CHART -> { DemoChart(listOf(DemoReports.a)); DemoTable(DemoReports.a) }
        DemoResultTab.OVERLAY -> DemoOverlay()
    }
}
@Composable private fun DemoTable(rows: List<DemoSieveRow>) {
    Column(Modifier.horizontalScroll(rememberScrollState()).testTag("demoSieveTable")) {
        Row { listOf(R.string.demo_sieve,R.string.demo_retained,R.string.demo_cumulative,R.string.demo_passing).forEach { Text(stringResource(it), Modifier.width(120.dp).padding(4.dp), style = MaterialTheme.typography.labelLarge) } }
        rows.forEach { row -> Row { listOf(row.aperture,row.retained.toString(),row.cumulative.toString(),row.passing.toString()).forEach { Text(it, Modifier.width(120.dp).padding(4.dp)) } } }
    }
}
@Composable private fun DemoChart(reports: List<List<DemoSieveRow>>) {
    val description = stringResource(R.string.demo_chart_description)
    val roles = LocalResearchUiColors.current
    val colors = listOf(roles.chartEstimate, roles.chartComparison)
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(170.dp).testTag("demoGradationChart").semantics { contentDescription = description }) {
        val pad=12f; val width=size.width-2*pad; val height=size.height-2*pad
        for (i in 0..4) { val y=pad+height*i/4; drawLine(grid,Offset(pad,y),Offset(pad+width,y),1f) }
        reports.forEachIndexed { index, rows ->
            val color=colors[index % colors.size]
            val points=rows.reversed().map { Offset(pad+((ln(it.aperture.toDouble())-ln(4.75))/(ln(19.0)-ln(4.75))*width).toFloat(),pad+height*(1-it.passing/100f)) }
            points.zipWithNext().forEach { (a,b) -> drawLine(color,a,b,3f) }; points.forEach { drawCircle(color,5f,it) }
        }
    }
    Text(stringResource(R.string.demo_chart_caption), style = MaterialTheme.typography.bodySmall)
}
@Composable private fun DemoOverlay() {
    val description=stringResource(R.string.demo_overlay_description)
    Canvas(Modifier.fillMaxWidth().height(160.dp).testTag("demoParticleOverlay").semantics { contentDescription=description }) {
        drawRect(Color(0xFF343A40))
        listOf(Offset(.2f,.3f),Offset(.5f,.3f),Offset(.7f,.7f),Offset(.3f,.7f),Offset(.98f,.4f)).forEachIndexed { index, p ->
            val top=Offset(size.width*p.x-22,size.height*p.y-16)
            drawOval(Color(0xFFB9A887),top,Size(44f,32f))
            drawOval(if(index==4) Color(0xFFFF8B8B) else Color(0xFF7CE099),top,Size(44f,32f),style=Stroke(4f))
        }
    }
    Text(description)
}
@Composable private fun SaveExample(state: GuideUiState, vm: GuideViewModel) {
    PrimaryAction(vm::demoSave, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("demoSave"), enabled = !state.demoSaved) { Text(stringResource(if(state.demoSaved) R.string.demo_saved else R.string.demo_save)) }
    if (state.demoSaved) OutlinedCard(Modifier.fillMaxWidth().testTag("demoHistoryCard")) {
        Column(Modifier.padding(12.dp)) {
            Text(stringResource(R.string.demo_history), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.demo_report_a))
            TextButton(vm::demoReopen, Modifier.heightIn(min = 48.dp).testTag("demoReopen")) { Text(stringResource(R.string.demo_reopen)) }
        }
    }
    if (state.demoReopened) {
        Text(stringResource(R.string.demo_reopened), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Text(stringResource(R.string.demo_distribution)); DemoTable(DemoReports.a)
    }
}
@Composable private fun CompareExample(state: GuideUiState, vm: GuideViewModel) {
    ExampleSelection(R.string.demo_report_a,state.selectA,"demoSelectA",vm::selectA)
    ExampleSelection(R.string.demo_report_b,state.selectB,"demoSelectB",vm::selectB)
    Text(stringResource(R.string.demo_compare_hint))
    PrimaryAction(vm::demoCompare, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("demoCompare"), enabled = state.selectA && state.selectB) { Text(stringResource(R.string.demo_compare)) }
    if (state.compared) {
        Text(stringResource(R.string.demo_compare_shown), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Text(stringResource(R.string.demo_difference)); Text(stringResource(R.string.demo_distribution))
        DemoChart(listOf(DemoReports.a,DemoReports.b))
        Text(stringResource(R.string.demo_report_a)); DemoTable(DemoReports.a)
        Text(stringResource(R.string.demo_report_b)); DemoTable(DemoReports.b)
    }
}
@Composable private fun ExampleSelection(label: Int, checked: Boolean, tag: String, select: (Boolean) -> Unit) {
    OutlinedCard(onClick = { select(!checked) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag).semantics { role=Role.Checkbox; this.selected=checked }) {
        Row(Modifier.padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(checked,null); Text(stringResource(label))
        }
    }
}
@Composable private fun ExportExample(state: GuideUiState, vm: GuideViewModel) {
    val labels=listOf(R.string.demo_csv,R.string.demo_pdf,R.string.demo_json,R.string.demo_zip)
    val hints=listOf(R.string.demo_csv_hint,R.string.demo_pdf_hint,R.string.demo_json_hint,R.string.demo_zip_hint)
    val previews=listOf(R.string.demo_csv_preview,R.string.demo_pdf_preview,R.string.demo_json_preview,R.string.demo_zip_preview)
    Choices { DemoExport.entries.forEach { format -> Choice(labels[format.ordinal],state.export==format,"demoExport${format.name}") { vm.demoExport(format) } } }
    state.export?.let { format ->
        Text(stringResource(R.string.demo_preview,stringResource(labels[format.ordinal])), Modifier.testTag("demoExportPreview").semantics { liveRegion=LiveRegionMode.Polite }, style=MaterialTheme.typography.titleMedium)
        Text(stringResource(hints[format.ordinal]))
        Text(stringResource(previews[format.ordinal]), Modifier.testTag("demoExportBody"))
    }
}
