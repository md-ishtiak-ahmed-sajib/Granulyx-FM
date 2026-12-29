package com.granulyx.fm.cv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.granulyx.fm.domain.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.calib3d.Calib3d
import org.opencv.core.*
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.ArucoDetector
import org.opencv.objdetect.DetectorParameters
import org.opencv.objdetect.Objdetect
import java.io.File
import kotlin.math.*

object CvRuntime {
    @Volatile private var loaded = false
    @Synchronized fun initialize() {
        if (!loaded) {
            check(OpenCVLoader.initLocal()) { "OpenCV native library could not be loaded" }
            loaded = true
        }
    }
}

internal fun matrix(values: List<Double>): Mat = Mat(3, 3, CvType.CV_64F).also { it.put(0, 0, *values.toDoubleArray()) }
internal fun values(mat: Mat): List<Double> = DoubleArray(9).also { mat.get(0, 0, it) }.toList()
internal fun project(point: Point2, h: List<Double>): Point2 {
    val z = h[6] * point.x + h[7] * point.y + h[8]
    if (!z.isFinite() || abs(z) < 1e-12) throw AnalysisFailure(FailureCode.CALIBRATION, "Degenerate perspective transform", "Keep the full tray flat and visible.")
    return Point2((h[0] * point.x + h[1] * point.y + h[2]) / z, (h[3] * point.x + h[4] * point.y + h[5]) / z)
}
internal fun distance(a: Point2, b: Point2) = hypot(a.x - b.x, a.y - b.y)
internal fun homography(from: List<Point2>, to: List<Point2>): Mat {
    val a = MatOfPoint2f(*from.map { Point(it.x, it.y) }.toTypedArray())
    val b = MatOfPoint2f(*to.map { Point(it.x, it.y) }.toTypedArray())
    return try { Calib3d.findHomography(a, b, Calib3d.RANSAC, 2.0) } finally { a.release(); b.release() }
}

class ArucoCalibrationEngine : CalibrationEngine<Mat> {
    override fun calibrate(image: Mat, profile: CalibrationProfile, nativeScale: Double, region: SampleRegion?): CalibrationResult {
        if (profile.protocol == CaptureProtocol.QUICK_REFERENCE) return QuickReferenceCalibrationEngine().calibrate(image, profile, nativeScale, region)
        CvRuntime.initialize()
        if (!profile.printScaleVerified) throw AnalysisFailure(FailureCode.CALIBRATION, "Printed reference scale is not verified", "Print at 100% and measure the 100 mm bar, then confirm it in Settings.")
        val corners = ArrayList<Mat>(); val ids = Mat()
        val parameters = DetectorParameters().apply { set_cornerRefinementMethod(Objdetect.CORNER_REFINE_SUBPIX) }
        val detector = ArucoDetector(Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50), parameters)
        try {
            detector.detectMarkers(image, corners, ids)
            val observations = (0 until ids.rows()).map { row ->
                MarkerObservation(ids.get(row, 0)[0].toInt(), (0..3).map { col -> corners[row].get(0, col).let { Point2(it[0], it[1]) } })
            }
            val expected = observations.filter { it.id in 0..3 }
            if (expected.size != 4 || expected.map { it.id }.toSet().size != 4) throw AnalysisFailure(FailureCode.MARKER, "All four unique tray markers are required", "Include unobstructed markers 0, 1, 2 and 3 and keep the tray flat.")
            val sorted = expected.sortedBy { it.id }
            val board = profile.markerOrigins.flatMap { p -> listOf(p, Point2(p.x + profile.markerSizeMm, p.y), Point2(p.x + profile.markerSizeMm, p.y + profile.markerSizeMm), Point2(p.x, p.y + profile.markerSizeMm)) }
            val observed = sorted.flatMap { it.corners }
            val scales = sorted.flatMap { marker -> (0..3).map { distance(marker.corners[it], marker.corners[(it + 1) % 4]) / profile.markerSizeMm } }
            val observedPpm = scales.min(); val ratio = scales.max() / observedPpm
            val ppm = min(observedPpm, 10.0)
            if (ppm < profile.minimumPixelsPerMm) throw AnalysisFailure(FailureCode.RESOLUTION, "Native processing resolution is insufficient (${String.format(java.util.Locale.US, "%.1f", ppm)} pixels/mm)", "Move closer or use a higher-resolution capture while keeping all four markers visible.")
            if (ratio > profile.maximumPerspectiveRatio) throw AnalysisFailure(FailureCode.CALIBRATION, "Tray perspective is too uneven", "Center the camera perpendicular to the tray.")
            var heldOut = 0.0
            for (omit in 0..3) {
                val indices = (0 until 16).filter { it / 4 != omit }
                val h = homography(indices.map { board[it] }, indices.map { observed[it] })
                try {
                    if (h.empty()) throw AnalysisFailure(FailureCode.CALIBRATION, "Cannot fit marker geometry", "Recapture the complete flat tray.")
                    val v = values(h)
                    heldOut = max(heldOut, (omit * 4 until omit * 4 + 4).maxOf { distance(project(board[it], v), observed[it]) })
                } finally { h.release() }
            }
            if (heldOut > profile.maximumHeldOutErrorPx) throw AnalysisFailure(FailureCode.CALIBRATION, "Independent marker check failed (${"%.1f".format(heldOut)} px)", "Flatten the print, verify its dimensions, and avoid wide-angle distortion.")
            val boardToImage = homography(board, observed)
            val imageToBoard = boardToImage.inv()
            try {
                val r = requireNotNull(profile.roi)
                val boardCorners = listOf(Point2(r.x, r.y), Point2(r.x+r.width, r.y), Point2(r.x+r.width, r.y+r.height), Point2(r.x, r.y+r.height))
                if (boardCorners.map { project(it, values(boardToImage)) }.any { it.x < 0 || it.y < 0 || it.x >= image.cols() || it.y >= image.rows() }) throw AnalysisFailure(FailureCode.CALIBRATION, "Sample region falls outside the image", "Frame the entire tray.")
                val h = values(imageToBoard)
                val roiH = listOf(ppm*(h[0]-r.x*h[6]), ppm*(h[1]-r.x*h[7]), ppm*(h[2]-r.x*h[8]), ppm*(h[3]-r.y*h[6]), ppm*(h[4]-r.y*h[7]), ppm*(h[5]-r.y*h[8]), h[6],h[7],h[8])
                return CalibrationResult(profile, sorted, h, roiH, ppm, observedPpm*nativeScale, heldOut, ratio, image.cols(), image.rows(), (r.width*ppm).roundToInt(), (r.height*ppm).roundToInt())
            } finally { boardToImage.release(); imageToBoard.release() }
        } finally { corners.forEach { it.release() }; ids.release(); detector.clear() }
    }
}

class OpenCvQualityAnalyzer : ImageQualityAnalyzer<Mat> {
    override fun assess(image: Mat, calibration: CalibrationResult): QualityEvidence {
        val gray=Mat(); val lap=Mat(); val mean=MatOfDouble(); val std=MatOfDouble()
        try {
            Imgproc.cvtColor(image,gray,Imgproc.COLOR_BGR2GRAY)
            Imgproc.Laplacian(gray,lap,CvType.CV_64F)
            Core.meanStdDev(lap,mean,std)
            val focus=std.toArray()[0].pow(2); val luminance=Core.mean(gray).`val`[0]
            val range=Core.minMaxLoc(gray)
            if (range.maxVal-range.minVal < 20) throw AnalysisFailure(FailureCode.EXPOSURE,"Not enough particle/background contrast", "Change the matte background or improve diffuse lighting.")
            if (focus < calibration.profile.minimumFocusVariance) throw AnalysisFailure(FailureCode.FOCUS,"Particle boundaries are not sufficiently sharp", "Stabilize the phone and refocus on the particles.")
            val warnings=mutableListOf("Focus and exposure thresholds are provisional research gates.")
            if(range.maxVal>=254) warnings += "Saturated pixels detected: inspect the overlay for glare or lost boundaries."
            return QualityEvidence(focus,luminance,0.0,warnings)
        } finally { gray.release(); lap.release(); mean.release(); std.release() }
    }
}

class OpenCvParticleSegmenter(private val checkpoint: () -> Unit = {}) : ParticleSegmenter<Mat> {
    override fun segment(image: Mat, calibration: CalibrationResult): SegmentationResult {
        val gray=Mat(); val normalized=Mat(); val mask=Mat(); val labels=Mat(); val stats=Mat(); val centroids=Mat(); val distance=Mat(); val seeds=Mat(); val seedLabels=Mat(); val markers=Mat()
        val kernel=Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE,Size(3.0,3.0))
        val clahe=Imgproc.createCLAHE(2.0,Size(8.0,8.0))
        try {
            Imgproc.cvtColor(image,gray,Imgproc.COLOR_BGR2GRAY)
            clahe.apply(gray,normalized)
            val kind=if(calibration.profile.background==Background.DARK) Imgproc.THRESH_BINARY else Imgproc.THRESH_BINARY_INV
            Imgproc.threshold(normalized,mask,0.0,255.0,kind or Imgproc.THRESH_OTSU)
            Imgproc.morphologyEx(mask,mask,Imgproc.MORPH_OPEN,kernel)
            val fraction=Core.countNonZero(mask).toDouble() / mask.total()
            if(fraction > .55) throw AnalysisFailure(FailureCode.OVERLAP,"The sample occupies too much of the tray", "Spread a smaller separated coarse specimen or choose the correct background in Settings.")
            if(fraction < .001) throw AnalysisFailure(FailureCode.NO_PARTICLES,"No usable foreground particles", "Use a contrasting matte background and check the sample ROI.")
            val count=Imgproc.connectedComponentsWithStats(mask,labels,stats,centroids,8,CvType.CV_32S)
            Imgproc.distanceTransform(mask,distance,Imgproc.DIST_L2,Imgproc.DIST_MASK_PRECISE)
            val n=mask.total().toInt(); val labelData=IntArray(n); val distances=FloatArray(n); val maxima=FloatArray(count)
            labels.get(0,0,labelData); distance.get(0,0,distances)
            for(i in 0 until n) { if(i % 50000==0) checkpoint(); if(labelData[i]>0) maxima[labelData[i]]=max(maxima[labelData[i]],distances[i]) }
            val seedData=ByteArray(n) { i -> if(labelData[i]>0 && distances[i]>=.6f*maxima[labelData[i]]) 255.toByte() else 0 }
            seeds.create(mask.rows(),mask.cols(),CvType.CV_8U); seeds.put(0,0,seedData)
            val seedCount=Imgproc.connectedComponents(seeds,seedLabels,8,CvType.CV_32S)
            val seedIds=IntArray(n); seedLabels.get(0,0,seedIds)
            val componentForSeed=IntArray(seedCount); val seedsPerComponent=IntArray(count)
            for(i in 0 until n) if(seedIds[i]>0) componentForSeed[seedIds[i]]=labelData[i]
            for(i in 1 until seedCount) seedsPerComponent[componentForSeed[i]]++
            val markerData=IntArray(n) { i -> if(labelData[i]==0) 1 else if(seedIds[i]>0) seedIds[i]+1 else 0 }
            markers.create(mask.rows(),mask.cols(),CvType.CV_32S); markers.put(0,0,markerData)
            Imgproc.watershed(image,markers)
            val particles=mutableListOf<PixelParticleMeasurement>(); val exclusions=mutableListOf<ParticleExclusion>()
            for(seed in 1 until seedCount) {
                checkpoint()
                val component=componentForSeed[seed]; val region=Mat(); val hierarchy=Mat(); val contours=ArrayList<MatOfPoint>()
                try {
                    if(seedsPerComponent[component]==1) Core.compare(labels,Scalar(component.toDouble()),region,Core.CMP_EQ)
                    else Core.compare(markers,Scalar((seed+1).toDouble()),region,Core.CMP_EQ)
                    Imgproc.findContours(region,contours,hierarchy,Imgproc.RETR_EXTERNAL,Imgproc.CHAIN_APPROX_SIMPLE)
                    val contour=contours.maxByOrNull { Imgproc.contourArea(it) } ?: continue
                    val area=Imgproc.contourArea(contour); if(area<=0) continue
                    val points=contour.toArray(); val polygon=points.map { Point2(it.x,it.y) }
                    val bounds=Imgproc.boundingRect(contour)
                    if(area<12 || points.size<3) { exclusions+=ParticleExclusion(seed.toLong(),"Below usable contour resolution",polygon,area); continue }
                    if(bounds.x<=1 || bounds.y<=1 || bounds.x+bounds.width>=mask.cols()-1 || bounds.y+bounds.height>=mask.rows()-1) { exclusions+=ParticleExclusion(seed.toLong(),"Clipped at ROI boundary",polygon,area); continue }
                    if(calibration.samplePolygonRoiPx.isNotEmpty()) {
                        val sampleBoundary=MatOfPoint2f(*calibration.samplePolygonRoiPx.map { Point(it.x,it.y) }.toTypedArray())
                        val clipped=try { points.any { Imgproc.pointPolygonTest(sampleBoundary,it,true) <= 1.5 } } finally { sampleBoundary.release() }
                        if(clipped) { exclusions+=ParticleExclusion(seed.toLong(),"Clipped at confirmed sample-area edge",polygon,area); continue }
                    }
                    val c2=MatOfPoint2f(*points); val hullIndices=MatOfInt()
                    try {
                        Imgproc.convexHull(contour,hullIndices)
                        val hullPoints=hullIndices.toArray().map { points[it] }
                        val hullMat=MatOfPoint(*hullPoints.toTypedArray())
                        val hullArea=try{Imgproc.contourArea(hullMat)}finally{hullMat.release()}
                        val solidity=(area/hullArea).coerceIn(0.0,1.0)
                        val perimeter=Imgproc.arcLength(c2,true)
                        val rectangle=Imgproc.minAreaRect(c2)
                        var feretMax=0.0; var feretMin=Double.POSITIVE_INFINITY
                        for(i in hullPoints.indices) {
                            val a=hullPoints[i]; val b=hullPoints[(i+1)%hullPoints.size]; val edge=hypot(b.x-a.x,b.y-a.y)
                            if(edge<=0) continue
                            val projections=hullPoints.map { ((b.x-a.x)*(it.y-a.y)-(b.y-a.y)*(it.x-a.x))/edge }
                            feretMin=min(feretMin,projections.max()-projections.min())
                            for(j in i+1 until hullPoints.size) feretMax=max(feretMax,hypot(a.x-hullPoints[j].x,a.y-hullPoints[j].y))
                        }
                        if(!feretMin.isFinite() || feretMin<=0 || perimeter<=0) continue
                        val size=feretMin/calibration.pixelsPerMm
                        val reason=when { size<4.75 -> "Below supported 4.75 mm sieve-size proxy"; size>20 -> "Above supported 20 mm sieve-size proxy"; solidity<.78 -> "Unresolved touching/concave region"; else -> null }
                        if(reason!=null) { exclusions+=ParticleExclusion(seed.toLong(),reason,polygon,area); continue }
                        particles+=PixelParticleMeasurement(seed.toLong(),polygon,area,perimeter,max(rectangle.size.width,rectangle.size.height),min(rectangle.size.width,rectangle.size.height),feretMax,feretMin,(4*PI*area/(perimeter*perimeter)).coerceIn(0.0,1.0),solidity)
                    } finally { c2.release(); hullIndices.release() }
                } finally { region.release(); hierarchy.release(); contours.forEach{it.release()} }
            }
            if(particles.isEmpty()) throw AnalysisFailure(FailureCode.NO_PARTICLES,"No valid 4.75–20 mm coarse particles", "Inspect the tray/background, remove overlaps, and use a supported specimen.")
            val rejectedArea=exclusions.filter { it.reason.startsWith("Unresolved") || it.reason.startsWith("Clipped") }.sumOf { it.areaPx2 }
            if(rejectedArea/(fraction*n)>.20) throw AnalysisFailure(FailureCode.OVERLAP,"Too many clipped or unresolved particles", "Separate the particles and keep them inside the ROI.")
            return SegmentationResult(particles,exclusions,fraction)
        } finally { listOf(gray,normalized,mask,labels,stats,centroids,distance,seeds,seedLabels,markers,kernel).forEach{it.release()}; clahe.clear() }
    }
}

class AnalysisPipeline {
    suspend fun analyze(request: AnalysisRequest, onStage: (AnalysisStage)->Unit): AnalysisResult = withContext(Dispatchers.Default) {
        CvRuntime.initialize()
        val context=currentCoroutineContext()
        fun stage(s:AnalysisStage){context.ensureActive();onStage(s)}
        stage(AnalysisStage.DECODE)
        if(request.configuration != DefaultCoarseConfiguration) throw AnalysisFailure(FailureCode.UNSUPPORTED,"This installed algorithm supports the fixed coarse sieve configuration only", "Use the coarse research configuration; fine aggregate and other image-analysis profiles require separate validation.")
        require(request.id.matches(Regex("[A-Za-z0-9-]+")))
        val directory=File(request.stagedDirectory); val file=File(directory,"original.jpg")
        if(!file.isFile) throw AnalysisFailure(FailureCode.IMAGE,"Captured image is missing", "Capture the specimen again.")
        val digest=java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val buffer=ByteArray(65536); var count=input.read(buffer); while(count>=0) { context.ensureActive(); digest.update(buffer,0,count); count=input.read(buffer) } }
        val sourceHash=digest.digest().joinToString("") { "%02x".format(it) }
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}; BitmapFactory.decodeFile(file.path,bounds)
        if(bounds.outWidth<=0 || bounds.outHeight<=0) throw AnalysisFailure(FailureCode.IMAGE,"Image cannot be decoded", "Recapture the specimen.")
        var sample=1; while(bounds.outWidth.toLong()*bounds.outHeight/(sample*sample)>16_000_000) sample*=2
        val orientation=ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)
        val bitmap=BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=sample;inPreferredConfig=Bitmap.Config.ARGB_8888}) ?: throw AnalysisFailure(FailureCode.IMAGE,"Image decoding failed", "Try a smaller capture resolution.")
        val rotation=Matrix().apply{when(orientation){2->setScale(-1f,1f);3->setRotate(180f);4->{setRotate(180f);postScale(-1f,1f)};5->{setRotate(90f);postScale(-1f,1f)};6->setRotate(90f);7->{setRotate(-90f);postScale(-1f,1f)};8->setRotate(-90f)}}
        val oriented=if(rotation.isIdentity) bitmap else Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,rotation,true).also{bitmap.recycle()}
        val image=Mat(); val roi=Mat(); val overlay=Mat()
        try {
            Utils.bitmapToMat(oriented,image); oriented.recycle(); Imgproc.cvtColor(image,image,Imgproc.COLOR_RGBA2BGR)
            stage(AnalysisStage.CALIBRATE)
            if(request.profile.protocol == CaptureProtocol.QUICK_REFERENCE && !request.flatSurfaceConfirmed) throw AnalysisFailure(FailureCode.CALIBRATION,"Flat surface preparation is not confirmed", "Place both cards and separated stones on the same flat matte surface and confirm preparation.")
            val calibration=ArucoCalibrationEngine().calibrate(image,request.profile,sample.toDouble(),request.sampleRegion)
            stage(AnalysisStage.RECTIFY)
            val h=matrix(calibration.imageToRoi)
            try { Imgproc.warpPerspective(image,roi,h,Size(calibration.roiWidth.toDouble(),calibration.roiHeight.toDouble()),Imgproc.INTER_LINEAR) } finally { h.release() }
            if (calibration.samplePolygonRoiPx.isNotEmpty()) {
                val keep = Mat.zeros(roi.size(), CvType.CV_8U)
                val polygon = MatOfPoint(*calibration.samplePolygonRoiPx.map { Point(it.x,it.y) }.toTypedArray())
                val outside = Mat()
                try { Imgproc.fillConvexPoly(keep,polygon,Scalar(255.0)); Core.bitwise_not(keep,outside); roi.setTo(if(request.profile.background == Background.LIGHT) Scalar(240.0,240.0,240.0) else Scalar(20.0,20.0,20.0),outside) }
                finally { keep.release(); polygon.release(); outside.release() }
            }
            image.release()
            stage(AnalysisStage.QUALITY)
            val quality=OpenCvQualityAnalyzer().assess(roi,calibration)
            stage(AnalysisStage.SEGMENT)
            val segmented=OpenCvParticleSegmenter { context.ensureActive() }.segment(roi,calibration)
            stage(AnalysisStage.MEASURE)
            val physical=segmented.particles.map{PhysicalMeasurements.convert(it,calibration.pixelsPerMm)}
            stage(AnalysisStage.GRADATION)
            val distribution=ParticleDistributions.masses(physical,request.configuration,request.assumptions)
            val rows=GradationCalculator.rows(distribution)
            val fm=FinenessModulusCalculator().calculate(distribution)
            stage(AnalysisStage.REPORT)
            roi.copyTo(overlay)
            fun draw(id:Long, points:List<Point2>, color:Scalar){
                val contour=MatOfPoint(*points.map{Point(it.x,it.y)}.toTypedArray())
                try{Imgproc.drawContours(overlay,listOf(contour),-1,color,2); points.firstOrNull()?.let{Imgproc.putText(overlay,id.toString(),Point(it.x,it.y),Imgproc.FONT_HERSHEY_SIMPLEX,.45,color,1)}}finally{contour.release()}
            }
            physical.forEach{draw(it.id,it.contourRoiPx,Scalar(80.0,220.0,50.0))}
            segmented.exclusions.forEach{draw(it.id,it.contourRoiPx,Scalar(40.0,60.0,240.0))}
            if(!Imgcodecs.imwrite(File(directory,"rectified.jpg").path,roi) || !Imgcodecs.imwrite(File(directory,"overlay.jpg").path,overlay)) throw AnalysisFailure(FailureCode.STORAGE,"Could not save analysis images", "Free device storage and try again.")
            val artifacts=mutableListOf("original.jpg","rectified.jpg","overlay.jpg")
            if(request.debug) {
                val mask=Mat.zeros(roi.size(),CvType.CV_8U)
                try{for(p in physical){val contour=MatOfPoint(*p.contourRoiPx.map{Point(it.x,it.y)}.toTypedArray());try{Imgproc.drawContours(mask,listOf(contour),-1,Scalar(255.0),Imgproc.FILLED)}finally{contour.release()}};Imgcodecs.imwrite(File(directory,"accepted-mask.png").path,mask);artifacts+="accepted-mask.png"}finally{mask.release()}
            }
            context.ensureActive()
            val observedCapture = CaptureMetadata(bounds.outWidth,bounds.outHeight,orientation,request.cameraId,request.device,request.createdAtEpochMs,sourceHash)
            val capture = request.originalCapture?.also { require(it.nativeWidth == bounds.outWidth && it.nativeHeight == bounds.outHeight && it.exifOrientation == orientation && it.sourceSha256 == sourceHash) { "Original photograph provenance changed" } } ?: observedCapture
            AnalysisResult(request.id,request.sampleId,capture,calibration,physical,segmented.exclusions,distribution,rows,fm,ParticleDistributions.diagnostics(physical,request.configuration,request.assumptions),quality.copy(foregroundFraction=segmented.foregroundFraction,warnings=quality.warnings+listOf("${segmented.exclusions.size} contours excluded; only accepted visible coarse particles are represented.")),request.assumptions,imageFiles=artifacts, provenance=request.provenance, algorithmVersion=if(request.profile.protocol == CaptureProtocol.QUICK_REFERENCE) QUICK_ALGORITHM_VERSION else ALGORITHM_VERSION, flatSurfaceConfirmed=request.flatSurfaceConfirmed)
        } finally { if(!oriented.isRecycled) oriented.recycle(); image.release(); roi.release(); overlay.release() }
    }
}
