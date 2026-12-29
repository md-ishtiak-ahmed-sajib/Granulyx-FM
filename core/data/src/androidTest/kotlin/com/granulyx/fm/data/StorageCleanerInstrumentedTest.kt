package com.granulyx.fm.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.model.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import java.io.*
import java.util.UUID
import java.util.zip.*

class StorageCleanerInstrumentedTest {
    private lateinit var root: File; private lateinit var cache: File; private lateinit var files: File
    private lateinit var database: GranulyxDatabase; private lateinit var drafts: DurableDrafts
    private val docs = FakeDocuments(); private lateinit var guard: StorageOperationGuard
    private var protected = CleanupProtection()
    @Before fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        root = File(context.cacheDir,"cleaner-tests-${UUID.randomUUID()}").apply { mkdirs() }
        cache = File(root,"cache").apply { mkdirs() }; files = File(root,"files").apply { mkdirs() }
        drafts = DurableDrafts(File(files,"drafts")); guard = StorageOperationGuard()
    }
    @After fun after() { database.close(); root.deleteRecursively() }
    private fun cleaner() = StorageCleanerService(cache,files,database,drafts,docs,guard,{ protected },{ 100_000_000_000L })
    private fun temporary(name: String = "file.jpg") = File(cache,"reference-capture/$name").apply { parentFile!!.mkdirs(); writeText("temporary") }
    private fun archive(version: Int = 1): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip -> zip.putNextEntry(ZipEntry("manifest.json")); zip.write(ReportJson.encodeToString(BackupManifest(version,emptyList(),emptyList(),emptyList(),emptyList())).toByteArray()); zip.closeEntry() }
        return out.toByteArray()
    }
    @Test fun scanCancelAndSelectionNeverDeleteSavedOrOpenFiles() = runBlocking {
        val temp = temporary(); val saved = File(files,"analyses/saved/accepted-mask.png").apply { parentFile!!.mkdirs(); writeText("saved") }
        val active = temporary("open.jpg"); protected = CleanupProtection(setOf(active.path))
        val service = cleaner(); val scan = service.scan(null)
        assertTrue(temp.exists()); assertTrue(saved.exists()); assertTrue(active.exists())
        assertEquals(1,scan.items.count { it.eligible })
        val item = scan.items.single { it.eligible }
        val result = service.deleteConfirmed(CleanupSelection(scan.id,setOf(item.id)))
        assertEquals(CleanupDisposition.DELETED,result.single().disposition)
        assertFalse(temp.exists()); assertTrue(saved.exists()); assertTrue(active.exists())
    }
    @Test fun changedFilesAndSymlinksCannotBeDeleted() = runBlocking {
        val temp = temporary(); val outside = File(root,"important.txt").apply { writeText("keep") }
        android.system.Os.symlink(outside.path,File(temp.parentFile,"link.jpg").path)
        val service = cleaner(); val scan = service.scan(null)
        assertTrue(scan.items.single { it.name == "link.jpg" }.unavailableReason != null)
        temp.writeText("changed after scan")
        val result = service.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single { it.name == temp.name }.id)))
        assertEquals(CleanupDisposition.SKIPPED,result.single().disposition)
        assertTrue(temp.exists()); assertEquals("keep",outside.readText())
    }
    @Test fun backupRetentionIncludesReadonlyNewestTiesAndUnknownDates() = runBlocking {
        docs.reportedSize = Long.MAX_VALUE
        docs.add("old",archive(),1); docs.add("new",archive(),2,false); docs.add("tie",archive(),2); docs.add("unknown",archive(),null)
        val service = cleaner(); val scan = service.scan("folder")
        assertEquals(listOf("old"),scan.items.filter { it.eligible }.map { it.name })
        assertEquals(archive().size.toLong(),scan.items.single { it.name == "old" }.bytes!!)
        assertFalse(File(files,"restore-staging").exists())
        service.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single { it.name == "old" }.id)))
        assertFalse(docs.values.containsKey("old")); assertTrue(docs.values.containsKey("new")); assertTrue(docs.values.containsKey("tie")); assertTrue(docs.values.containsKey("unknown"))
    }
    @Test fun backupChangedNewRetentionRevokedAndDeleteFailureAreHonest() = runBlocking {
        docs.add("old",archive(),1); docs.add("new",archive(),2)
        val service = cleaner(); val scan = service.scan("folder"); val item = scan.items.single { it.name == "old" }
        docs.values["old"] = docs.values.getValue("old").copy(modified = 3)
        assertEquals(CleanupDisposition.SKIPPED,service.deleteConfirmed(CleanupSelection(scan.id,setOf(item.id))).single().disposition)
        docs.values["old"] = docs.values.getValue("old").copy(modified = 1)
        val next = service.scan("folder"); docs.failDelete = true
        assertEquals(CleanupDisposition.FAILED,service.deleteConfirmed(CleanupSelection(next.id,setOf(item.id))).single().disposition)
        assertTrue(docs.values.containsKey("old"))
        val third = service.scan("folder"); docs.revoked = true
        val result = service.deleteConfirmed(CleanupSelection(third.id,setOf(item.id)))
        assertNotEquals(CleanupDisposition.DELETED,result.single().disposition)
    }
    @Test fun recoveredDraftUsesWholeSessionButOpenDraftStays() = runBlocking {
        val id = UUID.randomUUID().toString(); val directory = drafts.directory(id).apply { mkdirs() }; File(directory,"original.partial.jpg").writeText("partial")
        drafts.put(DraftSession(id,AnalysisRequest(id,"Test sample",directory.path,"test","test",1,CalibrationProfile(),DefaultCoarseConfiguration,MassAssumptions()),DraftPhase.CAPTURE_PENDING))
        protected = CleanupProtection(openDraftId = id)
        assertFalse(cleaner().scan(null).items.single { it.category == CleanupCategory.DRAFT }.eligible)
        protected = CleanupProtection()
        val service = cleaner(); val scan = service.scan(null); val item = scan.items.single { it.category == CleanupCategory.DRAFT }
        assertTrue(item.bytes!! > 0)
        service.deleteConfirmed(CleanupSelection(scan.id,setOf(item.id)))
        assertNull(drafts.current()); assertFalse(directory.exists())
    }
    @Test fun damagedJournalAndAbandonedStagingRequireExplicitSelection() = runBlocking {
        val id = UUID.randomUUID().toString(); drafts.directory(id).apply { mkdirs(); File(this,"original.jpg").writeText("bad") }
        File(drafts.root,"active.json").writeText("damaged")
        val stage = File(files,"restore-staging/${UUID.randomUUID()}").apply { mkdirs(); File(this,"mask.png").writeText("unused") }
        val service = cleaner(); val scan = service.scan(null)
        assertTrue(stage.exists()); assertTrue(File(drafts.root,"active.json").exists())
        val result = service.deleteConfirmed(CleanupSelection(scan.id,scan.items.filter { it.eligible }.map { it.id }.toSet()))
        assertTrue(result.all { it.disposition == CleanupDisposition.DELETED }); assertNull(drafts.current()); assertFalse(stage.exists())
    }
    @Test fun sharedGuardAndStopPreventUnconsentedWork() = runBlocking {
        temporary("a.jpg"); temporary("b.jpg"); val service = cleaner(); val scan = service.scan(null)
        guard.operation().use { assertTrue(runCatching { service.deleteConfirmed(CleanupSelection(scan.id,scan.items.map { it.id }.toSet())) }.isFailure) }
        guard.cleanup().use { assertTrue(runCatching { guard.operation() }.isFailure) }
        val result = service.deleteConfirmed(CleanupSelection(scan.id,scan.items.map { it.id }.toSet()),{ true })
        assertTrue(result.all { it.disposition == CleanupDisposition.SKIPPED }); assertTrue(temporary("a.jpg").exists())
    }
    @Test fun stopAfterOneItemKeepsTheRestAndScanCannotBeReused() = runBlocking {
        val a = temporary("a.jpg"); val b = temporary("b.jpg")
        val service = cleaner(); val scan = service.scan(null)
        var completed = 0
        val selection = CleanupSelection(scan.id,scan.items.map { it.id }.toSet())
        val outcomes = service.deleteConfirmed(selection,{ completed++ > 0 })
        assertEquals(1,outcomes.count { it.disposition == CleanupDisposition.DELETED })
        assertEquals(1,outcomes.count { it.disposition == CleanupDisposition.SKIPPED })
        assertEquals(1,listOf(a,b).count { it.exists() })
        assertTrue(runCatching { service.deleteConfirmed(selection) }.isFailure)
        guard.operation().close()
    }
    @Test fun storedPhotographReferencesProtectTemporaryStagingAndDraftRoots() = runBlocking {
        val temporary = temporary()
        val stage = File(files,"analyses/${UUID.randomUUID()}-pending").apply { mkdirs() }
        val original = File(stage,"original.jpg").apply { writeText("legacy original") }
        val id = UUID.randomUUID().toString(); val directory = drafts.directory(id).apply { mkdirs() }
        val draftPhoto = File(directory,"original.partial.jpg").apply { writeText("linked original") }
        drafts.put(DraftSession(id,AnalysisRequest(id,"Test sample",directory.path,"test","test",1,CalibrationProfile(),DefaultCoarseConfiguration,MassAssumptions()),DraftPhase.CAPTURE_PENDING))
        listOf(temporary,original,draftPhoto).forEachIndexed { index,file -> database.analysisDao().legacyImage(ImageEntity(id = index+1L,analysisId = 1,imagePath = file.path)) }
        val scan = cleaner().scan(null)
        assertTrue(scan.items.isNotEmpty()); assertTrue(scan.items.none { it.eligible })
        RoomAnalysisRepository(database,File(files,"analyses")).recover()
        drafts.reconcile(setOf(id),listOf(draftPhoto.path))
        assertTrue(temporary.exists()); assertTrue(original.exists()); assertTrue(draftPhoto.exists()); assertNotNull(drafts.current())
    }
    @Test fun interruptionNeverResumesAndInvalidArchiveIsNotSelectable() = runBlocking {
        docs.add("old",archive(),1); docs.add("new",archive(),2); docs.add("unknown-format",archive(2),3)
        val service = cleaner(); val scan = service.scan("folder")
        assertFalse(scan.items.single { it.name == "unknown-format" }.eligible)
        docs.interrupt = true
        val selected = scan.items.single { it.name == "old" }
        assertTrue(runCatching { service.deleteConfirmed(CleanupSelection(scan.id,setOf(selected.id))) }.exceptionOrNull() is CancellationException)
        docs.interrupt = false
        val newService = cleaner(); val outcomes = newService.interruptedOutcomes()
        assertEquals(CleanupDisposition.UNKNOWN,outcomes.single().disposition)
        newService.scan("folder"); assertTrue(docs.values.containsKey("old"))
    }
    private class FakeDocuments : BackupDocuments {
        data class Entry(val bytes: ByteArray,val modified: Long?,val deletable: Boolean)
        val values = linkedMapOf<String,Entry>(); var revoked = false; var failDelete = false; var interrupt = false; var reportedSize: Long? = null
        fun add(key: String,bytes: ByteArray,modified: Long?,deletable: Boolean = true) { values[key] = Entry(bytes,modified,deletable) }
        override fun list(folder: String): List<BackupDocument> { if(revoked) throw SecurityException("Access revoked"); return values.map { (key,value) -> BackupDocument(key,key,reportedSize ?: value.bytes.size.toLong(),value.modified,value.deletable) } }
        override fun open(key: String) = ByteArrayInputStream(values.getValue(key).bytes)
        override fun exists(key: String) = key in values
        override fun delete(key: String): Boolean { if(interrupt) throw CancellationException("Simulated process interruption"); if(failDelete) return false; return values.remove(key) != null }
    }
}
