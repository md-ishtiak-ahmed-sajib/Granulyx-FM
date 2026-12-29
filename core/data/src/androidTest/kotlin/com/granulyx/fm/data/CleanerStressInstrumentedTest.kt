package com.granulyx.fm.data

import android.provider.DocumentsContract
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.model.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.zip.*

class CleanerStressInstrumentedTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val provider get() = File(context.filesDir,"cleaner-stress-documents")
    private val tree get() = DocumentsContract.buildTreeDocumentUri("com.granulyx.fm.data.test.stress","root").toString()
    private lateinit var root: File
    private lateinit var db: GranulyxDatabase
    private fun service() = StorageCleanerService(File(root,"cache").apply { mkdirs() }, File(root,"files").apply { mkdirs() },db,
        DurableDrafts(File(root,"files/drafts")),SafBackupDocuments(context.contentResolver),StorageOperationGuard(),{ CleanupProtection() })
    private fun temporary() = File(root,"cache/reference-capture/remaining.jpg").apply { parentFile!!.mkdirs(); writeText("owned fixture") }
    private fun archive(name: String, age: Int) {
        val f = File(provider,name)
        ZipOutputStream(f.outputStream()).use { zip -> zip.putNextEntry(ZipEntry("manifest.json")); zip.write(ReportJson.encodeToString(BackupManifest(1,emptyList(),emptyList(),emptyList(),emptyList())).toByteArray()); zip.closeEntry() }
        check(f.setLastModified(System.currentTimeMillis()-age*86400000L))
    }
    @Before fun before() {
        instrumentation.uiAutomation.adoptShellPermissionIdentity("android.permission.MANAGE_DOCUMENTS")
        db = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        root = File(context.filesDir,"cleaner-stress-${UUID.randomUUID()}").apply { mkdirs() }
        provider.deleteRecursively(); provider.mkdirs()
        archive("old.zip",40); archive("new.zip",1)
    }
    @After fun after() { db.close(); root.deleteRecursively(); provider.deleteRecursively(); instrumentation.uiAutomation.dropShellPermissionIdentity() }
    @Test fun realProviderMissingMetadataReadonlyNestedAndFailure() = runBlocking {
        archive("readonly.zip",41); archive("unknown.zip",42); archive("fail.zip",43)
        File(provider,"corrupt.zip").writeText("not a backup")
        File(provider,"nested").mkdirs(); File(provider,"nested/personal.zip").writeText("must not traverse")
        val cleaner = service(); val scan = cleaner.scan(tree)
        assertEquals(6,scan.items.size)
        assertFalse(scan.items.single { it.name == "readonly.zip" }.eligible)
        assertFalse(scan.items.single { it.name == "unknown.zip" }.eligible)
        assertFalse(scan.items.single { it.name == "corrupt.zip" }.eligible)
        assertTrue(scan.items.single { it.name == "old.zip" }.bytes!! > 0)
        val outcome = cleaner.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single { it.name == "fail.zip" }.id))).single()
        assertEquals(CleanupDisposition.FAILED,outcome.disposition)
        assertTrue(File(provider,"fail.zip").exists()); assertTrue(File(provider,"new.zip").exists()); assertTrue(File(provider,"nested/personal.zip").exists())
        assertFalse(File(root,"files/restore-staging").exists())
    }
    @Test fun providerLosingFolderAfterDeleteNeverClaimsSuccess() = runBlocking {
        File(provider,"mode.txt").writeText("lose-folder")
        val cleaner = service(); val scan = cleaner.scan(tree)
        val result = cleaner.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single { it.name == "old.zip" }.id))).single()
        assertEquals(CleanupDisposition.FAILED,result.disposition)
        assertNull(result.bytes); assertTrue(File(provider,"new.zip").exists())
    }
    @Test fun providerAccessLostBetweenScanAndDeleteProtectsEveryBackup() = runBlocking {
        val cleaner = service(); val scan = cleaner.scan(tree)
        File(provider,"mode.txt").writeText("revoked")
        val result = cleaner.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single { it.name == "old.zip" }.id))).single()
        assertNotEquals(CleanupDisposition.DELETED,result.disposition)
        assertTrue(File(provider,"old.zip").exists()); assertTrue(File(provider,"new.zip").exists())
    }
    @Test fun journalCreationFailureStopsBeforeFirstDeletion() = runBlocking {
        val file = temporary(); val cleaner = service(); val scan = cleaner.scan(null)
        File(root,"files/cleaner-state").writeText("not a directory")
        assertTrue(runCatching { cleaner.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single().id))) }.isFailure)
        assertTrue(file.exists())
        File(root,"files/cleaner-state").delete()
        assertEquals(CleanupDisposition.DELETED,cleaner.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single().id))).single().disposition)
    }
    @Test fun invalidJournalDestinationRejectsDeletionWithoutFillingUserStorage() = runBlocking {
        val file = temporary(); val cleaner = service(); val scan = cleaner.scan(null)
        val stateDir = File(root,"files/cleaner-state").apply { mkdirs() }
        val link = File(stateDir,"last-operation.json.new")
        android.system.Os.symlink("/dev/full",link.path)
        try {
            val failure = runCatching { cleaner.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single().id))) }.exceptionOrNull()
            assertNotNull(failure); assertTrue(file.exists())
            assertTrue("Unsafe journal links must be rejected before writing: $failure",failure is IllegalArgumentException && failure.message.orEmpty().contains("Symbolic"))
        } finally { link.delete() }
    }
}

class CleanerFullStorageInstrumentedTest {
    @Test fun spaceLostAfterRemovalKeepsUnconfirmedJournal() = runBlocking {
        Assume.assumeTrue("Only the owned emulator's isolated full filesystem",InstrumentationRegistry.getArguments().getString("cleanerFullFilesystem") == "owned-avd")
        assertTrue(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val full = File(context.filesDir,"cleaner-full-journal")
        assertTrue(File(full,"owned-avd").isFile)
        File(full,"reserved").delete()
        val cache = File(context.cacheDir,"cleaner-enospc-after-${UUID.randomUUID()}").apply { mkdirs() }
        val db = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        val output = java.io.ByteArrayOutputStream()
        ZipOutputStream(output).use { zip -> zip.putNextEntry(ZipEntry("manifest.json")); zip.write(ReportJson.encodeToString(BackupManifest(1,emptyList(),emptyList(),emptyList(),emptyList())).toByteArray()); zip.closeEntry() }
        val archive = output.toByteArray()
        listOf("old","new").forEach { File(cache,"$it.zip").writeBytes(archive) }
        fun remaining() = setOf("old","new").filter { File(cache,"$it.zip").exists() }.toSet()
        val docs = object : BackupDocuments {
            override fun list(folder: String) = remaining().map { BackupDocument(it,it,archive.size.toLong(),if(it == "old") 1L else 2L,true) }
            override fun open(key: String) = File(cache,"$key.zip").inputStream()
            override fun exists(key: String) = key in remaining()
            override fun delete(key: String): Boolean {
                assertEquals("old",key); check(File(cache,"old.zip").delete())
                val failure = runCatching { File(full,"reserved").outputStream().use { stream -> while(true) stream.write(ByteArray(4096)) } }.exceptionOrNull()
                assertTrue("Expected real bounded-filesystem ENOSPC",failure is IOException && failure.message.orEmpty().contains("ENOSPC"))
                return true
            }
        }
        fun cleaner() = StorageCleanerService(cache,full,db,DurableDrafts(File(full,"drafts")),docs,StorageOperationGuard(),{ CleanupProtection() })
        try {
            val service = cleaner(); val scan = service.scan("owned-fixture")
            assertTrue(runCatching { service.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single { it.name == "old" }.id))) }.isFailure)
            assertEquals(setOf("new"),remaining())
            val recovered = cleaner(); val outcomes = recovered.interruptedOutcomes()
            assertEquals(1,outcomes.size); assertEquals(CleanupDisposition.UNKNOWN,outcomes.single().disposition); assertNull(outcomes.single().bytes)
            recovered.scan("owned-fixture"); assertEquals(setOf("new"),remaining())
        } finally {
            db.close(); cache.deleteRecursively(); File(full,"reserved").delete()
            listOf("last-operation.json","last-operation.json.new","last-operation.json.bak").forEach { File(full,"cleaner-state/$it").delete() }
            // The following test starts with the same owned filesystem full.
            runCatching { File(full,"reserved").outputStream().use { stream -> while(true) stream.write(ByteArray(4096)) } }
        }
    }
    @Test fun fullOwnedFilesystemStopsBeforeDeletion() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        Assume.assumeTrue("Only the owned emulator's isolated full filesystem",args.getString("cleanerFullFilesystem") == "owned-avd")
        assertTrue(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val full = File(context.filesDir,"cleaner-full-journal")
        assertTrue(File(full,"owned-avd").isFile && File(full,"cleaner-state").isDirectory)
        val cache = File(context.cacheDir,"cleaner-enospc-${UUID.randomUUID()}").apply { mkdirs() }
        val file = File(cache,"reference-capture/keep.jpg").apply { parentFile!!.mkdirs(); writeText("owned test") }
        val db = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        try {
            val cleaner = StorageCleanerService(cache,full,db,DurableDrafts(File(full,"drafts")),SafBackupDocuments(context.contentResolver),StorageOperationGuard(),{ CleanupProtection() })
            val scan = cleaner.scan(null); assertEquals(1,scan.items.size)
            val failure = runCatching { cleaner.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single().id))) }.exceptionOrNull()
            assertNotNull(failure); assertTrue(file.exists())
            val messages = generateSequence(failure) { it.cause }.map { it.message.orEmpty() }.joinToString(" ")
            assertTrue("Expected real ENOSPC, got $messages",messages.contains("ENOSPC"))
            assertTrue(cleaner.interruptedOutcomes().isEmpty())
        } finally { db.close(); cache.deleteRecursively() }
    }
}

/** Seed/check invocations surround a force-stop or owned-AVD reboot, not a simulated exception. */
class CleanerProcessInstrumentedTest {
    @Test fun interruptionProbe(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val action = args.getString("cleanerProcessAction")
        Assume.assumeTrue("Run through the explicit process harness",action != null)
        val token = requireNotNull(args.getString("cleanerProcessToken")); UUID.fromString(token)
        val instrumentation = InstrumentationRegistry.getInstrumentation(); val context = instrumentation.targetContext
        instrumentation.uiAutomation.adoptShellPermissionIdentity("android.permission.MANAGE_DOCUMENTS")
        val root = File(context.filesDir,"cleaner-process-$token")
        val provider = File(context.filesDir,"cleaner-stress-documents")
        val db = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        val files = File(root,"files").apply { mkdirs() }; val cache = File(root,"cache").apply { mkdirs() }
        val docs = SafBackupDocuments(context.contentResolver)
        val cleaner = StorageCleanerService(cache,files,db,DurableDrafts(File(files,"drafts")),docs,StorageOperationGuard(),{ CleanupProtection() })
        val tree = DocumentsContract.buildTreeDocumentUri("com.granulyx.fm.data.test.stress","root").toString()
        try {
            if(action == "seed") {
                check(!File(root,"owned").exists()); File(root,"owned").writeText(token)
                provider.deleteRecursively(); provider.mkdirs()
                for((name,age) in listOf("old.zip" to 40,"new.zip" to 1)) {
                    ZipOutputStream(File(provider,name).outputStream()).use { zip -> zip.putNextEntry(ZipEntry("manifest.json")); zip.write(ReportJson.encodeToString(BackupManifest(1,emptyList(),emptyList(),emptyList(),emptyList())).toByteArray()); zip.closeEntry() }
                    File(provider,name).setLastModified(System.currentTimeMillis()-age*86400000L)
                }
                File(cache,"reference-capture/remaining.jpg").apply { parentFile!!.mkdirs(); writeText(token) }
                File(provider,"mode.txt").writeText("block")
                val scan = cleaner.scan(tree)
                cleaner.deleteConfirmed(CleanupSelection(scan.id,linkedSetOf(scan.items.single { it.name == "old.zip" }.id,scan.items.single { it.name == "remaining.jpg" }.id)))
                fail("The harness must interrupt at the owned provider checkpoint")
            } else {
                require(action == "check" && File(root,"owned").readText() == token)
                assertEquals("old.zip",File(provider,"checkpoint").readText())
                assertFalse(File(provider,"old.zip").exists()); assertTrue(File(provider,"new.zip").exists())
                val remaining = File(cache,"reference-capture/remaining.jpg"); assertTrue(remaining.exists())
                File(provider,"mode.txt").delete()
                val outcomes = cleaner.interruptedOutcomes()
                assertEquals(2,outcomes.size); assertTrue(outcomes.all { it.disposition == CleanupDisposition.UNKNOWN && it.bytes == null })
                val scan = cleaner.scan(tree); assertTrue(remaining.exists()); assertTrue(File(provider,"new.zip").exists())
                assertTrue(runCatching { cleaner.deleteConfirmed(CleanupSelection("old-confirmation",scan.items.map { it.id }.toSet())) }.isFailure)
                assertTrue(remaining.exists())
                // All remaining objects belong exclusively to this probe.
                root.deleteRecursively(); provider.deleteRecursively()
            }
        } finally { db.close(); instrumentation.uiAutomation.dropShellPermissionIdentity() }
    }
}
