package com.granulyx.fm

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.model.*
import com.granulyx.fm.data.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID

/** Controlled synthetic photographs validate software behavior, not aggregate accuracy. */
class ResearchFeaturesInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GranulyxViewModel; private lateinit var original: UserSettings
    private val app get() = compose.activity.application as GranulyxApplication
    private val ids = mutableListOf<String>(); private val samples = mutableListOf<String>(); private var trayId: String? = null
    @Before fun before() {
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15000) { vm.state.value.ready }
        Assume.assumeTrue("Preserve the user's active session",runBlocking { app.drafts.current() == null })
        original = runBlocking { app.settings.load() }
        trayId = installTestTray(app,CalibrationProfile())
        compose.runOnUiThread { vm.saveSettings(UserSettings(profile = CalibrationProfile(printScaleVerified = true))) }
        compose.waitUntil(10000) { vm.state.value.trayReady }
    }
    @After fun after() {
        if(!::original.isInitialized) return
        runBlocking { withContext(Dispatchers.IO) {
            app.drafts.current()?.takeIf { it.id in ids }?.let { app.drafts.discard(it.id) }
            ids.forEach { id -> app.database.openHelper.writableDatabase.execSQL("DELETE FROM analysis_links WHERE reportId = ?",arrayOf(id)); app.database.openHelper.writableDatabase.execSQL("DELETE FROM reports WHERE id = ?",arrayOf(id)); app.repository.directory(id).deleteRecursively() }
            samples.forEach { id -> app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ? OR ownerId = ?",arrayOf(id,id)) }
            trayId?.let { app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ?",arrayOf(it)) }
            app.settings.save(original)
        } }
    }
    private fun screenshot(name: String) {
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(300); compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        try { val target = File(app.cacheDir,"research-feature-evidence/$name.png"); target.parentFile!!.mkdirs(); target.outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) } }
        finally { image.recycle() }
    }
    private fun fixture(): AnalysisResult {
        val sample = installTestSample(app,"features-${UUID.randomUUID().toString().take(8)}"); samples += sample.id
        var file: File? = null
        compose.runOnUiThread { vm.selectSample(sample); file = vm.beginCapture("synthetic-feature-fixture") }
        val stage = requireNotNull(file); ids += stage.parentFile!!.name
        InstrumentationRegistry.getInstrumentation().context.assets.open("synthetic-dark.jpg").use { input -> stage.outputStream().use { input.copyTo(it) } }
        compose.runOnUiThread { vm.captured(stage.parentFile!!.name) }
        compose.waitUntil(60000) { !vm.state.value.busy }
        return requireNotNull(vm.state.value.result) { vm.state.value.analysis.toString() }
    }
    @Test fun completeDraftReopensInFreshViewModelWithoutRecomputing() {
        val report = fixture(); val store = ViewModelStore(); lateinit var fresh: GranulyxViewModel
        try {
            compose.runOnUiThread { fresh = GranulyxViewModel(app,SavedStateHandle()); store.put("fresh",fresh) }
            compose.waitUntil(15000) { fresh.state.value.ready }
            assertEquals(report,fresh.state.value.recoveredDraft!!.result)
            compose.runOnUiThread { fresh.resumeRecovered() }
            compose.waitUntil(10000) { fresh.state.value.result != null }
            assertEquals(report,fresh.state.value.result); assertFalse(fresh.state.value.saved)
        } finally { compose.runOnUiThread { store.clear() } }
    }
    @Test fun savedInspectorLabAndReanalysisKeepOriginalAndRejectFalseRepeats() {
        val first = fixture()
        compose.runOnUiThread { vm.save() }; compose.waitUntil(10000) { vm.state.value.saved }
        compose.onNodeWithTag("resultTab2").performClick()
        screenshot("particle-inspector")
        compose.onNodeWithText("Particle list").performScrollTo().assertExists()
        compose.onNodeWithTag("particleList").performScrollToNode(hasTestTag("particle_${first.particles.first().id}"))
        compose.onNodeWithTag("particle_${first.particles.first().id}").performClick()
        compose.onNodeWithText("Particle ${first.particles.first().id} · accepted").performScrollTo().assertExists()
        compose.runOnUiThread { vm.researchPage(Screen.LAB,first) }
        compose.onNodeWithText("Laboratory comparison").assertExists()
        compose.runOnUiThread { vm.saveLab(listOf("10","20","30","40","0"),"g",true) }
        compose.waitUntil(10000) { vm.state.value.laboratories.any { it.sampleUuid == first.provenance!!.sampleUuid } }
        assertEquals(listOf(.01,.02,.03,.04,0.0),vm.state.value.laboratories.single { it.sampleUuid == first.provenance!!.sampleUuid }.massesKg)
        compose.runOnUiThread { vm.reanalyze(first) }
        compose.waitUntil(60000) { !vm.state.value.busy && vm.state.value.result?.id != first.id }
        val second = requireNotNull(vm.state.value.result); ids += second.id
        assertEquals(first.capture,second.capture); assertEquals(first.provenance!!.captureId,second.provenance!!.captureId); assertEquals(first.id,second.provenance!!.parentRunId)
        compose.runOnUiThread { vm.save() }; compose.waitUntil(10000) { vm.state.value.saved }
        assertEquals(first,runBlocking { app.repository.get(first.id)!!.report })
        compose.runOnUiThread { vm.repeatability(setOf(first.id,second.id)) }
        compose.waitUntil(10000) { vm.state.value.message?.contains("independent repeat") == true }
        assertNull(vm.state.value.repeatability)
    }
    @Test fun newLibraryAndTrayRoutesKeepFourTabsAndDoNotVerifyAutomatically() {
        val verifications = vm.state.value.verifications
        compose.runOnUiThread { vm.researchPage(Screen.LIBRARY,null) }
        compose.onNodeWithText("Projects and samples").assertExists(); screenshot("projects-samples"); compose.onNodeWithTag("navHistory").assertExists()
        compose.runOnUiThread { vm.researchPage(Screen.TRAY,null) }
        compose.onNodeWithText("Measure your printed tray").assertExists(); screenshot("tray-wizard")
        compose.onNodeWithTag("recordTray").performScrollTo().assertIsNotEnabled()
        assertEquals(verifications,vm.state.value.verifications)
        compose.onNodeWithTag("navSettings").assertExists()
    }
    @Test fun csvCommitUsesPreviewSnapshotAfterSettingsChange() {
        val report = fixture()
        compose.runOnUiThread { vm.save() }; compose.waitUntil(10000) { vm.state.value.saved }
        val file = File(app.cacheDir,"laboratory-import-test.csv")
        try {
            file.writeText("sample_id,aperture_um,mass,unit\n" + listOf("19000","12500","9500","4750","pan").mapIndexed { i,key -> "${report.provenance!!.sampleUuid},$key,${if(i == 4) 0 else (i+1)*10},g" }.joinToString("\n"))
            compose.runOnUiThread { vm.researchPage(Screen.LAB,report); vm.previewLabCsv(android.net.Uri.fromFile(file)) }
            compose.waitUntil(10000) { vm.state.value.labPreview != null }
            compose.onNodeWithText("Confirm import").performScrollTo(); screenshot("laboratory-preview")
            compose.runOnUiThread { vm.saveSettings(vm.state.value.settings.copy(configuration = DefaultFineConfiguration)) }
            compose.waitUntil(10000) { vm.state.value.settings.configuration == DefaultFineConfiguration }
            compose.runOnUiThread { vm.commitLabCsv(true) }
            compose.waitUntil(10000) { vm.state.value.labPreview == null && vm.state.value.laboratories.any { it.sampleUuid == report.provenance!!.sampleUuid } }
            assertEquals(DefaultCoarseConfiguration,vm.state.value.laboratories.single { it.sampleUuid == report.provenance!!.sampleUuid }.configuration)
        } finally { file.delete() }
    }
    @Test fun unreadableDraftAllowsHistoryAndRequiresExplicitDiscard() {
        val report = fixture(); val journal = File(app.drafts.root,"active.json"); val bytes = journal.readBytes()
        val store = ViewModelStore(); lateinit var fresh: GranulyxViewModel
        try {
            journal.writeText("{damaged")
            compose.runOnUiThread { fresh = GranulyxViewModel(app,SavedStateHandle()); store.put("fresh",fresh) }
            compose.waitUntil(15000) { fresh.state.value.ready }
            assertNotNull(fresh.state.value.draftProblem)
            assertTrue(File(app.drafts.directory(report.id),"original.jpg").isFile)
            compose.runOnUiThread { fresh.discardRecovered() }
            compose.waitUntil(10000) { fresh.state.value.draftProblem == null }
            assertNull(runBlocking { app.drafts.current() })
        } finally {
            compose.runOnUiThread { store.clear() }
            if(journal.exists()) journal.writeBytes(bytes)
        }
    }

    @Test fun sampleCanBeCreatedBeforeItsFirstPhotoAndLabEntry() {
        val label="new-sample-${UUID.randomUUID().toString().take(8)}"
        compose.runOnUiThread { vm.researchPage(Screen.LIBRARY,null) }
        compose.onNodeWithText("New sample ID").performScrollTo().performTextReplacement(label)
        compose.onNodeWithText("Add sample").performScrollTo().performClick()
        compose.waitUntil(10000) { vm.state.value.samples.any { it.label == label } }
        val sample=vm.state.value.samples.single { it.label == label }; samples += sample.id
        assertFalse(sample.locked); assertTrue(vm.state.value.links.none { it.sampleUuid == sample.id })
        assertEquals(sample.id,vm.state.value.sampleUuid)
    }

}
