package com.granulyx.fm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.resolutionselector.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.camera.view.transform.CoordinateTransform
import androidx.camera.view.transform.ImageProxyTransformFactory
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.granulyx.fm.ui.*
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.granulyx.fm.cv.LiveQualityAnalyzer
import com.granulyx.fm.cv.LiveGuidance
import com.granulyx.fm.model.Point2
import androidx.compose.ui.graphics.Path
import kotlinx.coroutines.delay
import com.granulyx.fm.guide.*
import java.util.concurrent.Executors

@Composable fun CaptureScreen(state: AppState, vm: GranulyxViewModel, referenceMode: Boolean = false) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val tour = LocalScreenTour.current
    var permitted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permitted = it; tour.controller?.resumeExternal()
    }
    val permissionSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        permitted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        tour.controller?.resumeExternal()
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) permitted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
    val compact = maxHeight < 500.dp || LocalDensity.current.fontScale > 1.5f
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!tour.open && !compact) {
            Text(if(referenceMode) "Photograph a flat reference" else if(state.captureProtocol == com.granulyx.fm.model.CaptureProtocol.QUICK_REFERENCE) stringResource(R.string.quick_camera_title) else "Frame the tray", style = MaterialTheme.typography.titleLarge)
            Text(if(referenceMode) "Lay a ruler-measured flat object in the sample area. Include all four markers." else if(state.captureProtocol == com.granulyx.fm.model.CaptureProtocol.QUICK_REFERENCE) stringResource(R.string.quick_guide_frame) else "Show all four markers. Keep stones apart inside the sample area. Tap to focus.", style = MaterialTheme.typography.bodyMedium)
        }
        if (!state.busy && !referenceMode) ScreenTourEntry(ScreenTourPhase.CAMERA)
        if (!permitted) {
            TourTarget(ScreenTourTarget.CAMERA_ACCESS) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Camera permission is required to photograph a specimen.")
                    PrimaryAction(onClick = { tour.controller?.pauseExternal(); permission.launch(Manifest.permission.CAMERA) },
                        enabled = tour.allows(ScreenTourTarget.CAMERA_ACCESS), modifier = Modifier.testTag("allowCamera")) { Text("Allow camera") }
                    TextButton(onClick = {
                        tour.controller?.pauseExternal()
                        permissionSettings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                    }, enabled = tour.allows(ScreenTourTarget.CAMERA_ACCESS)) { Text("Open permission settings") }
                }
            }
        } else {
            TourTarget(ScreenTourTarget.CAMERA_ACCESS) { Text(stringResource(R.string.st_access_ready)) }
            CameraCapture(state, vm, Modifier.weight(1f), referenceMode)
        }
    }
    }
}

@androidx.annotation.OptIn(markerClass = [ExperimentalCamera2Interop::class, androidx.camera.view.TransformExperimental::class])
@Composable private fun CameraCapture(state: AppState, vm: GranulyxViewModel, modifier: Modifier, referenceMode: Boolean) {
    val context = LocalContext.current; val lifecycle = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var guidance by remember { mutableStateOf("Opening camera…") }
    var markers by remember { mutableStateOf(false) }
    var cameraId by remember { mutableStateOf("back") }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusAt by remember { mutableStateOf<((Float, Float) -> Unit)?>(null) }
    var evidence by remember { mutableStateOf<LiveGuidance?>(null) }
    var markerPaths by remember { mutableStateOf<List<Pair<Int,List<Point2>>>>(emptyList()) }
    var exposureRange by remember { mutableStateOf<IntRange?>(null) }
    var exposureIndex by remember { mutableIntStateOf(0) }
    var expose by remember { mutableStateOf<((Int) -> Unit)?>(null) }
    LaunchedEffect(Unit) { while(true) { delay(500); if(evidence?.let { System.currentTimeMillis() - it.timestampMs > 2000 } == true) { evidence = null; markerPaths = emptyList(); markers = false; guidance = "Preview evidence is stale. Hold the tray in view." } } }
    val tour = LocalScreenTour.current
    val previewAllowed by rememberUpdatedState(tour.allows(ScreenTourTarget.CAMERA_PREVIEW))
    LaunchedEffect(focusPoint) { if (focusPoint != null) { kotlinx.coroutines.delay(1200); focusPoint = null } }
    DisposableEffect(lifecycle, previewView) {
        val executor = Executors.newSingleThreadExecutor(); val main = ContextCompat.getMainExecutor(context)
        val future = ProcessCameraProvider.getInstance(context)
        var disposed = false; var provider: ProcessCameraProvider? = null
        var preview: Preview? = null; var capture: ImageCapture? = null; var analysis: ImageAnalysis? = null
        future.addListener({
            previewView.doOnLayout {
            if (!disposed) try {
                val p = future.get(); provider = p
                preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY).build()).build()
                var previous = 0L
        val checker = LiveQualityAnalyzer()
        val expectedIds=if(!referenceMode && state.captureProtocol == com.granulyx.fm.model.CaptureProtocol.QUICK_REFERENCE) listOf(10,11) else listOf(0,1,2,3)
                analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build().also { useCase ->
                    useCase.setAnalyzer(executor) { frame ->
                        try {
                            val now = System.currentTimeMillis()
                            if (now - previous > 800) {
                                previous = now
                                val crop = frame.cropRect
                                val plane = frame.planes[0]; val bytes = ByteArray(crop.width() * crop.height()); val buffer = plane.buffer
                                for (y in 0 until crop.height()) for (x in 0 until crop.width()) bytes[y * crop.width() + x] = buffer.get((y + crop.top) * plane.rowStride + (x + crop.left) * plane.pixelStride)
                                val result = checker.analyze(bytes, crop.width(), crop.height(),expectedIds)
                                // OpenCV observes the cropped, unrotated buffer. PreviewView supplies
                                // the destination rotation/scale, so do not rotate the source twice.
                                val transform = ImageProxyTransformFactory().apply { isUsingCropRect = true; isUsingRotationDegrees = false }.getOutputTransform(frame)
                                main.execute { if (!disposed) {
                                    guidance = result.message; markers = result.allMarkers; evidence = result
                                    markerPaths = previewView.outputTransform?.let { output ->
                                        val mapping = CoordinateTransform(transform,output)
                                        result.observations.map { observation -> val points = observation.corners.flatMap { listOf(it.x.toFloat(),it.y.toFloat()) }.toFloatArray(); mapping.mapPoints(points); observation.id to points.toList().chunked(2).map { Point2(it[0].toDouble(),it[1].toDouble()) } }
                                    } ?: emptyList()
                                } }
                            }
                        } catch (e: Exception) { main.execute { if (!disposed) { guidance = "Preview check failed: ${e.message}"; markers = false; evidence = null; markerPaths = emptyList() } } }
                        finally { frame.close() }
                    }
                }
                val group = UseCaseGroup.Builder().addUseCase(preview!!).addUseCase(capture!!).addUseCase(analysis!!)
                group.setViewPort(requireNotNull(previewView.viewPort) { "Preview layout is not ready" })
                val camera = p.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, group.build())
                val exposure = camera.cameraInfo.exposureState
                if(exposure.isExposureCompensationSupported && exposure.exposureCompensationRange.lower < exposure.exposureCompensationRange.upper) {
                    exposureRange = exposure.exposureCompensationRange.lower..exposure.exposureCompensationRange.upper
                    expose = { index -> camera.cameraControl.setExposureCompensationIndex(index).addListener({ if(!disposed) exposureIndex = camera.cameraInfo.exposureState.exposureCompensationIndex }, main) }
                }
                cameraId = Camera2CameraInfo.from(camera.cameraInfo).cameraId
                focusAt = { x, y ->
                    val point = previewView.meteringPointFactory.createPoint(x, y)
                    camera.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
                    focusPoint = Offset(x, y)
                }
                previewView.setOnTouchListener { _, event ->
                    if (previewAllowed && event.action == MotionEvent.ACTION_UP) {
                        focusAt?.invoke(event.x, event.y)
                        previewView.performClick()
                    }
                    true
                }
                imageCapture = capture
            } catch (e: Exception) { guidance = "Camera unavailable: ${e.message}. Return Home and reopen the camera." }
            }
        }, main)
        onDispose { disposed = true; imageCapture = null; focusAt = null; expose = null; exposureRange = null; previewView.setOnTouchListener(null); analysis?.clearAnalyzer(); listOfNotNull(preview, capture, analysis).forEach { provider?.unbind(it) }; executor.shutdown() }
    }
    val previewDescription = stringResource(R.string.st_preview_description)
    val focusLabel = stringResource(R.string.st_focus_action)
    val focusRequested = stringResource(R.string.st_focus_requested)
    val captureEnabled = imageCapture != null && markers && !state.busy
    AdaptiveGuideLayout(true, modifier, screen = {
        TourTarget(ScreenTourTarget.CAMERA_PREVIEW, Modifier.fillMaxSize(), enabled = imageCapture != null) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize().testTag("cameraPreview").semantics {
                    contentDescription = previewDescription
                    if (previewAllowed && focusAt != null) onClick(focusLabel) { focusAt?.invoke(previewView.width / 2f, previewView.height / 2f); true }
                })
                Canvas(Modifier.fillMaxSize().then(if (focusPoint != null) Modifier.testTag("focusFeedback").semantics { contentDescription = focusRequested } else Modifier)) {
                    markerPaths.forEach { (id, corners) ->
                        if(corners.size == 4) { val path = Path().apply { moveTo(corners[0].x.toFloat(),corners[0].y.toFloat()); corners.drop(1).forEach { lineTo(it.x.toFloat(),it.y.toFloat()) }; close() }; drawPath(path, if(id in 0..3) Color(0xff80dcb0) else Color(0xffffce80), style = Stroke(3.dp.toPx())) }
                    }
                    focusPoint?.let { drawCircle(Color.White, 24.dp.toPx(), it, style = Stroke(2.dp.toPx())) }
                }
            }
        }
    }, coach = {
    Column(Modifier.fillMaxSize().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TourTarget(ScreenTourTarget.LIVE_GUIDANCE, Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(guidance, Modifier.testTag("liveGuidance").semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
                evidence?.let { e -> Text("Markers ${e.observations.filter { it.id in (if(state.captureProtocol == com.granulyx.fm.model.CaptureProtocol.QUICK_REFERENCE && !referenceMode) listOf(10,11) else listOf(0,1,2,3)) }.map { it.id }.distinct().size}/${if(state.captureProtocol == com.granulyx.fm.model.CaptureProtocol.QUICK_REFERENCE && !referenceMode) 2 else 4} · Preview focus ${if(e.focusReady) "ready" else "check"} · Light ${if(e.exposureReady) "ready" else "check"}") }
                if(!tour.open) exposureRange?.let { range -> Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Exposure", Modifier.padding(end = 8.dp)); Slider(exposureIndex.toFloat(), { expose?.invoke(it.toInt()) }, valueRange = range.first.toFloat()..range.last.toFloat(), steps = (range.last-range.first-1).coerceAtLeast(0), modifier = Modifier.weight(1f).semantics { contentDescription = "Camera exposure compensation" }); TextButton({ expose?.invoke(0) }) { Text("Reset") }
                } }
                Text("Full-resolution calibration, overlap, focus and coverage checks run after capture.", style = MaterialTheme.typography.bodySmall)
            }
        }
        TourTarget(ScreenTourTarget.CAPTURE_BUTTON, enabled = captureEnabled, info = if (!captureEnabled) stringResource(R.string.st_capture_blocked) else null) {
        PrimaryAction(onClick = {
            val capture = imageCapture ?: return@PrimaryAction
            tour.controller?.close()
            capture.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
            val onPrepared: (java.io.File) -> Unit = { output ->
            capture.takePicture(ImageCapture.OutputFileOptions.Builder(output).build(), ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) { if(referenceMode) vm.referenceCaptured(output,cameraId) else vm.captured(output.parentFile!!.name) }
                override fun onError(exception: ImageCaptureException) { if(referenceMode) vm.referenceFailed(output,"Reference capture failed: ${exception.message}") else vm.captureFailed(output.parentFile!!.name,"Capture failed: ${exception.message}") }
            })
            }
            if(referenceMode) vm.prepareReference(cameraId,onPrepared) else vm.prepareImageCapture(cameraId,onPrepared)
        }, enabled = captureEnabled && tour.allows(ScreenTourTarget.CAPTURE_BUTTON), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("captureAnalyze")) { Text(if (state.busy) "Capturing…" else if(referenceMode) "Capture reference" else if(state.captureProtocol == com.granulyx.fm.model.CaptureProtocol.QUICK_REFERENCE) stringResource(R.string.quick_capture_review) else "Capture and analyze") }
        }
    }
    })
}
