package com.granulyx.fm

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import com.granulyx.fm.ui.*
import kotlinx.coroutines.launch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.granulyx.fm.cv.ReferenceImage
import com.granulyx.fm.domain.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

@Composable private fun ZoomImage(path: String, description: String, width: Int, height: Int, selected: List<Point2> = emptyList(), originalPhoto: Boolean = false, tap: ((Point2) -> Unit)? = null) {
    val loading by rememberDisplayImage(path, originalPhoto)
    var zoom by rememberSaveable(path) { mutableFloatStateOf(1f) }
    var pan by rememberSaveable(path, stateSaver = Saver<Offset, List<Float>>(save = { listOf(it.x, it.y) }, restore = { Offset(it[0], it[1]) })) { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val image = (loading as? DisplayImageState.Ready)?.bitmap
    if (image == null) {
        Box(Modifier.fillMaxWidth().height(320.dp).testTag("inspectorImageState")) {
            Text(stringResource(if (loading == DisplayImageState.Loading) R.string.ui_image_loading else R.string.ui_image_unavailable))
        }
        return
    }
    val displayWidth = if(originalPhoto) image.width else width; val displayHeight = if(originalPhoto) image.height else height
    val fit = if(viewport.width == 0 || viewport.height == 0) 1f else min(viewport.width.toFloat()/displayWidth,viewport.height.toFloat()/displayHeight)
    val offset = Offset((viewport.width-displayWidth*fit*zoom)/2,(viewport.height-displayHeight*fit*zoom)/2) + pan
    Canvas(Modifier.fillMaxWidth().height(320.dp).testTag("inspectorImage").onSizeChanged { viewport = it }
        .pointerInput(path,viewport) { detectTransformGestures { _, movement, factor, _ ->
            zoom = (zoom*factor).coerceIn(1f,6f)
            val maxX = ((displayWidth*fit*zoom-viewport.width)/2).coerceAtLeast(0f); val maxY = ((displayHeight*fit*zoom-viewport.height)/2).coerceAtLeast(0f)
            pan = Offset((pan.x+movement.x).coerceIn(-maxX,maxX),(pan.y+movement.y).coerceIn(-maxY,maxY))
        } }
        .pointerInput(path,zoom,pan,viewport) { detectTapGestures { p -> tap?.invoke(Point2(((p.x-offset.x)/(fit*zoom)).toDouble(),((p.y-offset.y)/(fit*zoom)).toDouble())) } }
        .semantics { contentDescription = description }) {
            clipRect { withTransform({ translate(offset.x,offset.y); scale(fit*zoom,fit*zoom,Offset.Zero) }) {
                drawImage(image.asImageBitmap(),dstSize = IntSize(displayWidth,displayHeight))
                if(selected.isNotEmpty()) { val contour = Path().apply { moveTo(selected[0].x.toFloat(),selected[0].y.toFloat()); selected.drop(1).forEach { lineTo(it.x.toFloat(),it.y.toFloat()) }; close() }; drawPath(contour,Color(0xffffce80),style = Stroke(4.dp.toPx()/(fit*zoom))) }
            } }
        }
    Row { TextButton({ zoom = (zoom+1).coerceAtMost(6f) }) { Text("Zoom in") }; TextButton({ zoom = 1f; pan = Offset.Zero }) { Text("Reset view") } }
}
@Composable internal fun ParticleInspector(report: AnalysisResult, vm: GranulyxViewModel, modifier: Modifier = Modifier) {
    var original by rememberSaveable(report.id) { mutableStateOf(false) }
    var selected by rememberSaveable(report.id) { mutableStateOf<String?>(null) }
    val accepted = remember(report.particles) { report.particles.associateBy { "accepted:${it.id}" } }
    val excluded = remember(report.exclusions) { report.exclusions.associateBy { "excluded:${it.id}" } }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val reduced = LocalReduceMotion.current
    fun select(id: String) {
        original = false; selected = id
        scope.launch { if (reduced) list.scrollToItem(0) else list.animateScrollToItem(0) }
    }
    LazyColumn(modifier.fillMaxSize().testTag("particleList"), state = list, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "inspector") { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Particle overlay", style = MaterialTheme.typography.titleLarge)
            Text("Numbered green outlines: accepted. Red outlines: excluded. Coordinates refer to the rectified sample area.")
    Row { FilterChip(!original,{ original = false },label = { Text("Overlay") }); Spacer(Modifier.width(8.dp)); FilterChip(original,{ original = true },label = { Text("Original") }) }
    val particle = accepted[selected]; val exclusion = excluded[selected]
    if(original) {
        Text("Original acquisition image. Tap selection is available in the rectified overlay.")
        // Image dimensions and contours never share a coordinate system here.
        ZoomImage(vm.imageFile(report,"original.jpg").path,"Original specimen photograph",report.capture.nativeWidth,report.capture.nativeHeight,originalPhoto = true)
    } else ZoomImage(vm.imageFile(report,"overlay.jpg").path,"Rectified particle overlay. Use the particle list below for accessible selection.",report.calibration.roiWidth,report.calibration.roiHeight,particle?.contourRoiPx ?: exclusion?.contourRoiPx ?: emptyList()) { point ->
        selected = report.particles.firstOrNull { ParticleSelection.contains(point,it.contourRoiPx) }?.let { "accepted:${it.id}" } ?: report.exclusions.firstOrNull { ParticleSelection.contains(point,it.contourRoiPx) }?.let { "excluded:${it.id}" }
    }
    particle?.let { p ->
        Text("Particle ${p.id} · accepted",style = MaterialTheme.typography.titleMedium)
        Text("Minimum Feret / sieve-size proxy ${number(p.feretMinMm)} mm · maximum ${number(p.feretMaxMm)} mm")
        Text("Axes ${number(p.majorAxisMm)} × ${number(p.minorAxisMm)} mm · area ${number(p.areaMm2)} mm²")
        Text(if(report.distribution.method == MassMethod.GEOMETRIC) "Geometric mass ${number(GeometricMassEstimator(report.assumptions).estimateMassKg(p),7)} kg" else "Per-particle regressed mass is unavailable. Aggregate predictions are not assigned to stones.")
        Text("Solidity ${number(p.solidity)} · circularity ${number(p.circularity)}")
    }
    exclusion?.let { Text("Excluded contour ${it.id}: ${it.reason}. Physical dimensions and mass are not inferred.") }
    Text("Particle list",style = MaterialTheme.typography.titleMedium)
            if (report.exclusions.isEmpty()) Text("No contours were excluded.")
        } }
        items(report.particles, key = { "accepted:${it.id}" }) { p ->
            TextButton({ select("accepted:${p.id}") }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("particle_${p.id}")) { Text("Particle ${p.id} · ${number(p.feretMinMm)} mm") }
        }
        items(report.exclusions, key = { "excluded:${it.id}" }) { p ->
            TextButton({ select("excluded:${p.id}") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Excluded ${p.id} · ${p.reason}") }
        }
    }
}
@Composable internal fun ReferencePointPicker(reference: ReferenceImage, vm: GranulyxViewModel) {
    var points by remember(reference.originalPath) { mutableStateOf(emptyList<Point2>()) }; var known by rememberSaveable(reference.originalPath) { mutableStateOf("") }
    Text("Tap the two endpoints of the ruler-measured flat reference. Keep it in the tray plane.")
    ZoomImage(reference.rectifiedPath,"Rectified reference photograph; select two endpoints",reference.calibration.roiWidth,reference.calibration.roiHeight,points) { p ->
        if(p.x in 0.0..reference.calibration.roiWidth.toDouble() && p.y in 0.0..reference.calibration.roiHeight.toDouble()) points = if(points.size >= 2) listOf(p) else points+p
    }
    Text("${points.size}/2 endpoints selected")
    if(points.size == 2) Text("Image length ${number(com.granulyx.fm.cv.ReferenceMeasurement.length(reference.calibration,points[0],points[1]))} mm")
    OutlinedTextField(known,{ known = it },label = { Text("Ruler-measured reference length (mm)") },modifier = Modifier.fillMaxWidth())
    com.granulyx.fm.ui.PrimaryAction({ vm.saveReference(known,points) },enabled = points.size == 2 && known.isNotBlank()) { Text("Save independent reference evidence") }
}
