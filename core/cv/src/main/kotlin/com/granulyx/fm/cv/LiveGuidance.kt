package com.granulyx.fm.cv

import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.ArucoDetector
import org.opencv.objdetect.Objdetect
import com.granulyx.fm.model.MarkerObservation
import com.granulyx.fm.model.Point2

data class LiveGuidance(val allMarkers: Boolean, val message: String, val observations: List<MarkerObservation> = emptyList(), val focusReady: Boolean = false, val exposureReady: Boolean = false, val timestampMs: Long = System.currentTimeMillis())
/** Preview checks guide framing only. Full-resolution gates remain authoritative. */
class LiveQualityAnalyzer {
    fun analyze(luminance: ByteArray, width: Int, height: Int, expectedIds: List<Int> = listOf(0,1,2,3)): LiveGuidance {
        CvRuntime.initialize()
        val gray = Mat(height, width, CvType.CV_8U)
        val ids = Mat(); val corners = ArrayList<Mat>(); val lap = Mat(); val mean = MatOfDouble(); val std = MatOfDouble()
        val detector = ArucoDetector(Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50))
        try {
            gray.put(0, 0, luminance)
            detector.detectMarkers(gray, corners, ids)
            val seen = (0 until ids.rows()).map { ids.get(it, 0)[0].toInt() }.toSet()
            val all = expectedIds.all { it in seen }
            Imgproc.Laplacian(gray, lap, CvType.CV_64F); Core.meanStdDev(lap, mean, std)
            val focus = std.toArray()[0]; val brightness = Core.mean(gray).`val`[0]
            val observations = (0 until ids.rows()).map { row -> MarkerObservation(ids.get(row,0)[0].toInt(),(0..3).map { col -> corners[row].get(0,col).let { Point2(it[0],it[1]) } }) }
            return LiveGuidance(all, when {
                !all -> "Show markers ${expectedIds.joinToString()}. Detected: ${seen.filter { it in expectedIds }.sorted().joinToString()}"
                brightness < 20 || brightness > 235 -> "Adjust diffuse lighting; exposure is extreme."
                focus < 4 -> "Hold still and tap the sample to focus."
                else -> "${expectedIds.size} markers visible. Keep particles separated and camera parallel; capture to verify scale and focus."
            }, observations, focus >= 4, brightness in 20.0..235.0)
        } finally { gray.release(); ids.release(); corners.forEach { it.release() }; lap.release(); mean.release(); std.release(); detector.clear() }
    }
}
