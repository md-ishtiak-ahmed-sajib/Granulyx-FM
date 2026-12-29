package com.granulyx.fm.cv

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.model.CalibrationProfile
import com.granulyx.fm.model.*
import com.granulyx.fm.domain.PhysicalMeasurements
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import java.io.File

@RunWith(AndroidJUnit4::class)
class ArucoCalibrationInstrumentedTest {
    private fun fixture(name: String = "synthetic-dark.jpg"): Mat {
        val bitmap = InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { BitmapFactory.decodeStream(it) }
        return Mat().also { image -> try { Utils.bitmapToMat(bitmap,image); Imgproc.cvtColor(image,image,Imgproc.COLOR_RGBA2BGR) } finally { bitmap.recycle() } }
    }
    @Test fun knownPerspectiveAndRotationPreservePhysicalScale() {
        CvRuntime.initialize()
        val original=fixture(); val transformed=Mat(); val h=Mat(3,3,CvType.CV_64F); val roi=Mat()
        try {
            h.put(0,0,*doubleArrayOf(.98,.02,30.0,-.02,.98,40.0,.000002,-.000003,1.0))
            Imgproc.warpPerspective(original,transformed,h,original.size())
            Core.rotate(transformed,transformed,Core.ROTATE_180)
            val calibration=ArucoCalibrationEngine().calibrate(transformed,CalibrationProfile(printScaleVerified=true),1.0)
            val transform=Mat(3,3,CvType.CV_64F)
            try { transform.put(0,0,*calibration.imageToRoi.toDoubleArray()); Imgproc.warpPerspective(transformed,roi,transform,Size(calibration.roiWidth.toDouble(),calibration.roiHeight.toDouble())) }
            finally { transform.release() }
            val sizes=OpenCvParticleSegmenter().segment(roi,calibration).particles.map { it.feretMinPx/calibration.pixelsPerMm }.sorted()
            assertEquals(3,sizes.size)
            sizes.zip(listOf(8.0,12.0,16.0)).forEach { (actual,expected) -> assertEquals(expected,actual,.4) }
        } finally { original.release(); transformed.release(); h.release(); roi.release() }
    }
    @Test fun lightBackgroundAndTouchingParticlesAreSeparated() {
        CvRuntime.initialize()
        val roi=Mat(1100,1800,CvType.CV_8UC3,Scalar(240.0,240.0,240.0))
        val identity=listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val calibration=CalibrationResult(CalibrationProfile(printScaleVerified=true,background=Background.LIGHT),emptyList(),identity,identity,10.0,10.0,0.0,1.0,1800,1100,1800,1100)
        try {
            listOf(590.0,704.0).forEach { Imgproc.circle(roi,Point(it,500.0),60,Scalar(45.0,45.0,45.0),-1) }
            val result=OpenCvParticleSegmenter().segment(roi,calibration)
            assertEquals(2,result.particles.size)
            result.particles.forEach { assertEquals(12.0,it.feretMinPx/10.0,.6) }
        } finally { roi.release() }
    }
    @Test fun blurAndBlankRoiHaveExplicitQualityRejections() {
        CvRuntime.initialize()
        val roi=Mat(1100,1800,CvType.CV_8UC3,Scalar(20.0,20.0,20.0))
        val identity=listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val calibration=CalibrationResult(CalibrationProfile(printScaleVerified=true),emptyList(),identity,identity,10.0,10.0,0.0,1.0,1800,1100,1800,1100)
        try {
            try { OpenCvQualityAnalyzer().assess(roi,calibration); fail("Blank ROI accepted") } catch(e:AnalysisFailure) { assertEquals(FailureCode.EXPOSURE,e.code) }
            Imgproc.circle(roi,Point(600.0,500.0),60,Scalar(200.0,200.0,200.0),-1)
            Imgproc.GaussianBlur(roi,roi,Size(31.0,31.0),8.0)
            try { OpenCvQualityAnalyzer().assess(roi,calibration); fail("Blurred ROI accepted") } catch(e:AnalysisFailure) { assertEquals(FailureCode.FOCUS,e.code) }
        } finally { roi.release() }
    }
    @Test fun syntheticTrayWithFourMarkersCalibrates() {
        CvRuntime.initialize()
        val context = InstrumentationRegistry.getInstrumentation().context
        val bitmap = context.assets.open("synthetic-dark.jpg").use { BitmapFactory.decodeStream(it) }
        val image = Mat()
        try {
            Utils.bitmapToMat(bitmap, image)
            Imgproc.cvtColor(image, image, Imgproc.COLOR_RGBA2BGR)
            val profile = CalibrationProfile(printScaleVerified = true)
            val result = ArucoCalibrationEngine().calibrate(image, profile, 1.0)
            assertEquals(setOf(0, 1, 2, 3), result.observations.map { it.id }.toSet())
            assertTrue(result.pixelsPerMm in 9.5..10.5)
            assertTrue(result.heldOutErrorPx!! <= profile.maximumHeldOutErrorPx)
            assertTrue(result.roiWidth > 0 && result.roiHeight > 0)
        } finally {
            image.release()
            bitmap.recycle()
        }
    }
    @Test fun missingMarkersAndUnverifiedPrintAreRejected() {
        CvRuntime.initialize()
        val blank = Mat(900, 1200, CvType.CV_8UC3, Scalar(255.0,255.0,255.0))
        try {
            for (verified in listOf(false, true)) {
                try { ArucoCalibrationEngine().calibrate(blank, CalibrationProfile(printScaleVerified = verified), 1.0); fail("Invalid capture accepted") }
                catch (e: AnalysisFailure) { assertEquals(if (verified) FailureCode.MARKER else FailureCode.CALIBRATION, e.code) }
            }
        } finally { blank.release() }
    }
    @Test fun segmentationMeasuresKnownCirclesAndRejectsClippedGeometry() {
        CvRuntime.initialize()
        val roi = Mat(1100,1800,CvType.CV_8UC3,Scalar(20.0,20.0,20.0))
        val identity = listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val calibration = CalibrationResult(CalibrationProfile(printScaleVerified = true), emptyList(), identity, identity, 10.0,10.0,0.0,1.0,1800,1100,1800,1100)
        try {
            listOf(40,60,80).forEachIndexed { i, radius -> Imgproc.circle(roi,Point(250.0+i*400,400.0),radius,Scalar(190.0,195.0,200.0),-1) }
            val result = OpenCvParticleSegmenter().segment(roi,calibration)
            assertEquals(3,result.particles.size)
            val measurements = result.particles.map { PhysicalMeasurements.convert(it,10.0) }.sortedBy { it.feretMinMm }
            measurements.zip(listOf(8.0,12.0,16.0)).forEach { (actual, expected) -> assertEquals(expected,actual.feretMinMm,.3) }
            Imgproc.circle(roi,Point(0.0,800.0),40,Scalar(190.0,195.0,200.0),-1)
            assertTrue(OpenCvParticleSegmenter().segment(roi,calibration).exclusions.any { it.reason.contains("Clipped") })
        } finally { roi.release() }
    }
    @Test fun fullFixturePipelineStoresArtifactsAndWithholdsFm() = runBlocking {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val directory = File(instrument.targetContext.cacheDir,"pipeline-fixture").apply { mkdirs() }
        try {
            instrument.context.assets.open("synthetic-dark.jpg").use { input -> File(directory,"original.jpg").outputStream().use { input.copyTo(it) } }
            val stages = mutableListOf<AnalysisStage>()
            val report = AnalysisPipeline().analyze(AnalysisRequest("fixture", "fixture", directory.path,"synthetic-device","synthetic-camera",1,CalibrationProfile(printScaleVerified=true),DefaultCoarseConfiguration,MassAssumptions())) { stages += it }
            assertEquals(AnalysisStage.entries,stages)
            assertEquals(3,report.particles.size)
            assertNull(report.fm.fm)
            assertEquals(Coverage.VISIBLE_COARSE_ONLY,report.distribution.coverage)
            assertTrue(report.imageFiles.all { File(directory,it).length()>0 })
        } finally { directory.deleteRecursively() }
    }
    @Test fun referencePhotoUsesCalibratedRoiAndRecordsSource() = runBlocking {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val directory = File(instrument.targetContext.cacheDir,"reference-fixture").apply { mkdirs() }
        try {
            val file = File(directory,"original.jpg")
            instrument.context.assets.open("synthetic-dark.jpg").use { input -> file.outputStream().use { input.copyTo(it) } }
            val reference = ReferenceMeasurement.capture(file,CalibrationProfile(printScaleVerified = true),"fixture","fixture")
            assertTrue(File(reference.rectifiedPath).isFile)
            assertNotNull(reference.capture.sourceSha256)
            assertEquals(20.0,ReferenceMeasurement.length(reference.calibration,Point2(100.0,100.0),Point2(300.0,100.0)),.1)
            try { ReferenceMeasurement.length(reference.calibration,Point2(-1.0,100.0),Point2(300.0,100.0)); fail() } catch(_: IllegalArgumentException) { }
        } finally { directory.deleteRecursively() }
    }
    @Test fun liveMarkerCornersAndIndependentEvidenceDescribeActualPreview() {
        CvRuntime.initialize(); val image = fixture(); val gray = Mat()
        try {
            Imgproc.cvtColor(image,gray,Imgproc.COLOR_BGR2GRAY)
            val bytes = ByteArray(gray.rows()*gray.cols()); gray.get(0,0,bytes)
            val live = LiveQualityAnalyzer().analyze(bytes,gray.cols(),gray.rows())
            assertTrue(live.allMarkers); assertEquals(setOf(0,1,2,3),live.observations.map { it.id }.toSet())
            assertTrue(live.observations.all { o -> o.corners.size == 4 && o.corners.all { it.x in 0.0..gray.cols().toDouble() && it.y in 0.0..gray.rows().toDouble() } })
            assertTrue(live.focusReady); assertTrue(live.exposureReady)
            val blank = LiveQualityAnalyzer().analyze(ByteArray(640*480),640,480)
            assertFalse(blank.allMarkers); assertFalse(blank.focusReady); assertFalse(blank.exposureReady)
        } finally { image.release(); gray.release() }
    }

    @Test fun fineCalculationConfigurationCannotEnableImageAnalysis() = runBlocking {
        val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,"unsupported-fixture")
        try { AnalysisPipeline().analyze(AnalysisRequest("fixture","fixture",directory.path,"fixture","fixture",1,CalibrationProfile(printScaleVerified = true),DefaultFineConfiguration,MassAssumptions())) {}; fail() }
        catch(e: AnalysisFailure) { assertEquals(FailureCode.UNSUPPORTED,e.code) }
    }

}
