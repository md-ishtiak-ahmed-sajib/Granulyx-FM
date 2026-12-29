package com.granulyx.fm.data

import androidx.room.withTransaction
import com.granulyx.fm.domain.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.*
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.*

@Serializable data class ScientificProfileSnapshot(val profile: CalibrationProfile, val assumptions: MassAssumptions, val configuration: SieveConfiguration, val quickProfile: CalibrationProfile? = null)
@Serializable data class BackupFile(val path: String, val size: Long, val sha256: String)
@Serializable data class BackupManifest(val version: Int = 2, val reports: List<ReportEntity>, val records: List<ResearchRecordEntity>, val links: List<AnalysisLinkEntity>, val files: List<BackupFile>, val legacy: List<AnalysisEntity> = emptyList(), val legacyImages: List<ImageEntity> = emptyList(), val legacySieves: List<SieveResultEntity> = emptyList())
data class BackupPreview(val directory: File, val manifest: BackupManifest, val additions: Int, val duplicates: Int, val conflicts: List<String>)

/** Logical portable archive: strict paths/hashes, immutable conflicts, no active settings or drafts. */
class BackupService(private val database: GranulyxDatabase, private val reportRoot: File, private val referenceRoot: File, private val stagingRoot: File) {
    private val dao = database.analysisDao()
    private fun hash(file: File): String = file.inputStream().use { input ->
        val digest = MessageDigest.getInstance("SHA-256"); val bytes = ByteArray(65536)
        while(true) { val n = input.read(bytes); if(n < 0) break; digest.update(bytes, 0, n) }
        digest.digest().joinToString("") { "%02x".format(it) }
    }
    private fun safe(root: File, path: String): File {
        require(path.matches(Regex("(reports|references|legacy)/[A-Za-z0-9-]+(/[A-Za-z0-9-]+\\.(jpg|png))?"))) { "Unsafe archive path." }
        return File(root,path).canonicalFile.also { require(it.toPath().startsWith(root.canonicalFile.toPath())) }
    }
    private fun source(path: String): File = when {
        path.startsWith("reports/") -> File(reportRoot,path.removePrefix("reports/"))
        path.startsWith("legacy/") -> path.removePrefix("legacy/").let { File(reportRoot,"legacy-${it.substringBefore('/')}/${it.substringAfter('/')}") }
        else -> File(referenceRoot,path.removePrefix("references/"))
    }
    private fun legacyPath(image: ImageEntity) = "legacy/${image.analysisId}/image-${image.id}.jpg"
    suspend fun export(output: OutputStream, snapshot: ScientificProfileSnapshot) = withContext(Dispatchers.IO) {
        val legacySources = mutableMapOf<String,File>()
        val manifest = database.withTransaction {
            val legacy = dao.legacyRecords(); val legacyImages = dao.legacyImages(); val legacySieves = dao.legacySieves()
            val reports = dao.reports(); val records = dao.research().toMutableList()
            val payload = ReportJson.encodeToString(snapshot)
            val id = UUID.nameUUIDFromBytes(("profile:" + payload).toByteArray()).toString()
            if(records.none { it.id == id }) records += ResearchRecordEntity(id,"profile", "", payload)
            val paths = reports.flatMap { row ->
                val r = ReportJson.decodeFromString<AnalysisResult>(row.payload)
                r.imageFiles.map { "reports/${r.id}/$it" }
            } + records.filter { it.kind == "verification" }.mapNotNull { row -> ReportJson.decodeFromString<TrayVerification>(row.payload).reference?.imagePath?.let { "references/$it" } }
            legacyImages.forEach { image -> val path = legacyPath(image); val restored = source(path); legacySources[path] = if(restored.isFile) restored else File(image.imagePath) }
            val files = (paths + legacySources.keys).distinct().map { path -> safe(stagingRoot,path); val file = legacySources[path] ?: source(path); require(file.isFile && file.length() > 0) { "Missing photograph: $path. Backup was not completed." }; BackupFile(path,file.length(),hash(file)) }
            BackupManifest(reports = reports, records = records, links = dao.links(), files = files, legacy = legacy, legacyImages = legacyImages, legacySieves = legacySieves).also { BackupArchiveVerifier.validate(it) }
        }
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(ReportJson.encodeToString(manifest).toByteArray()); zip.closeEntry()
            manifest.files.forEach { file -> zip.putNextEntry(ZipEntry(file.path)); (legacySources[file.path] ?: source(file.path)).inputStream().use { it.copyTo(zip) }; zip.closeEntry() }
        }
    }
    suspend fun preview(input: InputStream): BackupPreview = withContext(Dispatchers.IO) {
        val directory = File(stagingRoot,UUID.randomUUID().toString()); check(directory.mkdirs())
        try {
            val manifest = BackupArchiveVerifier.verify(input,directory) { m ->
                val budget = m.files.fold(0L) { total, f -> Math.addExact(total,f.size) }
                require(budget < directory.usableSpace / 2) { "Not enough space for safe restore staging." }
            }.manifest
            inspect(directory, manifest)
        } catch(e: Exception) { directory.deleteRecursively(); throw e }
    }
    private suspend fun inspect(directory: File, m: BackupManifest): BackupPreview {
        val conflicts = mutableListOf<String>(); var additions = 0; var duplicates = 0
        m.reports.forEach { row -> val old = dao.report(row.id); if(old == null) additions++ else if(old == row) {
            duplicates++
            m.files.filter { it.path.startsWith("reports/${row.id}/") }.forEach { f -> val file = source(f.path); if(!file.isFile || hash(file) != f.sha256) conflicts += "Photograph ${f.path}" }
        } else conflicts += "Report ${row.id}" }
        m.records.forEach { row -> val old = dao.research(row.id); if(old == null) additions++ else if(old == row) duplicates++ else conflicts += "${row.kind} ${row.id}" }
        val existingSamples = dao.research().filter { it.kind == "sample" }.map { ReportJson.decodeFromString<SampleRecord>(it.payload) }
        m.records.filter { it.kind == "sample" }.map { ReportJson.decodeFromString<SampleRecord>(it.payload) }.forEach { s -> if(existingSamples.any { it.id != s.id && it.projectId == s.projectId && it.label.equals(s.label,true) }) conflicts += "Sample label ${s.label}" }
        m.files.forEach { f -> val file = source(f.path); if(file.exists() && (!file.isFile || hash(file) != f.sha256)) conflicts += "Photograph ${f.path}" }
        val legacy = dao.legacyRecords().associateBy { it.id }; val images = dao.legacyImages().associateBy { it.id }; val sieves = dao.legacySieves().associateBy { it.id }
        m.legacy.forEach { row -> val old = legacy[row.id]; if(old == null) additions++ else if(old == row) duplicates++ else conflicts += "Legacy record ${row.id}" }
        m.legacyImages.forEach { row -> val old = images[row.id]; if(old == null) additions++ else if(old == row) duplicates++ else conflicts += "Legacy photograph ${row.id}" }
        m.legacySieves.forEach { row -> val old = sieves[row.id]; if(old == null) additions++ else if(old == row) duplicates++ else conflicts += "Legacy sieve ${row.id}" }
        val existingLinks = dao.links().associateBy { it.reportId }
        m.links.forEach { row -> existingLinks[row.reportId]?.let { if(it != row) conflicts += "Association ${row.reportId}" } }
        return BackupPreview(directory,m,additions,duplicates,conflicts.distinct())
    }
    suspend fun restore(preview: BackupPreview) = withContext(Dispatchers.IO) {
        require(preview.directory.canonicalFile.parentFile == stagingRoot.canonicalFile)
        val published = mutableListOf<File>()
        try {
            database.withTransaction {
                require(inspect(preview.directory,preview.manifest).conflicts.isEmpty()) { "Restore conflicts: existing records are preserved." }
                val existingSamples = dao.research().filter { it.kind == "sample" }.map { ReportJson.decodeFromString<SampleRecord>(it.payload) }
                preview.manifest.records.filter { it.kind == "sample" }.map { ReportJson.decodeFromString<SampleRecord>(it.payload) }.forEach { s -> require(existingSamples.none { it.id != s.id && it.projectId == s.projectId && it.label.equals(s.label,true) }) { "Sample label conflicts in this project." } }
                preview.manifest.files.forEach { f ->
                    val staged = safe(preview.directory,f.path); require(staged.isFile && staged.length() == f.size && hash(staged) == f.sha256)
                    val target = source(f.path)
                    if(target.exists()) require(hash(target) == f.sha256) { "Image conflict." }
                    else { check(target.parentFile!!.exists() || target.parentFile!!.mkdirs()); check(staged.renameTo(target)); published += target }
                }
                preview.manifest.records.forEach { if(dao.research(it.id) == null) dao.research(it) }
                preview.manifest.reports.forEach { if(dao.report(it.id) == null) dao.insert(it) }
                val legacyIds = dao.legacyRecords().map { it.id }.toSet(); preview.manifest.legacy.filter { it.id !in legacyIds }.forEach { dao.legacy(it) }
                val imageIds = dao.legacyImages().map { it.id }.toSet(); preview.manifest.legacyImages.filter { it.id !in imageIds }.forEach { dao.legacyImage(it) }
                val sieveIds = dao.legacySieves().map { it.id }.toSet(); preview.manifest.legacySieves.filter { it.id !in sieveIds }.forEach { dao.legacySieve(it) }
                val links = dao.links().map { it.reportId }.toSet(); preview.manifest.links.filter { it.reportId !in links }.forEach { dao.link(it) }
            }
        } catch(e: Exception) { withContext(NonCancellable) { published.forEach { it.delete() } }; throw e }
        finally { preview.directory.deleteRecursively() }
    }
    /** Before admitting UI operations, remove only uncommitted private staging files. */
    suspend fun recover() = withContext(Dispatchers.IO) {
        val imageReferences = dao.legacyImages().map { it.imagePath }
        stagingRoot.listFiles()?.filter { it.isDirectory && runCatching { UUID.fromString(it.name) }.isSuccess && it.canonicalFile.parentFile == stagingRoot.canonicalFile && !SafeStorage.isReferenced(it,imageReferences) }?.forEach { SafeStorage.remove(stagingRoot,it) }
        val referenced = dao.research().filter { it.kind == "verification" }.mapNotNull { ReportJson.decodeFromString<TrayVerification>(it.payload).reference?.imagePath?.substringBefore('/') }.toSet()
        referenceRoot.listFiles()?.filter { it.isDirectory && it.name !in referenced && runCatching { UUID.fromString(it.name) }.isSuccess && it.canonicalFile.parentFile == referenceRoot.canonicalFile && !SafeStorage.isReferenced(it,imageReferences) }?.forEach { SafeStorage.remove(referenceRoot,it) }
    }
    suspend fun dismiss(preview: BackupPreview) = withContext(Dispatchers.IO) { require(preview.directory.canonicalFile.parentFile == stagingRoot.canonicalFile); preview.directory.deleteRecursively(); Unit }
}
