package com.granulyx.fm.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import com.granulyx.fm.model.*
import com.granulyx.fm.domain.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.*

@RunWith(AndroidJUnit4::class)
class ResearchStoreInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: GranulyxDatabase; private lateinit var root: File; private lateinit var store: ResearchStore
    @Before fun before() { database = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build(); root = File(context.cacheDir,"research-tests-${UUID.randomUUID()}").apply { mkdirs() }; store = ResearchStore(database) }
    @After fun after() { database.close(); root.deleteRecursively() }
    private fun sample() = SampleRecord(UUID.randomUUID().toString(),ResearchStore.DEFAULT_PROJECT,"Sample-01",1)
    private fun report(sample: SampleRecord): AnalysisResult {
        val identity = listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val calibration = CalibrationResult(CalibrationProfile(printScaleVerified = true),emptyList(),identity,identity,10.0,10.0,.1,1.0,2970,2100,1800,1100)
        val d = GradationCalculator.fromMasses(DefaultCoarseConfiguration,listOf(.1,.2,.3,.4,null),Coverage.VISIBLE_COARSE_ONLY)
        val hash = MessageDigest.getInstance("SHA-256").digest(byteArrayOf(1,2,3)).joinToString("") { "%02x".format(it) }
        return AnalysisResult(UUID.randomUUID().toString(),sample.label,CaptureMetadata(2970,2100,1,"fixture","fixture",123,hash),calibration,emptyList(),emptyList(),d,GradationCalculator.rows(d),FinenessModulusCalculator().calculate(d),DiagnosticDistributions(emptyList(),emptyList(),emptyList()),QualityEvidence(99.0,100.0,.1,emptyList()),MassAssumptions(),provenance = RunProvenance(sample.id,sample.projectId,UUID.randomUUID().toString(),456,"fixture"))
    }
    @Test fun sampleIdentityLocksAndNotesRemainEditable() = runBlocking {
        store.initialize(); val s = sample(); store.saveSample(s); store.lockSample(s.id)
        try { store.saveSample(s.copy(label = "different",locked = true)); fail() } catch(_: IllegalArgumentException) { }
        store.saveSample(s.copy(locked = true,notes = SpecimenNotes(text = "new note")))
        assertEquals("new note",store.observeSamples().first().single().notes.text)
        try { store.saveSample(s.copy(id = UUID.randomUUID().toString())); fail() } catch(_: IllegalArgumentException) { }
    }
    @Test fun durableJournalSurvivesNewRepositoryAndSavedCleanup() = runBlocking {
        val drafts = DurableDrafts(File(root,"drafts")); val id = UUID.randomUUID().toString(); val directory = drafts.directory(id).apply { mkdirs() }
        val request = AnalysisRequest(id,"sample",directory.path,"device","camera",123,CalibrationProfile(),DefaultCoarseConfiguration,MassAssumptions())
        val session = DraftSession(id,request,DraftPhase.PROCESSING); drafts.put(session)
        assertEquals(session,DurableDrafts(drafts.root).current())
        drafts.reconcile(emptySet()); assertTrue(directory.exists())
        drafts.reconcile(setOf(id)); assertNull(drafts.current()); assertFalse(directory.exists())
    }
    @Test fun labAndVerificationAreImmutableAndReportsRoundTrip() = runBlocking {
        store.initialize(); val s = sample(); store.saveSample(s)
        val lab = LaboratoryRecord(UUID.randomUUID().toString(),s.id,DefaultCoarseConfiguration,listOf(.1,.2,.3,.4,0.0),1,"fixture",true)
        store.saveLaboratory(lab)
        try { store.saveLaboratory(lab.copy(source = "changed")); fail() } catch(_: IllegalArgumentException) { }
        val v = TrayVerification(UUID.randomUUID().toString(),"Tray-01",CalibrationProfile(),1,100.0,List(8) { 30.0 },true)
        store.saveVerification(v); assertEquals(v,store.observeVerifications().first().single())
        val r = report(s); val stage = File(root,"stage").apply { mkdirs(); r.imageFiles.forEach { File(this,it).writeBytes(byteArrayOf(1,2,3)) } }
        val repo = RoomAnalysisRepository(database,File(root,"reports")); repo.save(r,stage.path)
        assertEquals(r,repo.get(r.id)!!.report); assertEquals(r.provenance!!.captureId,database.analysisDao().links().single().captureId)
    }
    @Test fun backupRoundTripDuplicateAndConflictPreserveLibrary() = runBlocking {
        store.initialize(); val s = sample(); store.saveSample(s)
        val r = report(s); val reportRoot = File(root,"reports"); val repo = RoomAnalysisRepository(database,reportRoot)
        val stage = File(root,"stage").apply { mkdirs(); r.imageFiles.forEach { File(this,it).writeBytes(byteArrayOf(1,2,3)) } }; repo.save(r,stage.path)
        store.saveLaboratory(LaboratoryRecord(UUID.randomUUID().toString(),s.id,DefaultCoarseConfiguration,listOf(.1,.2,.3,.4,0.0),1,"fixture",true))
        val referenceId = UUID.randomUUID().toString(); val referencePath = "$referenceId/original.jpg"
        File(root,"refs/$referencePath").apply { parentFile!!.mkdirs(); writeBytes(byteArrayOf(1,2,3)) }
        val reference = ReferenceCheck(20.0,20.0,referencePath,r.calibration,r.capture,Point2(100.0,100.0),Point2(300.0,100.0))
        store.saveVerification(TrayVerification(UUID.randomUUID().toString(),"Tray-01",CalibrationProfile(),1,100.0,List(8) { 30.0 },true,reference = reference))
        val service = BackupService(database,reportRoot,File(root,"refs"),File(root,"restore")); val bytes = ByteArrayOutputStream()
        service.export(bytes,ScientificProfileSnapshot(CalibrationProfile(),MassAssumptions(),DefaultCoarseConfiguration))
        val second = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        try {
            ResearchStore(second).initialize()
            val targetRoot = File(root,"second-reports"); val target = BackupService(second,targetRoot,File(root,"second-refs"),File(root,"second-stage"))
            val preview = target.preview(ByteArrayInputStream(bytes.toByteArray())); assertTrue(preview.conflicts.isEmpty()); target.restore(preview)
            assertEquals(r,RoomAnalysisRepository(second,targetRoot).get(r.id)!!.report)
            assertArrayEquals(byteArrayOf(1,2,3),File(root,"second-refs/$referencePath").readBytes())
            val duplicate = target.preview(ByteArrayInputStream(bytes.toByteArray())); assertEquals(0,duplicate.additions); assertTrue(duplicate.conflicts.isEmpty()); target.restore(duplicate)
            ResearchStore(second).saveSample(s.copy(notes = SpecimenNotes(text = "changed")))
            val conflict = target.preview(ByteArrayInputStream(bytes.toByteArray())); assertFalse(conflict.conflicts.isEmpty())
            try { target.restore(conflict); fail() } catch(_: IllegalArgumentException) { }
            assertEquals("changed",ResearchStore(second).observeSamples().first().single().notes.text)
        } finally { second.close() }
    }
    @Test fun unsafeArchiveEntryNeverPublishes() = runBlocking {
        val out = ByteArrayOutputStream()
        val manifest = BackupManifest(reports = emptyList(),records = emptyList(),links = emptyList(),files = emptyList())
        ZipOutputStream(out).use { zip -> zip.putNextEntry(ZipEntry("manifest.json")); zip.write(ReportJson.encodeToString(manifest).toByteArray()); zip.closeEntry(); zip.putNextEntry(ZipEntry("../escape.jpg")); zip.write(byteArrayOf(1)); zip.closeEntry() }
        try { BackupService(database,File(root,"reports"),File(root,"refs"),File(root,"stage")).preview(ByteArrayInputStream(out.toByteArray())); fail() } catch(_: IllegalStateException) { }
        assertTrue(database.analysisDao().reports().isEmpty()); assertFalse(File(root,"escape.jpg").exists())
    }
    @Test fun corruptJournalPreservesPhotographUntilExplicitDiscard() = runBlocking {
        val drafts = DurableDrafts(File(root,"drafts")); val directory = drafts.directory(UUID.randomUUID().toString()).apply { mkdirs() }
        val photograph = File(directory,"original.jpg").apply { writeBytes(byteArrayOf(1,2,3)) }
        File(drafts.root,"active.json").writeText("{corrupted")
        try { drafts.reconcile(emptySet()); fail() } catch(_: Exception) { }
        assertTrue(photograph.isFile)
        drafts.discardUnreadable(); assertNull(drafts.current()); assertFalse(directory.exists())
    }
    @Test fun staleRestoreFilesAreRemovedWithoutDeletingCommittedReference() = runBlocking {
        store.initialize()
        val refs = File(root,"refs"); val staging = File(root,"restore")
        val stage = File(staging,UUID.randomUUID().toString()).apply { mkdirs() }; File(stage,"partial").writeText("unfinished")
        val orphan = File(refs,UUID.randomUUID().toString()).apply { mkdirs() }; File(orphan,"original.jpg").writeBytes(byteArrayOf(1))
        BackupService(database,File(root,"reports"),refs,staging).recover()
        assertFalse(stage.exists()); assertFalse(orphan.exists())
    }
    @Test fun modifiedOriginalCannotBeExportedAsUnchangedProvenance() = runBlocking {
        store.initialize(); val s = sample(); store.saveSample(s); val r = report(s)
        val reportRoot = File(root,"reports"); val repo = RoomAnalysisRepository(database,reportRoot)
        val stage = File(root,"stage").apply { mkdirs(); r.imageFiles.forEach { File(this,it).writeBytes(byteArrayOf(1,2,3)) } }
        repo.save(r,stage.path); File(repo.directory(r.id),"original.jpg").writeBytes(byteArrayOf(9))
        try { BackupService(database,reportRoot,File(root,"refs"),File(root,"restore")).export(ByteArrayOutputStream(),ScientificProfileSnapshot(CalibrationProfile(),MassAssumptions(),DefaultCoarseConfiguration)); fail() } catch(_: IllegalArgumentException) { }
        assertNotNull(repo.get(r.id)); assertEquals(r.capture.sourceSha256,repo.get(r.id)!!.report!!.capture.sourceSha256)
    }

    @Test fun legacyBackupPreservesRawRowsAndImagesWithoutAccuracyClaims() = runBlocking {
        val legacy = AnalysisEntity(1,123,"COARSE_AGGREGATE",2.5,.5,"old",null,"old-device",100,100,0.0,"unknown")
        val photograph = File(root,"legacy-photo.jpg").apply { writeBytes(byteArrayOf(1,2,3)) }
        val image = ImageEntity(1,1,photograph.path)
        val sieve = SieveResultEntity(1,1,4.75,1.0,100.0,100.0,0.0)
        database.analysisDao().legacy(legacy); database.analysisDao().legacyImage(image); database.analysisDao().legacySieve(sieve)
        val service = BackupService(database,File(root,"reports"),File(root,"refs"),File(root,"restore")); val bytes = ByteArrayOutputStream()
        service.export(bytes,ScientificProfileSnapshot(CalibrationProfile(),MassAssumptions(),DefaultCoarseConfiguration))
        val second = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        try {
            val targetRoot = File(root,"second-reports"); val target = BackupService(second,targetRoot,File(root,"second-refs"),File(root,"second-stage"))
            target.restore(target.preview(ByteArrayInputStream(bytes.toByteArray())))
            assertEquals(legacy,second.analysisDao().legacy(1)); assertEquals(image,second.analysisDao().legacyImages().single())
            assertEquals(sieve,second.analysisDao().legacySieves().single()); assertArrayEquals(photograph.readBytes(),File(targetRoot,"legacy-1/image-1.jpg").readBytes())
            val repo = RoomAnalysisRepository(second,targetRoot); repo.recover(); assertTrue(File(targetRoot,"legacy-1/image-1.jpg").isFile)
            assertNull(repo.get("legacy-1")!!.report); assertNull(repo.get("legacy-1")!!.summary.fm)
            val duplicate = target.preview(ByteArrayInputStream(bytes.toByteArray())); assertEquals(0,duplicate.additions); assertTrue(duplicate.conflicts.isEmpty()); target.dismiss(duplicate)
            // A second backup reads the portable image, even when the historical path is gone.
            photograph.delete(); target.export(ByteArrayOutputStream(),ScientificProfileSnapshot(CalibrationProfile(),MassAssumptions(),DefaultCoarseConfiguration))
        } finally { second.close() }
    }

}
