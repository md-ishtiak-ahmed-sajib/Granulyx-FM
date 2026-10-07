package com.granulyx.fm.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.granulyx.fm.domain.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.File

// Kept verbatim in schema v2 so old rows are preserved without invented provenance.
@Entity(tableName = "analyses")
data class AnalysisEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val createdAtEpochMs: Long, val materialType: String, val fm: Double?, val confidence: Double, val algorithmVersion: String, val modelVersion: String?, val device: String, val widthPx: Int, val heightPx: Int, val pixelsPerMm: Double, val qualityProblems: String)
@Entity(tableName = "analysis_images")
data class ImageEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val analysisId: Long, val imagePath: String)
@Entity(tableName = "sieve_results")
data class SieveResultEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val analysisId: Long, val sieveMm: Double, val estimatedMass: Double, val percentRetained: Double, val cumulativePercentRetained: Double, val percentPassing: Double)
@Entity(tableName = "reports")
data class ReportEntity(@PrimaryKey val id: String, val sampleId: String, val createdAtEpochMs: Long, val particleCount: Int, val fm: Double?, val method: String, val payload: String, val schemaVersion: Int)
@Entity(tableName = "profiles")
data class ProfileEntity(@PrimaryKey val id: String, val payload: String)

@Dao interface AnalysisDao {
    @Query("SELECT * FROM reports ORDER BY createdAtEpochMs DESC") fun observeReports(): Flow<List<ReportEntity>>
    @Query("SELECT * FROM analyses ORDER BY createdAtEpochMs DESC") fun observeLegacy(): Flow<List<AnalysisEntity>>
    @Query("SELECT * FROM analyses WHERE id = :id") suspend fun legacy(id: Long): AnalysisEntity?
    @Query("SELECT * FROM reports WHERE id = :id") suspend fun report(id: String): ReportEntity?
    @Query("SELECT id FROM reports") suspend fun ids(): List<String>
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(entity: ReportEntity)
    @Query("SELECT * FROM profiles WHERE id = :id") suspend fun profile(id: String): ProfileEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun profile(entity: ProfileEntity)
}

@Database(entities = [AnalysisEntity::class, ImageEntity::class, SieveResultEntity::class, ReportEntity::class, ProfileEntity::class], version = 2, exportSchema = true)
abstract class GranulyxDatabase : RoomDatabase() {
    abstract fun analysisDao(): AnalysisDao
    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS reports (id TEXT NOT NULL PRIMARY KEY, sampleId TEXT NOT NULL, createdAtEpochMs INTEGER NOT NULL, particleCount INTEGER NOT NULL, fm REAL, method TEXT NOT NULL, payload TEXT NOT NULL, schemaVersion INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS profiles (id TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL)")
            }
        }
        fun open(context: Context) = Room.databaseBuilder(context, GranulyxDatabase::class.java, "granulyx.db").addMigrations(MIGRATION_1_2).build()
    }
}

class RoomAnalysisRepository(private val database: GranulyxDatabase, private val filesRoot: File) : AnalysisRepository {
    private val dao = database.analysisDao()
    private val mutex = Mutex()
    private fun summary(r: ReportEntity) = AnalysisSummary(r.id, r.sampleId, r.createdAtEpochMs, r.particleCount, r.fm, r.method)
    private fun legacy(r: AnalysisEntity) = AnalysisSummary("legacy-${r.id}", "Legacy ${r.id}", r.createdAtEpochMs, 0, null, "Incomplete legacy", true)
    fun directory(id: String): File {
        require(id.matches(Regex("[A-Za-z0-9-]+")))
        return File(filesRoot, id).also { require(it.canonicalFile.parentFile == filesRoot.canonicalFile) }
    }
    override suspend fun save(result: AnalysisResult, stagedDirectory: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            GradationCalculator.validate(result.distribution)
            require(result.schemaVersion == REPORT_SCHEMA && result.sieves == GradationCalculator.rows(result.distribution))
            require(result.fm == FinenessModulusCalculator().calculate(result.distribution))
            val payload = ReportJson.encodeToString(result)
            val existing = dao.report(result.id)
            if (existing != null) {
                check(existing.payload == payload) { "Analysis identity already belongs to different content" }
                check(result.imageFiles.all { File(directory(result.id), it).isFile }) { "Saved image files are missing" }
                return@withLock
            }
            require(result.imageFiles.containsAll(listOf("original.jpg", "rectified.jpg", "overlay.jpg")))
            require(result.imageFiles.all { it.matches(Regex("[A-Za-z0-9-]+\\.(jpg|png)")) })
            val source = File(stagedDirectory).canonicalFile
            check(result.imageFiles.all { File(source, it).isFile && File(source, it).length() > 0 }) { "Analysis images are incomplete" }
            filesRoot.mkdirs()
            val pending = directory("${result.id}-pending")
            val target = directory(result.id)
            check(!target.exists()) { "Unpublished analysis directory already exists; restart to recover storage" }
            if (pending.exists()) pending.deleteRecursively()
            check(pending.mkdirs())
            try {
                result.imageFiles.forEach { name -> File(source, name).inputStream().use { input -> File(pending, name).outputStream().use { output -> input.copyTo(output); output.fd.sync() } } }
                check(pending.renameTo(target)) { "Could not publish image files" }
                database.withTransaction {
                    dao.insert(ReportEntity(result.id, result.sampleId, result.capture.createdAtEpochMs, result.particles.size, result.fm.fm, result.distribution.method.name, payload, result.schemaVersion))
                }
            } catch (error: Exception) {
                withContext(NonCancellable) {
                    pending.deleteRecursively()
                    if (dao.report(result.id) == null) target.deleteRecursively()
                }
                throw error
            }
        }
    }
    override suspend fun get(id: String): StoredAnalysis? = withContext(Dispatchers.IO) {
        if (id.startsWith("legacy-")) return@withContext id.removePrefix("legacy-").toLongOrNull()?.let { dao.legacy(it) }?.let { StoredAnalysis(legacy(it), null, "Legacy record lacks required calibration and coverage provenance. Original database rows are preserved.") }
        val entity = dao.report(id) ?: return@withContext null
        val result = runCatching { ReportJson.decodeFromString<AnalysisResult>(entity.payload).also { GradationCalculator.validate(it.distribution) } }.getOrElse { return@withContext StoredAnalysis(summary(entity), null, "Stored report is incompatible or corrupt: ${it.message}") }
        val missing = result.imageFiles.filterNot { File(directory(id), it).isFile }
        StoredAnalysis(summary(entity), result, if (missing.isEmpty()) null else "Missing image files: ${missing.joinToString()}. Numerical provenance is preserved.")
    }
    override fun observeHistory(): Flow<List<AnalysisSummary>> = combine(dao.observeReports(), dao.observeLegacy()) { reports, old -> (reports.map(::summary) + old.map(::legacy)).sortedByDescending { it.createdAtEpochMs } }
    /** Only call during application initialization, before admitting captures/saves. */
    suspend fun recover() = withContext(Dispatchers.IO) { mutex.withLock {
        val known = dao.ids().toSet()
        filesRoot.listFiles()?.filter { it.isDirectory && it.name !in known && it.canonicalFile.parentFile == filesRoot.canonicalFile }?.forEach { it.deleteRecursively() }
    } }
}

data class UserSettings(val profile: CalibrationProfile = CalibrationProfile(), val assumptions: MassAssumptions = MassAssumptions(), val configuration: SieveConfiguration = DefaultCoarseConfiguration, val debug: Boolean = false)
private val Context.preferences by preferencesDataStore("preferences")
class SettingsRepository(private val context: Context, private val database: GranulyxDatabase) {
    private val debugKey = booleanPreferencesKey("debug")
    suspend fun load(): UserSettings {
        val dao = database.analysisDao()
        return UserSettings(
            dao.profile("capture")?.let { ReportJson.decodeFromString<CalibrationProfile>(it.payload) } ?: CalibrationProfile(),
            dao.profile("mass")?.let { ReportJson.decodeFromString<MassAssumptions>(it.payload) } ?: MassAssumptions(),
            dao.profile("sieves")?.let { ReportJson.decodeFromString<SieveConfiguration>(it.payload) } ?: DefaultCoarseConfiguration,
            context.preferences.data.first()[debugKey] ?: false)
    }
    suspend fun save(value: UserSettings) {
        database.withTransaction {
            database.analysisDao().profile(ProfileEntity("capture", ReportJson.encodeToString(value.profile)))
            database.analysisDao().profile(ProfileEntity("mass", ReportJson.encodeToString(value.assumptions)))
            database.analysisDao().profile(ProfileEntity("sieves", ReportJson.encodeToString(value.configuration)))
        }
        context.preferences.edit { it[debugKey] = value.debug }
    }
}
