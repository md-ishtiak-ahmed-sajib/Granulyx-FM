package com.granulyx.fm.cv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.granulyx.fm.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import org.opencv.imgcodecs.Imgcodecs
import java.io.File
import java.security.MessageDigest
import kotlin.math.hypot

data class ReferenceImage(val originalPath: String, val rectifiedPath: String, val calibration: CalibrationResult, val capture: CaptureMetadata)
object ReferenceMeasurement {
    fun length(calibration: CalibrationResult, a: Point2, b: Point2): Double {
        require(listOf(a,b).all { it.x.isFinite() && it.y.isFinite() && it.x in 0.0..calibration.roiWidth.toDouble() && it.y in 0.0..calibration.roiHeight.toDouble() })
        return hypot(a.x-b.x,a.y-b.y) / calibration.pixelsPerMm
    }
    suspend fun capture(file: File, profile: CalibrationProfile, cameraId: String, device: String): ReferenceImage = withContext(Dispatchers.Default) {
        CvRuntime.initialize()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(file.path,bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Reference photograph cannot be decoded." }
        var sample = 1; while(bounds.outWidth.toLong()*bounds.outHeight / sample / sample > 16_000_000) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }) ?: error("Reference cannot be decoded.")
        val orientation = ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)
        val transform = Matrix().apply { when(orientation) { 2 -> setScale(-1f,1f); 3 -> setRotate(180f); 4 -> { setRotate(180f); postScale(-1f,1f) }; 5 -> { setRotate(90f); postScale(-1f,1f) }; 6 -> setRotate(90f); 7 -> { setRotate(-90f); postScale(-1f,1f) }; 8 -> setRotate(-90f) } }
        val oriented = if(transform.isIdentity) bitmap else Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,transform,true).also { bitmap.recycle() }
        val image = Mat(); val roi = Mat(); val h = Mat(3,3,CvType.CV_64F)
        try {
            Utils.bitmapToMat(oriented,image); Imgproc.cvtColor(image,image,Imgproc.COLOR_RGBA2BGR)
            val calibration = ArucoCalibrationEngine().calibrate(image,profile,sample.toDouble())
            h.put(0,0,*calibration.imageToRoi.toDoubleArray()); Imgproc.warpPerspective(image,roi,h,Size(calibration.roiWidth.toDouble(),calibration.roiHeight.toDouble()))
            OpenCvQualityAnalyzer().assess(roi,calibration)
            val path = File(file.parentFile,file.nameWithoutExtension + "-rectified.jpg")
            check(Imgcodecs.imwrite(path.path,roi))
            val digest = MessageDigest.getInstance("SHA-256"); file.inputStream().use { input -> val bytes = ByteArray(65536); while(true) { val n = input.read(bytes); if(n < 0) break; digest.update(bytes,0,n) } }
            ReferenceImage(file.path,path.path,calibration,CaptureMetadata(bounds.outWidth,bounds.outHeight,orientation,cameraId,device,System.currentTimeMillis(),digest.digest().joinToString("") { "%02x".format(it) }))
        } finally { oriented.recycle(); image.release(); roi.release(); h.release() }
    }
}
