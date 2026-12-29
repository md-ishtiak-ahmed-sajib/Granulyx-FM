package com.granulyx.fm.data

import android.util.AtomicFile
import com.granulyx.fm.domain.DraftSessionRepository
import com.granulyx.fm.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.UUID

/** A private, atomic journal; app startup must never delete an active directory. */
class DurableDrafts(val root: File) : DraftSessionRepository {
    private val journal get() = AtomicFile(File(root, "active.json"))
    fun directory(id: String): File { UUID.fromString(id); return File(root, id).canonicalFile.also { require(it.parentFile == root.canonicalFile) } }
    @Synchronized fun readNow(): DraftSession? {
        if (!journal.baseFile.exists() && !File(root, "active.json.bak").exists()) return null
        return journal.openRead().use { ReportJson.decodeFromString<DraftSession>(it.readBytes().toString(Charsets.UTF_8)) }.also { require(File(it.request.stagedDirectory).canonicalFile == directory(it.id)) }
    }
    @Synchronized fun writeNow(session: DraftSession) {
        require(session.id == session.request.id && File(session.request.stagedDirectory).canonicalFile == directory(session.id))
        check(root.exists() || root.mkdirs())
        val stream = journal.startWrite()
        try { stream.write(ReportJson.encodeToString(session).toByteArray(Charsets.UTF_8)); journal.finishWrite(stream) }
        catch (e: Exception) { journal.failWrite(stream); throw e }
    }
    override suspend fun current() = withContext(Dispatchers.IO) { readNow() }
    override suspend fun put(session: DraftSession) = withContext(Dispatchers.IO) { writeNow(session) }
    override suspend fun discard(id: String) = withContext(Dispatchers.IO) { synchronized(this@DurableDrafts) {
        val active = readNow(); require(active == null || active.id == id)
        val directory = directory(id)
        if(directory.exists()) SafeStorage.remove(root,directory)
        check(!directory.exists()) { "Cannot discard draft files." }
        journal.delete()
    } }
    /** Only an explicit user discard may clear an unreadable journal. */
    suspend fun discardUnreadable() = withContext(Dispatchers.IO) { synchronized(this@DurableDrafts) {
        require(runCatching { readNow() }.isFailure) { "Draft is readable; discard its recorded ID instead." }
        val directories = root.listFiles()?.filter { it.isDirectory }.orEmpty()
        directories.forEach { require(it.canonicalFile == directory(it.name)) }
        directories.forEach { SafeStorage.remove(root,it) }
        journal.delete()
    } }
    suspend fun reconcile(savedIds: Set<String>, referencedPaths: Collection<String> = emptyList()) = withContext(Dispatchers.IO) {
        val active = readNow()
        if (active != null && active.id in savedIds && !SafeStorage.isReferenced(directory(active.id),referencedPaths)) discard(active.id)
        // Keep only the journal-owned draft. Failure to decode the journal preserves all files.
        val keep = readNow()?.id
        root.listFiles()?.filter { it.isDirectory && it.name != keep && runCatching { UUID.fromString(it.name) }.isSuccess && it.canonicalFile.parentFile == root.canonicalFile && !SafeStorage.isReferenced(it,referencedPaths) }?.forEach { SafeStorage.remove(root,it) }
    }
}
