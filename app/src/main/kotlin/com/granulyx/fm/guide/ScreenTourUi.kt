@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.granulyx.fm.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.granulyx.fm.ui.*
import com.granulyx.fm.R
import com.granulyx.fm.data.ScreenTourKind
import kotlin.math.roundToInt

data class TourAnchor(
    val bounds: Rect,
    val enabled: Boolean,
    val info: String?,
    val requester: BringIntoViewRequester,
    val scroll: ScrollState?
)
val LocalQuickReferenceGuide = staticCompositionLocalOf { false }

class TourAnchorRegistry {
    val anchors = mutableStateMapOf<ScreenTourTarget, TourAnchor>()
    var viewport by mutableStateOf(Rect.Zero)
}
data class ScreenTourEnvironment(
    val state: ScreenTourUiState = ScreenTourUiState(),
    val controller: ScreenTourViewModel? = null,
    val registry: TourAnchorRegistry? = null,
    val visible: Boolean = false,
    val reducedMotion: Boolean = false
) {
    val open: Boolean get() = state.phase != null
    fun allows(target: ScreenTourTarget): Boolean = !open || (visible && state.current?.target == target)
}
val LocalScreenTour = staticCompositionLocalOf { ScreenTourEnvironment() }
val LocalTourScroll = staticCompositionLocalOf<ScrollState?> { null }

fun Modifier.tourBackground(environment: ScreenTourEnvironment): Modifier =
    if (environment.open) semantics { invisibleToUser() } else this

/** Registers the real control, not a duplicate illustration or hit-target proxy. */
@Composable fun TourTarget(
    target: ScreenTourTarget,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    info: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val environment = LocalScreenTour.current
    val registry = environment.registry
    val requester = remember { BringIntoViewRequester() }
    val scroll = LocalTourScroll.current
    val latestEnabled by rememberUpdatedState(enabled)
    val latestInfo by rememberUpdatedState(info)
    DisposableEffect(registry, target) { onDispose { registry?.anchors?.remove(target) } }
    // Coordinates are measured in the same window as the shield and never persisted.
    Box(modifier.fillMaxWidth().bringIntoViewRequester(requester)
        .testTag("screenTourTarget_${target.name}")
        .then(if (environment.open && !environment.allows(target)) Modifier.semantics { invisibleToUser() } else Modifier)
        .onGloballyPositioned { coordinates ->
            val position = coordinates.positionInWindow()
            registry?.anchors?.set(target, TourAnchor(Rect(position, Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat())), latestEnabled, latestInfo, requester, scroll))
        }, content = content)
    // Status can change without another layout (permission, marker checks, saved tray).
    SideEffect {
        registry?.anchors?.get(target)?.let { anchor ->
            val updated = anchor.copy(enabled = enabled, info = info)
            if (updated != anchor) registry.anchors[target] = updated
        }
    }
}

@Composable fun ScreenTourEntry(phase: ScreenTourPhase) {
    val environment = LocalScreenTour.current
    val controller = environment.controller ?: return
    if (environment.open) return
    val settings = phase == ScreenTourPhase.SETTINGS
    val offer = if (settings) environment.state.settingsOffer else environment.state.captureOffer && phase == ScreenTourPhase.SETUP
    OutlinedButton({ controller.start(phase) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .testTag(if (settings) "settingsScreenGuide" else "captureScreenGuide")) {
        Text(stringResource(if (settings) R.string.st_settings_guide else R.string.st_capture_guide))
    }
    if (offer) OutlinedCard(Modifier.fillMaxWidth().testTag(if (settings) "settingsTourOffer" else "captureTourOffer")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(if (settings) R.string.st_offer_settings else R.string.st_offer_capture), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.st_offer_body), style = MaterialTheme.typography.bodyMedium)
            Row {
                TextButton({ controller.start(phase) }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("screenOfferStart")) { Text(stringResource(R.string.st_start)) }
                TextButton({ controller.skipOffer(phase.kind) }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("screenOfferSkip")) { Text(stringResource(R.string.st_skip)) }
            }
        }
    }
    if (environment.state.preferenceFailed) Text(stringResource(R.string.st_preference_failed), style = MaterialTheme.typography.bodyMedium)
}

/** Four input shields leave only the original target exposed to native/Compose input. */
@Composable fun ScreenTourShield(modifier: Modifier = Modifier) {
    val environment = LocalScreenTour.current
    if (!environment.visible) return
    val registry = environment.registry ?: return
    val target = environment.state.current?.target ?: return
    val anchor = registry.anchors[target]
    val viewport = registry.viewport
    LaunchedEffect(target, anchor?.requester, viewport.size) {
        // Starting a guide removes its invitation and reserves panel space. Wait
        // for that layout before using bounds from the previous, taller screen.
        withFrameNanos { }
        val current = registry.anchors[target]
        if (current != null) {
            if (environment.reducedMotion && current.scroll != null) {
                val delta = current.bounds.top - registry.viewport.top
                current.scroll.scrollTo((current.scroll.value + delta).roundToInt().coerceIn(0, current.scroll.maxValue))
            } else current.requester.bringIntoView()
        }
    }
    val density = LocalDensity.current
    val outline = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier) {
        val width = with(density) { maxWidth.toPx() }
        val height = with(density) { maxHeight.toPx() }
        val visible = anchor?.bounds?.intersect(viewport)?.takeUnless { it.isEmpty }
        val hole = visible?.translate(Offset(-viewport.left, -viewport.top))
        val regions = if (hole == null) listOf(Rect(0f, 0f, width, height)) else listOf(
            Rect(0f, 0f, width, hole.top), Rect(0f, hole.bottom, width, height),
            Rect(0f, hole.top, hole.left, hole.bottom), Rect(hole.right, hole.top, width, hole.bottom)
        ).filterNot { it.isEmpty }
        Canvas(Modifier.matchParentSize().testTag("screenTourShield")) {
            regions.forEach { drawRect(Color.Black.copy(alpha = .32f), it.topLeft, it.size) }
            hole?.let { drawRoundRect(outline, it.topLeft, it.size, androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), style = Stroke(3.dp.toPx())) }
        }
        regions.forEach { rectangle ->
            Box(Modifier.absoluteOffset(with(density) { rectangle.left.toDp() }, with(density) { rectangle.top.toDp() })
                .requiredSize(with(density) { rectangle.width.toDp() }, with(density) { rectangle.height.toDp() })
                .pointerInput(target) { awaitPointerEventScope { while (true) { awaitPointerEvent().changes.forEach { it.consume() } } } }
                .semantics { invisibleToUser() })
        }
    }
}

@Composable fun ScreenTourCoach(modifier: Modifier = Modifier) {
    val environment = LocalScreenTour.current
    val step = environment.state.current ?: return
    val controller = environment.controller ?: return
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val phaseLabel = stringResource(when (environment.state.phase) {
        ScreenTourPhase.SETTINGS -> R.string.st_phase_settings
        ScreenTourPhase.SETUP -> R.string.st_phase_setup
        else -> R.string.st_phase_camera
    })
    val stepLabel = stringResource(R.string.st_step, phaseLabel, environment.state.step + 1, environment.state.count)
    val anchor = environment.registry?.anchors?.get(step.target)
    Surface(modifier.fillMaxWidth().testTag("screenTourCoach").semantics { paneTitle = phaseLabel },
        color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            key(step.id) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stepLabel, Modifier.testTag("screenTourStep").semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(step.title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.st_real_controls), style = MaterialTheme.typography.bodySmall)
                    val quickBody = if(LocalQuickReferenceGuide.current) when(step.target) {
                        ScreenTourTarget.TRAY_BACKGROUND -> R.string.quick_guide_background
                        ScreenTourTarget.EXPORT_TRAY -> R.string.quick_guide_export
                        ScreenTourTarget.PRINT_VERIFICATION -> R.string.quick_guide_verify
                        ScreenTourTarget.TRAY_STATUS -> R.string.quick_guide_status
                        ScreenTourTarget.PLACEMENT -> R.string.quick_guide_placement
                        ScreenTourTarget.CAMERA_PREVIEW -> if(step.id == "frame") R.string.quick_guide_frame else step.body
                        ScreenTourTarget.CAPTURE_BUTTON -> R.string.quick_guide_capture
                        else -> step.body
                    } else step.body
                    Text(stringResource(quickBody), Modifier.testTag("screenTourBody"), style = MaterialTheme.typography.bodyMedium)
                    anchor?.info?.let { Text(it, Modifier.testTag("screenTourInfo"), style = MaterialTheme.typography.bodyMedium) }
                    if (anchor == null) Text(stringResource(R.string.st_target_missing), style = MaterialTheme.typography.bodyMedium)
                    else if (!anchor.enabled) Text(stringResource(R.string.st_target_disabled), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(Modifier.fillMaxWidth()) {
                TextButton({ focus.clearFocus(); keyboard?.hide(); controller.back() }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("screenTourBack"), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) { Text(stringResource(R.string.st_back)) }
                TextButton({ focus.clearFocus(); keyboard?.hide(); controller.close() }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("screenTourSkip"), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) { Text(stringResource(R.string.st_skip)) }
                PrimaryAction({ focus.clearFocus(); keyboard?.hide(); controller.next() }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("screenTourNext"), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                    Text(stringResource(if (environment.state.step == environment.state.count - 1) R.string.st_finish else R.string.st_next))
                }
            }
        }
    }
}
