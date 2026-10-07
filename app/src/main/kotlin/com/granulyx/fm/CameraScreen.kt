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
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.granulyx.fm.cv.LiveQualityAnalyzer
import java.util.concurrent.Executors

@Composable fun CaptureScreen(state: AppState, vm: GranulyxViewModel) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    var permitted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitted = it }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) permitted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Capture ${state.sampleId}", style = MaterialTheme.typography.headlineSmall)
        Text("Keep all four markers visible, stones separated inside the ROI, and phone parallel to the flat tray. Tap the specimen to focus.")
        if (!permitted) {
            Text("Camera permission is required to photograph a specimen.")
            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }) { Text("Open permission settings") }
        } else CameraCapture(state, vm, Modifier.weight(1f))
    }
}

@androidx.annotation.OptIn(markerClass = [ExperimentalCamera2Interop::class])
@Composable private fun CameraCapture(state: AppState, vm: GranulyxViewModel, modifier: Modifier) {
    val context = LocalContext.current; val lifecycle = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var guidance by remember { mutableStateOf("Opening camera…") }
    var markers by remember { mutableStateOf(false) }
    var cameraId by remember { mutableStateOf("back") }
    DisposableEffect(lifecycle, previewView) {
        val executor = Executors.newSingleThreadExecutor(); val main = ContextCompat.getMainExecutor(context)
        val future = ProcessCameraProvider.getInstance(context)
        var disposed = false; var provider: ProcessCameraProvider? = null
        var preview: Preview? = null; var capture: ImageCapture? = null; var analysis: ImageAnalysis? = null
        future.addListener({
            if (!disposed) try {
                val p = future.get(); provider = p
                preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY).build()).build()
                var previous = 0L
                val checker = LiveQualityAnalyzer()
                analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build().also { useCase ->
                    useCase.setAnalyzer(executor) { frame ->
                        try {
                            val now = System.currentTimeMillis()
                            if (now - previous > 800) {
                                previous = now
                                val plane = frame.planes[0]; val bytes = ByteArray(frame.width * frame.height); val buffer = plane.buffer
                                for (y in 0 until frame.height) for (x in 0 until frame.width) bytes[y * frame.width + x] = buffer.get(y * plane.rowStride + x * plane.pixelStride)
                                val result = checker.analyze(bytes, frame.width, frame.height)
                                main.execute { if (!disposed) { guidance = result.message; markers = result.allMarkers } }
                            }
                        } catch (e: Exception) { main.execute { if (!disposed) { guidance = "Preview check failed: ${e.message}"; markers = false } } }
                        finally { frame.close() }
                    }
                }
                val camera = p.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview!!, capture!!, analysis!!)
                cameraId = Camera2CameraInfo.from(camera.cameraInfo).cameraId
                previewView.setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_UP) {
                        val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                        camera.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
                        previewView.performClick()
                    }
                    true
                }
                imageCapture = capture
            } catch (e: Exception) { guidance = "Camera unavailable: ${e.message}. Return Home and reopen the camera." }
        }, main)
        onDispose { disposed = true; imageCapture = null; analysis?.clearAnalyzer(); listOfNotNull(preview, capture, analysis).forEach { provider?.unbind(it) }; executor.shutdown() }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().weight(1f))
        Text(guidance)
        Text("Full-resolution calibration, overlap, focus and coverage checks run after capture.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = {
            val capture = imageCapture ?: return@Button
            capture.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
            val output = vm.beginCapture(cameraId) ?: return@Button
            capture.takePicture(ImageCapture.OutputFileOptions.Builder(output).build(), ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) { vm.captured(output.parentFile!!.name) }
                override fun onError(exception: ImageCaptureException) { vm.captureFailed(output.parentFile!!.name,"Capture failed: ${exception.message}") }
            })
        }, enabled = imageCapture != null && markers && !state.busy, modifier = Modifier.fillMaxWidth()) { Text(if (state.busy) "Capturing…" else "Capture and analyze") }
    }
}
