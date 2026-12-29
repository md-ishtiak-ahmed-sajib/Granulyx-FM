package com.granulyx.fm.data

import android.util.AtomicFile
import com.granulyx.fm.domain.CleanupPolicy
import com.granulyx.fm.model.*
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** UI state never authorizes a pathname. Resolve opaque IDs from the service's last scan. */
data class CleanupProtection(val activePaths: Set<String> = emptySet(), val openDraftId: String? = null)
@Serializable private data class CleanupTarget(val item: CleanupItem, val location: String, val root: String? = null, val draftId: String? = null, val damagedDraft: Boolean = false)
@Serializable private data class CleanupJournal(val pending: List<CleanupTarget>, val outcomes: List<CleanupOutcome> = emptyList(), val inFlight: String? = null)
class StorageCleanerService(
    private val cache: File, private val files: File, private val database: GranulyxDatabase,
    private val drafts: DurableDrafts, private val documents: BackupDocuments,
    private val guard: StorageOperationGuard, private val protection: () -> CleanupProtection,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val journal get(): AtomicFile {
        // Android versions use different .new/.bak write paths. Validate all of
        // them before reading or committing consent/outcomes, never follow links.
        val base = SafeStorage.child(files,"cleaner-state/last-operation.json")
        SafeStorage.child(files,"cleaner-state/last-operation.json.new")
        SafeStorage.child(files,"cleaner-state/last-operation.json.bak")
        return AtomicFile(base)
    }
    private var scanId: String? = null
    private var targets = emptyMap<String,CleanupTarget>()
    private var scannedFolder: String? = null
    private fun id(key: String) = UUID.nameUUIDFromBytes(key.toByteArray(Charsets.UTF_8)).toString()
    private fun protected(file: File): Boolean {
        val path = file.canonicalFile.toPath()
        return protection().activePaths.any { val active = File(it).canonicalFile.toPath(); path.startsWith(active) || active.startsWith(path) }
    }
    private suspend fun signature(root: File, file: File): Pair<Long,String> {
        val digest = MessageDigest.getInstance("SHA-256"); var bytes = 0L; val buffer = ByteArray(65536)
        for(node in SafeStorage.inspect(root,file)) {
            currentCoroutineContext().ensureActive()
            digest.update((node.relativeTo(root.canonicalFile).path+":"+node.isDirectory+":"+node.lastModified()+":"+node.length()+"\n").toByteArray())
            if(node.isFile) { bytes = Math.addExact(bytes,node.length()); node.inputStream().use { input -> while(true) { currentCoroutineContext().ensureActive(); val n = input.read(buffer); if(n < 0) break; digest.update(buffer,0,n) } } }
        }
        return bytes to digest.digest().joinToString("") { "%02x".format(it) }
    }
    private suspend fun privateTargets(): List<CleanupTarget> {
        val result = mutableListOf<CleanupTarget>()
        val committed = database.analysisDao().ids().toSet()
        val referencedPaths = database.analysisDao().legacyImages().map { File(it.imagePath).canonicalFile.path }.toSet()
        suspend fun add(root: File, file: File, category: CleanupCategory) {
            val key = id("private:"+file.absolutePath)
            try {
                val safe = SafeStorage.child(root,file.name)
                val referenced = SafeStorage.isReferenced(safe,referencedPaths)
                val reason = if(protected(safe) || referenced) "This file is in use or belongs to a saved record." else null
                val (bytes,hash) = signature(root,safe)
                result += CleanupTarget(CleanupItem(key,category,file.name,bytes,file.lastModified().takeIf { it > 0 },hash,reason),safe.path,root.canonicalPath)
            } catch(e: CancellationException) { throw e } catch(e: Exception) {
                result += CleanupTarget(CleanupItem(key,category,file.name,null,null,"",e.message ?: "File cannot be inspected."),file.path,root.path)
            }
        }
        for(name in listOf("captures","reference-capture","cleaner-temporary")) {
            val root = SafeStorage.child(cache,name)
            if(root.exists()) (root.listFiles() ?: error("Cannot inspect cache files.")).forEach { add(root,it,CleanupCategory.TEMPORARY) }
        }
        val restore = SafeStorage.child(files,"restore-staging")
        if(restore.exists()) restore.listFiles().orEmpty().filter { runCatching { UUID.fromString(it.name) }.isSuccess }.forEach { add(restore,it,CleanupCategory.STAGING) }
        val reports = SafeStorage.child(files,"analyses")
        if(reports.exists()) reports.listFiles().orEmpty().filter { it.isDirectory && it.name !in committed && it.name.endsWith("-pending") && runCatching { UUID.fromString(it.name.removeSuffix("-pending")) }.isSuccess && it.name.removeSuffix("-pending") !in committed }.forEach { add(reports,it,CleanupCategory.STAGING) }
        val active = runCatching { drafts.readNow() }
        if(active.isFailure) {
            val children = drafts.root.listFiles().orEmpty()
            // A damaged journal is one logical session. All contained paths must pass checks.
            if(children.isNotEmpty()) {
                var total = 0L; val hashes = mutableListOf<String>()
                try {
                    children.forEach { child ->
                        if(child.isDirectory) UUID.fromString(child.name)
                        else require(child.name in setOf("active.json","active.json.bak","active.json.new")) { "Unrecognized draft files stay protected." }
                    }
                    for(child in children) { val (size,hash) = signature(drafts.root,child); total = Math.addExact(total,size); hashes += hash }
                    val item = CleanupItem(id("damaged-draft"),CleanupCategory.DRAFT,"Damaged recovered session",total,null,hashes.sorted().joinToString(""),when {
                        SafeStorage.isReferenced(drafts.root,referencedPaths) -> "This session contains a saved record's photograph."
                        protection().openDraftId != null || protected(drafts.root) -> "The open unsaved session is protected."
                        else -> null
                    })
                    result += CleanupTarget(item,drafts.root.canonicalPath,damagedDraft = true)
                } catch(e: CancellationException) { throw e } catch(e: Exception) { result += CleanupTarget(CleanupItem(id("damaged-draft"),CleanupCategory.DRAFT,"Damaged recovered session",null,null,"",e.message ?: "Draft cannot be inspected."),drafts.root.path,damagedDraft = true) }
            }
        } else active.getOrNull()?.let { session ->
            val root = drafts.root.canonicalFile
            val directory = drafts.directory(session.id)
            val reason = when { session.id in committed -> "Already saved. Startup recovery will reconcile this session."; SafeStorage.isReferenced(directory,referencedPaths) -> "This session contains a saved record's photograph."; session.id == protection().openDraftId || protected(directory) -> "The open unsaved session is protected."; else -> null }
            val journalFiles = listOf("active.json","active.json.bak","active.json.new").map { File(root,it) }.filter { it.exists() }
            try {
                val values = (listOf(directory).filter { it.exists() }+journalFiles).map { signature(root,it) }
                result += CleanupTarget(CleanupItem(id("draft:"+session.id),CleanupCategory.DRAFT,"Unfinished ${session.request.sampleId}",values.sumOf { it.first },session.request.createdAtEpochMs,values.map { it.second }.sorted().joinToString(""),reason),directory.path,root.path,session.id)
            } catch(e: CancellationException) { throw e } catch(e: Exception) { result += CleanupTarget(CleanupItem(id("draft:"+session.id),CleanupCategory.DRAFT,"Unfinished ${session.request.sampleId}",null,null,"",e.message ?: "Draft cannot be inspected."),directory.path,root.path,session.id) }
        }
        return result
    }
    private suspend fun backupTargets(folder: String, progress: (Int,Int) -> Unit): List<CleanupTarget> {
        val rows = documents.list(folder); val result = mutableListOf<CleanupTarget>(); var inaccessible = false
        rows.forEachIndexed { index, doc ->
            currentCoroutineContext().ensureActive(); progress(index,rows.size)
            try {
                val verified = documents.open(doc.key).use { BackupArchiveVerifier.verify(it) }
                result += CleanupTarget(CleanupItem(id("document:"+doc.key),CleanupCategory.BACKUP,doc.name,verified.bytes,doc.modified,verified.sha256,if(doc.supportsDelete) null else "This provider does not allow deletion."),doc.key)
            } catch(e: CancellationException) { throw e } catch(e: Exception) {
                if(e is java.io.IOException || e is SecurityException) inaccessible = true
                result += CleanupTarget(CleanupItem(id("document:"+doc.key),CleanupCategory.BACKUP,doc.name,doc.size,doc.modified,"",e.message ?: "Not a verified Granulyx backup."),doc.key)
            }
        }
        // Read-only verified copies still participate in newest-copy protection.
        val verified = result.filter { it.item.fingerprint.isNotEmpty() }
        val dated = verified.filter { CleanupPolicy.validDate(it.item.modifiedAtEpochMs,now()) }
        val newest = dated.maxOfOrNull { it.item.modifiedAtEpochMs!! }
        return result.map { row -> if(!row.item.eligible) row else row.copy(item = row.item.copy(unavailableReason = when {
            inaccessible -> "Folder verification was incomplete. Try scanning again."
            !CleanupPolicy.validDate(row.item.modifiedAtEpochMs,now()) -> "Date is unknown. This backup stays protected."
            row.item.modifiedAtEpochMs == newest -> "Newest verified backup. Keep this recovery copy."
            else -> null
        })) }.also { progress(rows.size,rows.size) }
    }
    suspend fun scan(folder: String?, progress: (Int,Int) -> Unit = {_,_ ->}): CleanupScan = withContext(Dispatchers.IO) {
        guard.operation().use {
            val warnings = mutableListOf<String>(); val list = privateTargets().toMutableList()
            if(folder != null) try { list += backupTargets(folder,progress) } catch(e: CancellationException) { throw e } catch(e: Exception) { warnings += "Backup folder: ${e.message}. Choose the folder again." }
            val token = UUID.randomUUID().toString(); scanId = token; scannedFolder = folder; targets = list.associateBy { it.item.id }
            CleanupScan(token,list.map { it.item },warnings)
        }
    }
    private fun readJournal(): CleanupJournal? = if(!journal.baseFile.exists() && !File(journal.baseFile.path+".bak").exists()) null else journal.openRead().use { ReportJson.decodeFromString<CleanupJournal>(it.readBytes().toString(Charsets.UTF_8)) }
    private fun writeJournal(value: CleanupJournal) {
        check(journal.baseFile.parentFile!!.exists() || journal.baseFile.parentFile!!.mkdirs())
        val out = journal.startWrite()
        try { out.write(ReportJson.encodeToString(value).toByteArray()); journal.finishWrite(out) } catch(e: Exception) { journal.failWrite(out); throw e }
    }
    suspend fun interruptedOutcomes(): List<CleanupOutcome> = withContext(Dispatchers.IO) {
        val previous = readJournal() ?: return@withContext emptyList()
        previous.outcomes + previous.pending.map { target ->
            val absent = runCatching {
                if(target.item.category == CleanupCategory.BACKUP) !documents.exists(target.location)
                else if(target.damagedDraft) !File(drafts.root,"active.json").exists()
                else target.root?.let { root -> !SafeStorage.child(File(root),File(target.location).name).exists() } ?: false
            }.getOrDefault(false)
            CleanupOutcome(target.item.id,target.item.name,target.item.category,CleanupDisposition.UNKNOWN,null,when {
                absent -> "Item is now missing. Removal before interruption cannot be confirmed."
                target.item.id == previous.inFlight -> "Interrupted during removal. Scan again; deletion was not confirmed."
                else -> "Not processed. Select again to review deletion."
            })
        }
    }
    suspend fun deleteConfirmed(selection: CleanupSelection, stop: () -> Boolean = {false}, progress: (Int,Int) -> Unit = {_,_ ->}): List<CleanupOutcome> = withContext(Dispatchers.IO) {
        guard.cleanup().use {
            require(selection.scanId == scanId) { "Scan again before deleting." }
            val chosen = selection.itemIds.map { targets[it] ?: error("Selected item is no longer available.") }
            require(chosen.isNotEmpty() && chosen.all { it.item.eligible }) { "Choose removable items first." }
            var record = CleanupJournal(chosen); writeJournal(record)
            for(target in chosen) {
                if(stop()) break
                currentCoroutineContext().ensureActive(); progress(record.outcomes.size,chosen.size)
                record = record.copy(inFlight = target.item.id); writeJournal(record)
                val item = target.item
                val outcome = try {
                    val fresh = if(item.category == CleanupCategory.BACKUP) scannedFolder?.let { backupTargets(it) {_,_ ->} }?.find { it.item.id == item.id } else privateTargets().find { it.item.id == item.id }
                    if(fresh == null || !fresh.item.eligible || fresh.item.fingerprint != item.fingerprint || fresh.item.modifiedAtEpochMs != item.modifiedAtEpochMs || fresh.item.bytes != item.bytes || fresh.location != target.location) CleanupOutcome(item.id,item.name,item.category,CleanupDisposition.SKIPPED,null,fresh?.item?.unavailableReason ?: "Item changed or is no longer available. Scan again.")
                    else {
                        when {
                            item.category == CleanupCategory.BACKUP -> { check(documents.delete(target.location)) { "Provider did not delete the backup." }; check(!documents.exists(target.location)) { "Provider still reports the backup. Removal cannot be confirmed." } }
                            target.damagedDraft -> drafts.discardUnreadable()
                            target.draftId != null -> drafts.discard(target.draftId)
                            else -> SafeStorage.remove(File(requireNotNull(target.root)),File(target.location))
                        }
                        CleanupOutcome(item.id,item.name,item.category,CleanupDisposition.DELETED,item.bytes,"Deleted permanently.")
                    }
                } catch(e: CancellationException) { throw e } catch(e: Exception) { CleanupOutcome(item.id,item.name,item.category,CleanupDisposition.FAILED,null,e.message ?: "Deletion failed.") }
                record = record.copy(pending = record.pending.filterNot { it.item.id == item.id },outcomes = record.outcomes + outcome,inFlight = null)
                writeJournal(record)
            }
            val outcomes = record.outcomes + record.pending.map { CleanupOutcome(it.item.id,it.item.name,it.item.category,CleanupDisposition.SKIPPED,null,"Stopped before removal. Select again to retry.") }
            writeJournal(record.copy(pending = emptyList(),outcomes = outcomes,inFlight = null))
            scanId = null; targets = emptyMap(); outcomes
        }
    }
}
