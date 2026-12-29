package com.granulyx.fm.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import android.database.sqlite.SQLiteDatabase
import com.granulyx.fm.model.*
import com.granulyx.fm.domain.*
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RepositoryInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: GranulyxDatabase
    private lateinit var root: File
    private lateinit var repository: RoomAnalysisRepository
    @Before fun before() {
        database = Room.inMemoryDatabaseBuilder(context,GranulyxDatabase::class.java).build()
        root = File(context.cacheDir,"repository-tests-${UUID.randomUUID()}").apply { mkdirs() }
        repository = RoomAnalysisRepository(database,File(root,"saved"))
    }
    @After fun after() { database.close(); root.deleteRecursively() }
    private fun report(): AnalysisResult {
        val identity=listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val calibration=CalibrationResult(CalibrationProfile(printScaleVerified=true),emptyList(),identity,identity,10.0,10.0,.1,1.0,2970,2100,1800,1100)
        val p=ParticleMeasurement(1,emptyList(),100.0,40.0,10.0,10.0,14.0,10.0,11.28,.78,1.0,1.0)
        val d=ParticleDistributions.masses(listOf(p),DefaultCoarseConfiguration,MassAssumptions())
        return AnalysisResult("report","sample",CaptureMetadata(2970,2100,1,"fixture","fixture",1),calibration,listOf(p),emptyList(),d,GradationCalculator.rows(d),FinenessModulusCalculator().calculate(d),ParticleDistributions.diagnostics(listOf(p),DefaultCoarseConfiguration,MassAssumptions()),QualityEvidence(99.0,100.0,.1,emptyList()),MassAssumptions())
    }
    private fun stage(report: AnalysisResult): File = File(root,"staged").apply { mkdirs(); report.imageFiles.forEach { File(this,it).writeBytes(byteArrayOf(1,2,3)) } }
    @Test fun completeRoundTripIdempotenceAndMissingFiles() = runBlocking {
        val r=report(); val source=stage(r)
        repository.save(r,source.path); repository.save(r,source.path)
        assertEquals(1,repository.observeHistory().first().size)
        assertEquals(r,repository.get(r.id)!!.report)
        File(repository.directory(r.id),"overlay.jpg").delete()
        val missing=repository.get(r.id)!!
        assertEquals(r,missing.report); assertTrue(missing.unavailableReason!!.contains("overlay.jpg"))
    }
    @Test fun failedSavePublishesNoResultAndRecoversOrphans() = runBlocking {
        val r=report(); val source=stage(r)
        File(source,"original.jpg").delete()
        try { repository.save(r,source.path); fail("Incomplete save accepted") } catch (_:IllegalStateException) { }
        assertNull(repository.get(r.id))
        val abandoned = File(root,"saved/${UUID.randomUUID()}-pending").apply { mkdirs(); File(this,"partial.jpg").writeText("partial") }
        val unknown = File(root,"saved/unknown-folder").apply { mkdirs() }
        repository.recover()
        assertFalse(abandoned.exists()); assertTrue(unknown.exists())
    }
    @Test fun migrationPreservesLegacyWithoutInventingProvenance() = runBlocking {
        val name="migration-${UUID.randomUUID()}.db"
        val file=context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file,null).use { db ->
            db.execSQL("CREATE TABLE analyses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, createdAtEpochMs INTEGER NOT NULL, materialType TEXT NOT NULL, fm REAL, confidence REAL NOT NULL, algorithmVersion TEXT NOT NULL, modelVersion TEXT, device TEXT NOT NULL, widthPx INTEGER NOT NULL, heightPx INTEGER NOT NULL, pixelsPerMm REAL NOT NULL, qualityProblems TEXT NOT NULL)")
            db.execSQL("CREATE TABLE analysis_images (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, analysisId INTEGER NOT NULL, imagePath TEXT NOT NULL)")
            db.execSQL("CREATE TABLE sieve_results (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, analysisId INTEGER NOT NULL, sieveMm REAL NOT NULL, estimatedMass REAL NOT NULL, percentRetained REAL NOT NULL, cumulativePercentRetained REAL NOT NULL, percentPassing REAL NOT NULL)")
            db.execSQL("INSERT INTO analyses VALUES (1,123,'COARSE_AGGREGATE',2.5,0.5,'old',NULL,'old-device',100,100,0.0,'unknown')")
            db.version=1
        }
        val migrated=Room.databaseBuilder(context,GranulyxDatabase::class.java,name).addMigrations(GranulyxDatabase.MIGRATION_1_2,GranulyxDatabase.MIGRATION_2_3).build()
        try {
            val r=RoomAnalysisRepository(migrated,File(root,"legacy-files")).get("legacy-1")!!
            assertTrue(r.summary.legacy); assertNull(r.report); assertNull(r.summary.fm)
            assertEquals(2.5,migrated.analysisDao().legacy(1)!!.fm!!,0.0)
        } finally { migrated.close(); context.deleteDatabase(name) }
    }
    @Test fun schemaTwoPayloadSurvivesUpgradeWithoutInventedIdentity() = runBlocking {
        val name="migration-two-${UUID.randomUUID()}.db"
        val file=context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        val payload = ReportJson.encodeToString(report().copy(schemaVersion = 2)).replace(",\"provenance\":null", "")
        SQLiteDatabase.openOrCreateDatabase(file,null).use { db ->
            db.execSQL("CREATE TABLE analyses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, createdAtEpochMs INTEGER NOT NULL, materialType TEXT NOT NULL, fm REAL, confidence REAL NOT NULL, algorithmVersion TEXT NOT NULL, modelVersion TEXT, device TEXT NOT NULL, widthPx INTEGER NOT NULL, heightPx INTEGER NOT NULL, pixelsPerMm REAL NOT NULL, qualityProblems TEXT NOT NULL)")
            db.execSQL("CREATE TABLE analysis_images (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, analysisId INTEGER NOT NULL, imagePath TEXT NOT NULL)")
            db.execSQL("CREATE TABLE sieve_results (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, analysisId INTEGER NOT NULL, sieveMm REAL NOT NULL, estimatedMass REAL NOT NULL, percentRetained REAL NOT NULL, cumulativePercentRetained REAL NOT NULL, percentPassing REAL NOT NULL)")
            db.execSQL("CREATE TABLE reports (id TEXT NOT NULL PRIMARY KEY, sampleId TEXT NOT NULL, createdAtEpochMs INTEGER NOT NULL, particleCount INTEGER NOT NULL, fm REAL, method TEXT NOT NULL, payload TEXT NOT NULL, schemaVersion INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE profiles (id TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL)")
            db.execSQL("INSERT INTO reports VALUES ('report','sample',1,1,NULL,'GEOMETRIC',?,2)",arrayOf(payload)); db.version=2
        }
        val migrated=Room.databaseBuilder(context,GranulyxDatabase::class.java,name).addMigrations(GranulyxDatabase.MIGRATION_2_3).build()
        try {
            assertEquals(payload,migrated.analysisDao().report("report")!!.payload)
            val old=RoomAnalysisRepository(migrated,File(root,"schema-two")).get("report")!!.report!!
            assertEquals(2,old.schemaVersion); assertNull(old.provenance); assertTrue(migrated.analysisDao().links().isEmpty())
        } finally { migrated.close(); context.deleteDatabase(name) }
    }

}
