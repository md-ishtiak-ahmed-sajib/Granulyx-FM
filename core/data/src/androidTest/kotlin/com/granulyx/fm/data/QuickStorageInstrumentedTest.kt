package com.granulyx.fm.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.model.*
import com.granulyx.fm.domain.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import java.io.*
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.*

class QuickStorageInstrumentedTest {
    private val context=InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: GranulyxDatabase
    private lateinit var root: File
    @Before fun before() { database=Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build();root=File(context.filesDir,"quick-storage-test-${UUID.randomUUID()}").apply { mkdirs() } }
    @After fun after() { database.close();require(root.canonicalFile.parentFile == context.filesDir.canonicalFile);root.deleteRecursively() }
    private fun report(): AnalysisResult {
        val h=listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val region=SampleRegion(500.0,200.0,1700.0,1200.0,2200,1400)
        val calibration=CalibrationResult(quickReferenceProfile().copy(printScaleVerified=true),listOf(10,11).map { MarkerObservation(it,listOf(Point2(10.0,10.0),Point2(310.0,10.0),Point2(310.0,310.0),Point2(10.0,310.0))) },h,h,10.0,10.0,null,1.0,2200,1400,1200,1000,referenceDimensionError=.001,sampleRegion=region,samplePolygonRoiPx=listOf(Point2(0.0,0.0),Point2(1200.0,0.0),Point2(1200.0,1000.0),Point2(0.0,1000.0)))
        val distribution=GradationCalculator.fromMasses(DefaultCoarseConfiguration,listOf(.1,.2,.3,.4,null),Coverage.VISIBLE_COARSE_ONLY)
        val hash=MessageDigest.getInstance("SHA-256").digest(byteArrayOf(1,2,3)).joinToString("") { "%02x".format(it) }
        return AnalysisResult(UUID.randomUUID().toString(),"synthetic-quick",CaptureMetadata(2200,1400,1,"import","Unknown",0,hash,AcquisitionSource.IMPORT,false),calibration,emptyList(),emptyList(),distribution,GradationCalculator.rows(distribution),FinenessModulusCalculator().calculate(distribution),DiagnosticDistributions(emptyList(),emptyList(),emptyList()),QualityEvidence(100.0,120.0,.1,emptyList()),MassAssumptions(),algorithmVersion=QUICK_ALGORITHM_VERSION,flatSurfaceConfirmed=true)
    }
    @Test fun schemaFourReportAndBackupRoundTripRetainQuickMetadata()=runBlocking {
        val store=ResearchStore(database);store.initialize()
        val report=report();val reports=File(root,"reports");val repository=RoomAnalysisRepository(database,reports)
        val stage=File(root,"stage").apply { mkdirs(); report.imageFiles.forEach { File(this,it).writeBytes(byteArrayOf(1,2,3)) } }
        repository.save(report,stage.path);repository.save(report,stage.path)
        assertEquals(report,repository.get(report.id)!!.report)
        val service=BackupService(database,reports,File(root,"references"),File(root,"restore"))
        val bytes=ByteArrayOutputStream();service.export(bytes,ScientificProfileSnapshot(CalibrationProfile(),MassAssumptions(),DefaultCoarseConfiguration,quickReferenceProfile()))
        val verified=BackupArchiveVerifier.verify(ByteArrayInputStream(bytes.toByteArray()))
        assertEquals(2,verified.manifest.version);assertFalse(File(root,"restore").exists())
        try { BackupArchiveVerifier.validate(verified.manifest.copy(version=1));fail("New report mislabeled as legacy backup") } catch(_: IllegalArgumentException) {}
        val second=Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        try {
            val secondRoot=File(root,"second");val restored=BackupService(second,File(secondRoot,"reports"),File(secondRoot,"refs"),File(secondRoot,"restore"))
            val preview=restored.preview(ByteArrayInputStream(bytes.toByteArray()));restored.restore(preview)
            assertEquals(report,RoomAnalysisRepository(second,File(secondRoot,"reports")).get(report.id)!!.report)
        } finally { second.close() }
    }
    @Test fun legacyBackupAndRegionPendingJournalRemainReadable()=runBlocking {
        val out=ByteArrayOutputStream()
        val manifest=BackupManifest(1,emptyList(),emptyList(),emptyList(),emptyList())
        ZipOutputStream(out).use { zip -> zip.putNextEntry(ZipEntry("manifest.json"));zip.write(ReportJson.encodeToString(manifest).toByteArray());zip.closeEntry() }
        assertEquals(1,BackupArchiveVerifier.verify(ByteArrayInputStream(out.toByteArray())).manifest.version)
        val drafts=DurableDrafts(File(root,"drafts"));val id=UUID.randomUUID().toString();val directory=drafts.directory(id).apply { mkdirs() }
        File(directory,"original.jpg").writeBytes(byteArrayOf(1,2,3))
        val r=report();val request=AnalysisRequest(id,r.sampleId,directory.path,r.capture.device,"import",0,r.calibration.profile,DefaultCoarseConfiguration,r.assumptions,originalCapture=r.capture,flatSurfaceConfirmed=true)
        val pending=DraftSession(id,request,DraftPhase.REGION_PENDING)
        drafts.put(pending);drafts.reconcile(emptySet());assertEquals(pending,drafts.current());assertTrue(File(directory,"original.jpg").exists())
    }
}
