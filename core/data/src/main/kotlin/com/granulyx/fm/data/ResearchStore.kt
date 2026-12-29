package com.granulyx.fm.data

import androidx.room.withTransaction
import com.granulyx.fm.domain.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.util.UUID

class ResearchStore(private val database: GranulyxDatabase) : SpecimenRepository, LaboratoryRepository, TrayVerificationRepository {
    private val dao = database.analysisDao()
    private inline fun <reified T> rows(kind: String): Flow<List<T>> = dao.observeResearch().map { rows -> rows.filter { it.kind == kind }.map { ReportJson.decodeFromString<T>(it.payload) } }
    override fun observeProjects() = rows<ProjectRecord>("project")
    override fun observeSamples() = rows<SampleRecord>("sample")
    override fun observeLaboratory() = rows<LaboratoryRecord>("lab")
    override fun observeVerifications() = rows<TrayVerification>("verification")
    fun observeLinks() = dao.observeLinks()
    suspend fun initialize() { if (dao.research(DEFAULT_PROJECT) == null) saveProject(ProjectRecord(DEFAULT_PROJECT, "My research", 0)) }
    override suspend fun saveProject(project: ProjectRecord) = withContext(Dispatchers.IO) {
        require(project.name.isNotBlank() && project.name.length <= 120)
        database.withTransaction { put(ResearchRecordEntity(project.id, "project", "", ReportJson.encodeToString(project)), false) }
    }
    override suspend fun saveSample(sample: SampleRecord) = withContext(Dispatchers.IO) {
        require(sample.label.isNotBlank() && sample.label.length <= 120)
        database.withTransaction {
            require(dao.research(sample.projectId)?.kind == "project") { "Choose a project." }
            dao.research(sample.id)?.let { previous ->
                require(previous.kind == "sample")
                val old = ReportJson.decodeFromString<SampleRecord>(previous.payload)
                require(!old.locked || (old.label == sample.label && old.projectId == sample.projectId && sample.locked)) { "Captured sample identity is locked; edit notes instead." }
            }
            require(dao.research().filter { it.kind == "sample" && it.id != sample.id }.map { ReportJson.decodeFromString<SampleRecord>(it.payload) }.none { it.projectId == sample.projectId && it.label.equals(sample.label, true) }) { "This sample ID is already used in this project." }
            put(ResearchRecordEntity(sample.id, "sample", sample.projectId, ReportJson.encodeToString(sample)), false)
        }
    }
    override suspend fun lockSample(id: String) { val sample = dao.research(id)?.let { ReportJson.decodeFromString<SampleRecord>(it.payload) } ?: error("Sample missing"); saveSample(sample.copy(locked = true)) }
    override suspend fun associate(reportId: String, sampleUuid: String) = database.withTransaction {
        require(dao.research(sampleUuid)?.kind == "sample")
        val report = dao.report(reportId) ?: error("Report missing")
        require(ReportJson.decodeFromString<AnalysisResult>(report.payload).provenance == null) { "This report already has recorded specimen identity." }
        val existing = dao.links().firstOrNull { it.reportId == reportId }
        require(existing == null || existing.sampleUuid == sampleUuid) { "Report is already associated." }
        if (existing == null) dao.link(AnalysisLinkEntity(reportId, sampleUuid, reportId, null))
        lockSample(sampleUuid)
    }
    override suspend fun saveLaboratory(record: LaboratoryRecord) = withContext(Dispatchers.IO) {
        LaboratoryComparisonCalculator.validate(record)
        database.withTransaction {
            require(dao.research(record.sampleUuid)?.kind == "sample")
            record.parentRevisionId?.let { id -> require(dao.research(id)?.let { ReportJson.decodeFromString<LaboratoryRecord>(it.payload).sampleUuid == record.sampleUuid } == true) }
            put(ResearchRecordEntity(record.id, "lab", record.sampleUuid, ReportJson.encodeToString(record)), true)
        }
    }
    override suspend fun saveVerification(record: TrayVerification) = withContext(Dispatchers.IO) {
        require(TrayReadiness.valid(record)) { "Ruler readings must be within ±1% of nominal dimensions; confirm deliberately." }
        database.withTransaction { put(ResearchRecordEntity(record.id, "verification", record.profile.id, ReportJson.encodeToString(record)), true) }
    }
    private suspend fun put(row: ResearchRecordEntity, immutable: Boolean) {
        UUID.fromString(row.id)
        dao.research(row.id)?.let { require(it.kind == row.kind && (!immutable || it.payload == row.payload)) { "Record identity conflict" } }
        dao.research(row)
    }
    companion object { const val DEFAULT_PROJECT = "00000000-0000-0000-0000-000000000001" }
}
