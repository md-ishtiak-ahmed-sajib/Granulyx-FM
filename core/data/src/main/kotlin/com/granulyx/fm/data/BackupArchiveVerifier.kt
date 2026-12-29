package com.granulyx.fm.data

import com.granulyx.fm.domain.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.*
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

data class VerifiedBackup(val manifest: BackupManifest, val sha256: String, val bytes: Long)

/** Same archive validation for restore and the read-only cleaner; no extraction unless requested. */
object BackupArchiveVerifier {
    private fun legacyPath(image: ImageEntity) = "legacy/${image.analysisId}/image-${image.id}.jpg"
    suspend fun verify(input: InputStream, directory: File? = null, onManifest: (BackupManifest) -> Unit = {}): VerifiedBackup {
        val context = currentCoroutineContext()
        val digest = MessageDigest.getInstance("SHA-256")
        // Providers may omit or misreport size. Count the actual compressed archive stream.
        var archiveBytes = 0L
        val counted = object : FilterInputStream(input) {
            override fun read(): Int = `in`.read().also { if(it >= 0) archiveBytes = Math.addExact(archiveBytes,1L) }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = `in`.read(buffer,offset,length).also { if(it > 0) archiveBytes = Math.addExact(archiveBytes,it.toLong()) }
        }
        val raw = DigestInputStream(counted, digest)
        val zip = ZipInputStream(raw)
        try {
            require(zip.nextEntry?.name == "manifest.json") { "Backup manifest must be first." }
            val bytes = ByteArrayOutputStream(); val buffer = ByteArray(65536)
            while (true) { context.ensureActive(); val n = zip.read(buffer); if (n < 0) break; require(bytes.size() + n <= 16_000_000) { "Manifest exceeds 16 MB." }; bytes.write(buffer, 0, n) }
            val manifest = ReportJson.decodeFromString<BackupManifest>(bytes.toString("UTF-8"))
            validate(manifest); onManifest(manifest)
            val expected = manifest.files.associateBy { it.path }; val seen = mutableSetOf<String>()
            while (true) {
                context.ensureActive()
                val entry = zip.nextEntry ?: break
                val f = expected[entry.name] ?: error("Unexpected archive entry.")
                require(!entry.isDirectory && seen.add(f.path)) { "Duplicate or directory archive entry." }
                val file = directory?.let { SafeStorage.child(it, f.path).also { target -> check(target.parentFile!!.exists() || target.parentFile!!.mkdirs()) } }
                val out = file?.outputStream(); val checksum = MessageDigest.getInstance("SHA-256"); var count = 0L
                try {
                    while (true) { context.ensureActive(); val n = zip.read(buffer); if (n < 0) break; count = Math.addExact(count,n.toLong()); require(count <= f.size) { "Archive entry exceeds declared size." }; checksum.update(buffer,0,n); out?.write(buffer,0,n) }
                    out?.fd?.sync()
                } finally { out?.close() }
                require(count == f.size && hex(checksum.digest()) == f.sha256) { "Photograph checksum failed." }
            }
            require(seen == expected.keys) { "Backup photographs are incomplete." }
            while (true) { context.ensureActive(); if(raw.read(buffer) < 0) break }
            return VerifiedBackup(manifest,hex(digest.digest()),archiveBytes)
        } finally { zip.close() }
    }
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
    fun validate(m: BackupManifest) {
        require(m.version in 1..2) { "Unsupported backup version." }
        require(m.files.map { it.path }.distinct().size == m.files.size)
        m.files.forEach { require(it.path.matches(Regex("(reports|references|legacy)/[A-Za-z0-9-]+/[A-Za-z0-9-]+\\.(jpg|png)")) && it.size > 0 && it.sha256.matches(Regex("[a-f0-9]{64}"))) { "Invalid backup file metadata." } }
        require(m.reports.map { it.id }.distinct().size == m.reports.size && m.records.map { it.id }.distinct().size == m.records.size)
        val samples = m.records.filter { it.kind == "sample" }.associate { it.id to ReportJson.decodeFromString<SampleRecord>(it.payload) }
        val projects = m.records.filter { it.kind == "project" }.map { ReportJson.decodeFromString<ProjectRecord>(it.payload).id }.toSet()
        val captures = m.records.filter { it.kind == "capture" }.associate { it.id to ReportJson.decodeFromString<SourceCaptureRecord>(it.payload) }
        val verifications = m.records.filter { it.kind == "verification" }.associate { it.id to ReportJson.decodeFromString<TrayVerification>(it.payload) }
        val labs = m.records.filter { it.kind == "lab" }.associate { it.id to ReportJson.decodeFromString<LaboratoryRecord>(it.payload) }
        val fileHashes = m.files.associate { it.path to it.sha256 }
        val expectedFiles = mutableSetOf<String>()
        val legacyIds = m.legacy.map { it.id }.toSet()
        require(legacyIds.size == m.legacy.size && legacyIds.all { it > 0 })
        require(m.legacyImages.map { it.id }.distinct().size == m.legacyImages.size && m.legacyImages.all { it.id > 0 && it.analysisId in legacyIds })
        require(m.legacySieves.map { it.id }.distinct().size == m.legacySieves.size && m.legacySieves.all { it.id > 0 && it.analysisId in legacyIds })
        m.legacyImages.forEach { expectedFiles += legacyPath(it) }
        m.records.forEach { row ->
            UUID.fromString(row.id)
            when(row.kind) {
                "project" -> require(ReportJson.decodeFromString<ProjectRecord>(row.payload).let { it.id == row.id && it.name.isNotBlank() })
                "sample" -> require(samples.getValue(row.id).let { it.projectId in projects && it.label.isNotBlank() && it.id == row.id && it.projectId == row.ownerId })
                "capture" -> require(ReportJson.decodeFromString<SourceCaptureRecord>(row.payload).let { it.id == row.id && it.sampleUuid in samples && it.sampleUuid == row.ownerId })
                "lab" -> { val lab = ReportJson.decodeFromString<LaboratoryRecord>(row.payload); LaboratoryComparisonCalculator.validate(lab); require(lab.id == row.id && lab.sampleUuid in samples && lab.sampleUuid == row.ownerId) }
                "verification" -> { val v = ReportJson.decodeFromString<TrayVerification>(row.payload); require(v.id == row.id && TrayReadiness.valid(v)); v.reference?.let {
                    val path = "references/${it.imagePath}"; expectedFiles += path
                    require(it.knownLengthMm.isFinite() && it.knownLengthMm > 0 && it.measuredLengthMm.isFinite() && it.measuredLengthMm > 0)
                    require(it.calibration.profile.copy(printScaleVerified = false) == v.profile.copy(printScaleVerified = false))
                    val computed = kotlin.math.hypot(it.second.x - it.first.x,it.second.y - it.first.y) / it.calibration.pixelsPerMm
                    require(kotlin.math.abs(computed - it.measuredLengthMm) < 1e-8)
                    require(it.capture.sourceSha256 != null && fileHashes[path] == it.capture.sourceSha256) { "Reference photograph provenance differs from its checksum." }
                } }
                "profile" -> ReportJson.decodeFromString<ScientificProfileSnapshot>(row.payload)
                else -> error("Unknown research record type.")
            }
        }
        samples.values.groupBy { it.projectId }.values.forEach { group -> require(group.map { it.label.lowercase(java.util.Locale.ROOT) }.distinct().size == group.size) }
        m.reports.forEach { row ->
            require(row.id.matches(Regex("[A-Za-z0-9-]+")) && !row.id.startsWith("legacy-"))
            val r = ReportJson.decodeFromString<AnalysisResult>(row.payload)
            ReportProtocolValidation.validate(r)
            require(m.version == 2 || r.schemaVersion <= 3) { "Schema-4 reports require backup format 2." }
            require(r.id == row.id && r.sampleId == row.sampleId && r.schemaVersion == row.schemaVersion && r.schemaVersion in 2..REPORT_SCHEMA)
            GradationCalculator.validate(r.distribution); require(r.sieves == GradationCalculator.rows(r.distribution) && r.fm == FinenessModulusCalculator().calculate(r.distribution))
            require(r.imageFiles.containsAll(listOf("original.jpg","rectified.jpg","overlay.jpg")))
            r.imageFiles.forEach { expectedFiles += "reports/${r.id}/$it" }
            r.capture.sourceSha256?.let { require(fileHashes["reports/${r.id}/original.jpg"] == it) { "Original photograph provenance differs from its checksum." } }
            r.provenance?.let { p -> require(p.sampleUuid in samples && p.projectId == samples.getValue(p.sampleUuid).projectId && m.links.any { it.reportId == r.id && it.sampleUuid == p.sampleUuid && it.captureId == p.captureId && it.parentRunId == p.parentRunId })
                val capture = captures[p.captureId] ?: error("Source capture record is missing.")
                require(capture.sampleUuid == p.sampleUuid && capture.metadata == r.capture && capture.notes == p.notes) { "Capture snapshot is inconsistent." }
                p.verificationId?.let { id -> require(verifications[id]?.let { TrayReadiness.matches(it,r.calibration.profile) } == true) { "Recorded tray verification is missing or incompatible." } }
                p.parentRunId?.let { parentId -> val parent = m.reports.find { it.id == parentId }?.let { ReportJson.decodeFromString<AnalysisResult>(it.payload) } ?: error("Parent analysis is missing."); require(parent.capture == r.capture && parent.assumptions == r.assumptions && parent.distribution.configuration == r.distribution.configuration && parent.calibration.profile == r.calibration.profile && parent.calibration.sampleRegion == r.calibration.sampleRegion && parent.flatSurfaceConfirmed == r.flatSurfaceConfirmed) { "Reanalysis changes original capture assumptions." } }
            }
        }
        require(m.links.map { it.reportId }.distinct().size == m.links.size)
        m.links.forEach { require(it.reportId in m.reports.map { r -> r.id } && it.sampleUuid in samples); it.parentRunId?.let { id -> require(id in m.reports.map { r -> r.id }) } }
        labs.values.forEach { lab -> lab.parentRevisionId?.let { require(labs[it]?.sampleUuid == lab.sampleUuid) { "Lab parent revision is missing." } } }
        val links = m.links.associateBy { it.reportId }
        links.keys.forEach { start -> val visited = mutableSetOf<String>(); var id: String? = start; while(id != null) { require(visited.add(id)) { "Cyclic reanalysis lineage." }; id = links[id]?.parentRunId } }
        require(m.files.map { it.path }.toSet() == expectedFiles) { "Backup image relationships are inconsistent." }
    }
}
