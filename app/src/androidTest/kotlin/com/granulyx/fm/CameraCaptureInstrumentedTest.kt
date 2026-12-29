package com.granulyx.fm

import android.Manifest
import android.graphics.BitmapFactory
import androidx.camera.core.*
import androidx.camera.core.resolutionselector.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.ContextCompat
import androidx.test.rule.GrantPermissionRule
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class CameraCaptureInstrumentedTest {
    @get:Rule val permission = GrantPermissionRule.grant(Manifest.permission.CAMERA)
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun realCameraSavesReadableNativeJpegAndRebindsAfterRecreation() {
        Assume.assumeFalse("This fixture requires a physical high-resolution camera; emulator preview/focus are covered separately", android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
        var provider = ProcessCameraProvider.getInstance(compose.activity).get(20,TimeUnit.SECONDS)
        repeat(2) { iteration ->
            val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY).build()).build()
            val output = File(compose.activity.cacheDir,"camera-native-fixture-$iteration.jpg")
            val completed = CountDownLatch(1)
            var failure: Exception? = null
            try {
                val camera = compose.runOnIdle {
                    provider.bindToLifecycle(compose.activity,CameraSelector.DEFAULT_BACK_CAMERA,capture)
                }
                compose.waitUntil(15_000) {
                    camera.cameraInfo.cameraState.value?.type == CameraState.Type.OPEN
                }
                compose.runOnUiThread {
                    capture.takePicture(ImageCapture.OutputFileOptions.Builder(output).build(),ContextCompat.getMainExecutor(compose.activity),object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(result: ImageCapture.OutputFileResults) { completed.countDown() }
                        override fun onError(error: ImageCaptureException) { failure=error; completed.countDown() }
                    })
                }
                assertTrue("Native capture timed out",completed.await(30,TimeUnit.SECONDS))
                assertNull(failure)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds=true }
                BitmapFactory.decodeFile(output.path,bounds)
                assertTrue("ImageCapture did not save a native JPEG",bounds.outWidth>=1000 && bounds.outHeight>=1000)
            } finally { compose.runOnUiThread { provider.unbind(capture) }; output.delete() }
            if(iteration==0) {
                compose.activityRule.scenario.recreate()
                provider=ProcessCameraProvider.getInstance(compose.activity).get(20,TimeUnit.SECONDS)
            }
        }
    }
}
