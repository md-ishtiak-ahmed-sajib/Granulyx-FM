package com.granulyx.fm

import android.graphics.Matrix
import android.graphics.Rect
import android.util.Size
import androidx.camera.core.ImageProxy
import androidx.camera.core.ImageInfo
import androidx.camera.view.transform.*
import org.junit.Test
import org.junit.Assert.*
import java.lang.reflect.Proxy

/** Known crop/rotation fixture: points observed in the cropped, unrotated luma buffer. */
@androidx.annotation.OptIn(markerClass = [androidx.camera.view.TransformExperimental::class])
class CameraTransformInstrumentedTest {
    @Test fun croppedMarkerCoordinatesMapAtAllFourRotations() {
        val normalized = floatArrayOf(-1f,-1f,1f,-1f,1f,1f,-1f,1f)
        val destinations = listOf(
            floatArrayOf(0f,0f,400f,0f,400f,200f,0f,200f),
            floatArrayOf(200f,0f,200f,400f,0f,400f,0f,0f),
            floatArrayOf(400f,200f,0f,200f,0f,0f,400f,0f),
            floatArrayOf(0f,400f,0f,0f,200f,0f,200f,400f))
        val expected = listOf(floatArrayOf(100f,50f),floatArrayOf(150f,100f),floatArrayOf(300f,150f),floatArrayOf(50f,300f))
        (0..3).forEach { index ->
            val info = Proxy.newProxyInstance(ImageInfo::class.java.classLoader,arrayOf(ImageInfo::class.java)) { _, method, _ -> if(method.name == "getRotationDegrees") index*90 else null } as ImageInfo
            val image = Proxy.newProxyInstance(ImageProxy::class.java.classLoader,arrayOf(ImageProxy::class.java)) { _, method, _ -> when(method.name) { "getCropRect" -> Rect(30,40,230,140); "getWidth" -> 300; "getHeight" -> 200; "getImageInfo" -> info; else -> null } } as ImageProxy
            val source = ImageProxyTransformFactory().apply { isUsingCropRect = true; isUsingRotationDegrees = false }.getOutputTransform(image)
            val targetMatrix = Matrix().apply { assertTrue(setPolyToPoly(normalized,0,destinations[index],0,4)) }
            val target = OutputTransform(targetMatrix,Size(200,100))
            val point = floatArrayOf(50f,25f); CoordinateTransform(source,target).mapPoints(point)
            assertArrayEquals(expected[index],point,0.01f)
        }
    }
}
