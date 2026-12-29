package com.granulyx.fm.data

import android.provider.DocumentsContract
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class SafCleanerInstrumentedTest {
    @Test fun realDocumentProtocolListsStreamsAndDeletesOnlyOwnedBackup() = runBlocking {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.adoptShellPermissionIdentity("android.permission.MANAGE_DOCUMENTS")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        val root = File(context.cacheDir,"saf-cleaner-test-${UUID.randomUUID()}").apply { mkdirs() }
        try {
        val resolver = context.contentResolver
        // The external-provider variant runs only against a freshly created harness-owned folder.
        val nativeFolder = InstrumentationRegistry.getArguments().getString("cleanerNativeFolder")
        require(nativeFolder == null || nativeFolder.matches(Regex("primary:Download/Granulyx-Cleaner-Test-[a-f0-9-]{36}")))
        val tree = DocumentsContract.buildTreeDocumentUri(if(nativeFolder == null) "com.granulyx.fm.data.test.cleaner" else "com.android.externalstorage.documents",nativeFolder ?: "root")
        val documents = SafBackupDocuments(resolver)
        val rows = documents.list(tree.toString())
        assertEquals(setOf("old.zip","new.zip"),rows.map { it.name }.toSet())
        val old = rows.single { it.name == "old.zip" }; val newest = rows.single { it.name == "new.zip" }
        documents.open(old.key).use { BackupArchiveVerifier.verify(it) }
        val privateFiles = File(root,"files").apply { mkdirs() }
        val service = StorageCleanerService(File(root,"cache").apply { mkdirs() },privateFiles,database,DurableDrafts(File(privateFiles,"drafts")),documents,StorageOperationGuard(),{ CleanupProtection() })
        val scan = service.scan(tree.toString())
        assertTrue(documents.exists(old.key)); assertTrue(documents.exists(newest.key))
        assertFalse(File(privateFiles,"restore-staging").exists())
        assertEquals(listOf("old.zip"),scan.items.filter { it.eligible }.map { it.name })
        val outcomes = service.deleteConfirmed(CleanupSelection(scan.id,setOf(scan.items.single { it.name == "old.zip" }.id)))
        assertEquals(outcomes.single().explanation,CleanupDisposition.DELETED,outcomes.single().disposition)
        assertFalse(documents.exists(old.key)); assertTrue(documents.exists(newest.key))
        } finally { database.close(); root.deleteRecursively(); automation.dropShellPermissionIdentity() }
    }
}
