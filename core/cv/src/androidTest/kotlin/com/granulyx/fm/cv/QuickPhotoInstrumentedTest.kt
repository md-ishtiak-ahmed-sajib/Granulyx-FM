package com.granulyx.fm.cv

import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.model.*
import com.granulyx.fm.domain.ReportProtocolValidation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import java.io.File
import java.util.UUID

class QuickPhotoInstrumentedTest {
    private val profile=quickReferenceProfile().copy(printScaleVerified=true)
    private val region=SampleRegion(480.0,200.0,1720.0,1200.0,2200,1400)
    private fun fixture(name: String="synthetic-quick.jpg"): Mat {
        CvRuntime.initialize()
        val bitmap=InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { BitmapFactory.decodeStream(it) }
        return Mat().also { try { Utils.bitmapToMat(bitmap,it); Imgproc.cvtColor(it,it,Imgproc.COLOR_RGBA2BGR) } finally { bitmap.recycle() } }
    }
    private fun rejects(code: FailureCode, block: ()->Unit) { try { block(); fail("Invalid quick image accepted") } catch(e: AnalysisFailure) { assertEquals(e.message,code,e.code); assertTrue(e.action.isNotBlank()) } }
    @Test fun twoCardsKnownScaleAndPhysicalCircleMeasurements() {
        val image=fixture(); val roi=Mat()
        try {
            val c=ArucoCalibrationEngine().calibrate(image,profile,1.0,region)
            assertEquals(10.0,c.pixelsPerMm,.1); assertTrue(c.referenceDimensionError!! < .002); assertNull(c.heldOutErrorPx)
            val transform=matrix(c.imageToRoi)
            try { Imgproc.warpPerspective(image,roi,transform,Size(c.roiWidth.toDouble(),c.roiHeight.toDouble())) } finally { transform.release() }
            val measurements=OpenCvParticleSegmenter().segment(roi,c)
            assertEquals(3,measurements.particles.size); assertTrue(measurements.exclusions.isEmpty())
            measurements.particles.map { it.feretMinPx/c.pixelsPerMm }.sorted().zip(listOf(8.0,12.0,16.0)).forEach { (actual,expected) -> assertEquals(expected,actual,.4) }
        } finally { image.release();roi.release() }
    }
    @Test fun missingMarkersUnverifiedPrintAndMissingRegionReject() {
        val image=fixture()
        try {
            rejects(FailureCode.CALIBRATION) { ArucoCalibrationEngine().calibrate(image,profile.copy(printScaleVerified=false),1.0,region) }
            rejects(FailureCode.CALIBRATION) { ArucoCalibrationEngine().calibrate(image,profile,1.0) }
            Imgproc.rectangle(image,Point(1750.0,500.0),Point(2150.0,900.0),Scalar(240.0,240.0,240.0),-1)
            rejects(FailureCode.MARKER) { ArucoCalibrationEngine().calibrate(image,profile,1.0,region) }
        } finally { image.release() }
    }
    @Test fun independentDimensionCheckRejectsUnequalMarkerPrinting() {
        val image=fixture();val small=Mat();val large=Mat()
        try {
            image.submat(Rect(1800,550,300,300)).let { try { it.copyTo(small) } finally { it.release() } }
            Imgproc.rectangle(image,Point(1750.0,500.0),Point(2150.0,900.0),Scalar(240.0,240.0,240.0),-1)
            Imgproc.resize(small,large,Size(330.0,330.0))
            image.submat(Rect(1800,535,330,330)).let { try { large.copyTo(it) } finally { it.release() } }
            rejects(FailureCode.CALIBRATION) { ArucoCalibrationEngine().calibrate(image,profile,1.0,region) }
        } finally { image.release();small.release();large.release() }
    }
    @Test fun sourceResolutionNotUpsamplingAndAreaPlacementAreGated() {
        val image=fixture();val resized=Mat()
        try {
            rejects(FailureCode.CALIBRATION) { ArucoCalibrationEngine().calibrate(image,profile,1.0,region.copy(left=300.0)) }
            rejects(FailureCode.CALIBRATION) { ArucoCalibrationEngine().calibrate(image,profile,1.0,region.copy(left=1850.0,right=2190.0)) }
            Imgproc.resize(image,resized,Size(1100.0,700.0))
            rejects(FailureCode.RESOLUTION) { ArucoCalibrationEngine().calibrate(resized,profile,2.0,region) }
            val oversized=Mat(2800,4400,CvType.CV_8UC3,Scalar(240.0,240.0,240.0))
            try {
                val initial=oversized.submat(Rect(0,0,2200,1400));try { image.copyTo(initial) } finally { initial.release() }
                Imgproc.rectangle(oversized,Point(1750.0,500.0),Point(2150.0,900.0),Scalar(240.0,240.0,240.0),-1)
                val marker=image.submat(Rect(1800,550,300,300));val target=oversized.submat(Rect(3900,550,300,300))
                try { marker.copyTo(target) } finally { marker.release();target.release() }
                rejects(FailureCode.RESOLUTION) { ArucoCalibrationEngine().calibrate(oversized,profile,1.0,SampleRegion(480.0,200.0,3820.0,2600.0,4400,2800)) }
            } finally { oversized.release() }

        } finally { image.release();resized.release() }
    }
    @Test fun rotationAndKnownHomographyPreserveScale() {
        val image=fixture();val rotated=Mat();val warped=Mat();val h=matrix(listOf(.99,.006,5.0,-.006,.99,10.0,.000001,-.000001,1.0))
        try {
            Imgproc.warpPerspective(image,warped,h,image.size())
            Core.rotate(warped,rotated,Core.ROTATE_180)
            val c=ArucoCalibrationEngine().calibrate(rotated,profile,1.0,region)
            assertEquals(10.0,c.pixelsPerMm,.25); assertTrue(c.referenceDimensionError!! < .02)
        } finally { image.release();rotated.release();warped.release();h.release() }
    }
    @Test fun pipelineProducesAuditableCoarseReportAndRejectsSuppliedUnmarkedPhotos()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().context
        val directory=File(context.cacheDir,"quick-${UUID.randomUUID()}"); directory.mkdirs()
        try {
            context.assets.open("synthetic-quick.jpg").use { input -> File(directory,"original.jpg").outputStream().use { input.copyTo(it) } }
            val request=AnalysisRequest(UUID.randomUUID().toString(),"synthetic-only",directory.path,"fixture","fixture",1,profile,DefaultCoarseConfiguration,MassAssumptions(),sampleRegion=region,flatSurfaceConfirmed=true)
            val report=AnalysisPipeline().analyze(request) {}
            ReportProtocolValidation.validate(report)
            assertEquals(3,report.particles.size); assertNull(report.fm.fm); assertNull(report.distribution.bins.last().fraction)
            assertEquals(QUICK_ALGORITHM_VERSION,report.algorithmVersion)
            for(i in 1..3) {
                context.assets.open("unmarked-plate-$i.jpg").use { input -> File(directory,"original.jpg").outputStream().use { input.copyTo(it) } }
                try { AnalysisPipeline().analyze(request) {};fail("Unmarked photo produced a measurement") } catch(e: AnalysisFailure) { assertEquals(FailureCode.MARKER,e.code) }
            }
        } finally { directory.deleteRecursively() }
    }
    @Test fun largeRotatedSourceUsesBoundedDecodeAndCorruptInputRejects()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().context
        val directory=File(context.cacheDir,"quick-large-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val source=File(directory,"original.jpg")
            context.assets.open("synthetic-quick-large.jpg").use { input -> source.outputStream().use { input.copyTo(it) } }
            android.media.ExifInterface(source).apply { setAttribute(android.media.ExifInterface.TAG_ORIENTATION,"6");saveAttributes() }
            val area=SampleRegion(600.0,1440.0,3600.0,5160.0,4200,6600)
            val request=AnalysisRequest(UUID.randomUUID().toString(),"synthetic-large-only",directory.path,"fixture","fixture",1,profile,DefaultCoarseConfiguration,MassAssumptions(),sampleRegion=area,flatSurfaceConfirmed=true)
            val report=AnalysisPipeline().analyze(request) {}
            assertEquals(6600,report.capture.nativeWidth);assertEquals(4200,report.capture.nativeHeight);assertEquals(6,report.capture.exifOrientation)
            assertTrue(report.calibration.decodedWidth.toLong()*report.calibration.decodedHeight <= 16_000_000)
            assertEquals(3,report.particles.size);ReportProtocolValidation.validate(report)
            source.writeBytes(byteArrayOf(255.toByte(),216.toByte(),1,2,3))
            try { AnalysisPipeline().analyze(request) {};fail("Corrupt image accepted") } catch(e: AnalysisFailure) { assertEquals(FailureCode.IMAGE,e.code) }
        } finally { directory.deleteRecursively() }
    }

}

