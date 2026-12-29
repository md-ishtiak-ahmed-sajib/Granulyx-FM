package com.granulyx.fm.cv

import com.granulyx.fm.domain.CalibrationEngine
import com.granulyx.fm.model.*
import org.opencv.core.*
import org.opencv.objdetect.*
import kotlin.math.*

/** Free card placement: only square dimensions are known, never the distance between cards. */
class QuickReferenceCalibrationEngine : CalibrationEngine<Mat> {
    override fun calibrate(image: Mat, profile: CalibrationProfile, nativeScale: Double, region: SampleRegion?): CalibrationResult {
        CvRuntime.initialize()
        fun reject(code: FailureCode, message: String, action: String): Nothing = throw AnalysisFailure(code,message,action)
        require(profile.protocol == CaptureProtocol.QUICK_REFERENCE && nativeScale.isFinite() && nativeScale >= 1)
        if (!profile.printScaleVerified) reject(FailureCode.CALIBRATION,"Quick reference printing is not verified","Measure the 100 mm scale and both markers in Settings.")
        val corners = ArrayList<Mat>(); val ids = Mat()
        val detector = ArucoDetector(Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50),DetectorParameters().apply { set_cornerRefinementMethod(Objdetect.CORNER_REFINE_SUBPIX) })
        try {
            detector.detectMarkers(image,corners,ids)
            val observations = (0 until ids.rows()).map { row -> MarkerObservation(ids.get(row,0)[0].toInt(),(0..3).map { col -> corners[row].get(0,col).let { Point2(it[0],it[1]) } }) }.filter { it.id in 10..11 }.sortedBy { it.id }
            if(observations.map { it.id } != listOf(10,11)) reject(FailureCode.MARKER,"Both unique quick markers 10 and 11 are required","Place the two verified cards on opposite sides of the stones. Keep all corners visible.")
            val area = region ?: reject(FailureCode.CALIBRATION,"Sample area is not confirmed","Review the suggested sample area before analysis.")
            // Actual decoded/native dimensions may differ by a pixel because JPEG subsampling rounds.
            val sx = image.cols().toDouble()/area.sourceWidth; val sy = image.rows().toDouble()/area.sourceHeight
            if(abs(sx * nativeScale - 1) > .01 || abs(sy * nativeScale - 1) > .01) reject(FailureCode.IMAGE,"Sample area belongs to a different source image","Review the sample area again.")
            val sourcePolygon = listOf(Point2(area.left*sx,area.top*sy),Point2(area.right*sx,area.top*sy),Point2(area.right*sx,area.bottom*sy),Point2(area.left*sx,area.bottom*sy))
            val l=sourcePolygon[0].x; val t=sourcePolygon[0].y; val r=sourcePolygon[2].x; val b=sourcePolygon[2].y
            val centers = observations.map { marker -> Point2(marker.corners.map { it.x }.average(),marker.corners.map { it.y }.average()) }
            if(!((centers.minOf { it.x } < l && centers.maxOf { it.x } > r) || (centers.minOf { it.y } < t && centers.maxOf { it.y } > b))) reject(FailureCode.CALIBRATION,"Reference cards do not bracket the sample area","Place a card on each opposite side and keep the sample area between them.")
            for(marker in observations) if(marker.corners.maxOf { it.x } >= l && marker.corners.minOf { it.x } <= r && marker.corners.maxOf { it.y } >= t && marker.corners.minOf { it.y } <= b) reject(FailureCode.CALIBRATION,"A reference card overlaps the sample area","Adjust the area to include stones only, with both cards outside.")
            val size=profile.markerSizeMm
            val square=listOf(Point2(0.0,0.0),Point2(size,0.0),Point2(size,size),Point2(0.0,size))
            val transforms = ArrayList<Mat>()
            try {
                observations.forEach { transforms.add(homography(it.corners,square)) }
                if(transforms.any { it.empty() }) reject(FailureCode.CALIBRATION,"Reference transform is degenerate","Hold the phone flat above the cards and refocus.")
                // Cards include a 5 mm white margin. Reject the entire card, not just its black marker, from the selected area.
                val margin=(40.0-size)/2
                for(transform in transforms) {
                    val inverse=transform.inv()
                    val card=try { val inv=values(inverse); listOf(Point2(-margin,-margin),Point2(size+margin,-margin),Point2(size+margin,size+margin),Point2(-margin,size+margin)).map { project(it,inv) } } finally { inverse.release() }
                    if(card.maxOf { it.x } >= l && card.minOf { it.x } <= r && card.maxOf { it.y } >= t && card.minOf { it.y } <= b) reject(FailureCode.CALIBRATION,"A marker card margin overlaps the sample area","Keep both complete cards outside the confirmed stone area.")
                }
                val hs = transforms.map(::values)
                var dimensionError = 0.0
                for(anchor in 0..1) {
                    val held = observations[1-anchor].corners.map { project(it,hs[anchor]) }
                    for(i in 0..3) dimensionError=max(dimensionError,abs(distance(held[i],held[(i+1)%4])/size-1))
                    for(i in 0..1) dimensionError=max(dimensionError,abs(distance(held[i],held[i+2])/(size*sqrt(2.0))-1))
                }
                if(!dimensionError.isFinite() || dimensionError > profile.maximumReferenceDimensionError) reject(FailureCode.CALIBRATION,"Independent reference dimensions disagree (${String.format(java.util.Locale.US,"%.2f",dimensionError*100)}%)","Flatten both cards on the same surface, verify printing, and hold the phone parallel. This check cannot prove coplanarity.")
                val h=hs[0]; val physicalPolygon=sourcePolygon.map { project(it,h) }
                val inverse=transforms[0].inv()
                val inv=try { values(inverse) } finally { inverse.release() }
                var minimum=Double.POSITIVE_INFINITY; var maximum=0.0
                for(y in 0..4) for(x in 0..4) {
                    val point=project(Point2(l+(r-l)*x/4,t+(b-t)*y/4),h)
                    val p=project(point,inv); val dx=project(Point2(point.x+.01,point.y),inv); val dy=project(Point2(point.x,point.y+.01),inv)
                    val a=(dx.x-p.x)/.01; val c=(dx.y-p.y)/.01; val bb=(dy.x-p.x)/.01; val d=(dy.y-p.y)/.01
                    val trace=a*a+bb*bb+c*c+d*d; val determinant=(a*d-bb*c).pow(2)
                    val discriminant=sqrt(max(0.0,trace*trace-4*determinant))
                    minimum=min(minimum,sqrt(max(0.0,(trace-discriminant)/2)))
                    maximum=max(maximum,sqrt(max(0.0,(trace+discriminant)/2)))
                }
                if(!minimum.isFinite() || minimum < profile.minimumPixelsPerMm) reject(FailureCode.RESOLUTION,"Usable source resolution is below ${profile.minimumPixelsPerMm} pixels/mm","Move closer or use a higher-resolution photo. Upsampling cannot pass this check.")
                val ratio=maximum/minimum
                if(!ratio.isFinite() || ratio > profile.maximumPerspectiveRatio) reject(FailureCode.CALIBRATION,"Quick photo perspective is too uneven","Hold the phone parallel above the flat sample surface.")
                val ppm=min(minimum,10.0)
                val minX=physicalPolygon.minOf { it.x }; val minY=physicalPolygon.minOf { it.y }
                val width=ceil((physicalPolygon.maxOf { it.x }-minX)*ppm).toInt(); val height=ceil((physicalPolygon.maxOf { it.y }-minY)*ppm).toInt()
                if(width <= 0 || height <= 0 || width.toLong()*height > 4_000_000) reject(FailureCode.RESOLUTION,"Selected sample area exceeds the 4 megapixel processing budget","Use a smaller photographed specimen; do not crop out stones and call it the full specimen.")
                val roiH=listOf(ppm*(h[0]-minX*h[6]),ppm*(h[1]-minX*h[7]),ppm*(h[2]-minX*h[8]),ppm*(h[3]-minY*h[6]),ppm*(h[4]-minY*h[7]),ppm*(h[5]-minY*h[8]),h[6],h[7],h[8])
                return CalibrationResult(profile,observations,h,roiH,ppm,minimum*nativeScale,null,ratio,image.cols(),image.rows(),width,height,
                    limitations=listOf("Quick reference geometry is experimental and has less redundancy than the controlled tray.","Reference dimension checks do not prove coplanarity or correct stone height and lens distortion.","The 2% reference gate is not an accuracy guarantee."),referenceDimensionError=dimensionError,sampleRegion=area,samplePolygonRoiPx=sourcePolygon.map { project(it,roiH) })
            } finally { transforms.forEach { it.release() } }
        } finally { corners.forEach { it.release() }; ids.release(); detector.clear() }
    }
}
