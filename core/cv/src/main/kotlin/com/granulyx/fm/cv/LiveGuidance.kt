package com.granulyx.fm.cv

import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.ArucoDetector
import org.opencv.objdetect.Objdetect

data class LiveGuidance(val allMarkers: Boolean, val message: String)
/** Preview checks guide framing only. Full-resolution gates remain authoritative. */
class LiveQualityAnalyzer {
    fun analyze(luminance: ByteArray, width: Int, height: Int): LiveGuidance {
        CvRuntime.initialize()
        val gray = Mat(height, width, CvType.CV_8U)
        val ids = Mat(); val corners = ArrayList<Mat>(); val lap = Mat(); val mean = MatOfDouble(); val std = MatOfDouble()
        val detector = ArucoDetector(Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50))
        try {
            gray.put(0, 0, luminance)
            detector.detectMarkers(gray, corners, ids)
            val seen = (0 until ids.rows()).map { ids.get(it, 0)[0].toInt() }.toSet()
            val all = (0..3).all { it in seen }
            Imgproc.Laplacian(gray, lap, CvType.CV_64F); Core.meanStdDev(lap, mean, std)
            val focus = std.toArray()[0]; val brightness = Core.mean(gray).`val`[0]
            return LiveGuidance(all, when {
                !all -> "Show all four markers. Detected: ${seen.filter { it in 0..3 }.sorted().joinToString()}"
                brightness < 20 || brightness > 235 -> "Adjust diffuse lighting; exposure is extreme."
                focus < 4 -> "Hold still and tap the sample to focus."
                else -> "Four markers visible. Keep particles separated and camera parallel; capture to verify scale and focus."
            })
        } finally { gray.release(); ids.release(); corners.forEach { it.release() }; lap.release(); mean.release(); std.release(); detector.clear() }
    }
}
