package com.granulyx.fm

import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.*
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.data.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID

class QuickPhotoWorkflowInstrumentedTest {
    @get:Rule val permission=androidx.test.rule.GrantPermissionRule.grant(android.Manifest.permission.CAMERA)
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GranulyxViewModel
    private lateinit var original: UserSettings
    private lateinit var app: GranulyxApplication
    private val samples=mutableListOf<String>(); private val runs=mutableListOf<String>(); private var verification: String?=null
    @Before fun before() {
        compose.runOnUiThread { app=compose.activity.application as GranulyxApplication; vm=ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15000) { vm.state.value.ready }
        runBlocking {
            val left=app.drafts.current()
            if(left != null && left.request.sampleId.startsWith("quick-") && left.request.cameraId in listOf("import","synthetic-quick-camera") && app.research.observeVerifications().first().any { it.id == left.request.provenance?.verificationId && it.trayId == "synthetic-quick-only" }) {
                app.drafts.discard(left.id)
                app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ?",arrayOf(left.request.provenance!!.sampleUuid))
                app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ?",arrayOf(left.request.provenance!!.verificationId))
            }
        }
        Assume.assumeTrue("Preserve any real draft",runBlocking { app.drafts.current() == null })
        original=runBlocking { app.settings.load() }
        val profile=quickReferenceProfile()
        verification=UUID.randomUUID().toString()
        runBlocking { app.research.saveVerification(TrayVerification(verification!!,"synthetic-quick-only",profile,1,100.0,List(4){30.0},true)); app.settings.save(original.copy(quickProfile=profile)) }
        compose.runOnUiThread { vm.saveSettings(original.copy(quickProfile=profile)); vm.applyCaptureProtocol(CaptureProtocol.QUICK_REFERENCE);vm.confirmFlatSurface(true) }
        compose.waitUntil(10000) { vm.state.value.trayReady }
        val sample=installTestSample(app,"quick-${UUID.randomUUID().toString().take(8)}");samples+=sample.id
        compose.runOnUiThread { vm.selectSample(sample) }
        compose.onNodeWithTag("navCapture").performClick()
        compose.onNodeWithTag("continueCapture").assertExists()
    }
    @After fun after() {
        if(!::original.isInitialized) return
        runBlocking { withContext(Dispatchers.IO) {
            app.drafts.current()?.takeIf { it.id in runs }?.let { app.drafts.discard(it.id) }
            runs.forEach { id -> app.database.openHelper.writableDatabase.execSQL("DELETE FROM analysis_links WHERE reportId = ?",arrayOf(id));app.database.openHelper.writableDatabase.execSQL("DELETE FROM reports WHERE id = ?",arrayOf(id)); val directory=app.repository.directory(id); require(directory.canonicalFile.parentFile == File(app.filesDir,"analyses").canonicalFile);directory.deleteRecursively() }
            samples.forEach { id -> app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ? OR ownerId = ?",arrayOf(id,id)) }
            verification?.let { app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ?",arrayOf(it)) }
            app.settings.save(original)
        } }
    }
    private fun captureFixture() {
        var output: File?=null
        compose.runOnUiThread { output=vm.beginCapture("synthetic-quick-camera") }
        val file=requireNotNull(output); runs+=file.parentFile!!.name
        InstrumentationRegistry.getInstrumentation().context.assets.open("synthetic-quick.jpg").use { input -> file.outputStream().use { input.copyTo(it) } }
        compose.runOnUiThread { vm.captured(file.parentFile!!.name) }
        compose.waitUntil(20000) { vm.state.value.quickDraft != null && !vm.state.value.busy }
        compose.onNodeWithTag("quickAreaImage").assertExists()
    }
    private fun analyze(): AnalysisResult {
        compose.onNodeWithTag("analyzeQuickArea").performScrollTo().performClick()
        compose.waitUntil(60000) { !vm.state.value.busy }
        return requireNotNull(vm.state.value.result) { vm.state.value.analysis.toString() }
    }
    private fun screenshot(name: String) {
        compose.waitForIdle()
        val bitmap=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val file=File(app.cacheDir,"quick-photo-evidence/$name.png");file.parentFile!!.mkdirs()
        try { file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) } } finally { bitmap.recycle() }
    }
    @Test fun quickCameraAreaReviewRecreationSaveReopenAndExport() {
        captureFixture()
        compose.onNodeWithTag("quickEdge0").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(480f/2200f) }
        compose.waitUntil(10000) { runBlocking { app.drafts.current() }?.request?.sampleRegion != null }
        compose.onNodeWithTag("quickAreaImage").performScrollTo().assertIsDisplayed()
        screenshot("area-review")
        compose.activityRule.scenario.recreate()
        compose.runOnUiThread { vm=ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.onNodeWithTag("quickAreaImage").assertExists()
        val area=requireNotNull(vm.state.value.quickDraft?.request?.sampleRegion)
        app.storageGuard.cleanup().use {
            compose.runOnUiThread { vm.analyzeQuickRegion(area) }
            assertFalse(vm.state.value.busy);assertNotNull(vm.state.value.quickDraft)
        }
        val report=analyze();assertEquals(3,report.particles.size);assertNull(report.fm.fm);assertTrue(report.flatSurfaceConfirmed)
        assertNull("Resolved storage warning must not remain on a completed result",vm.state.value.message)
        screenshot("quick-summary")
        compose.onNodeWithTag("resultTab3").performScrollTo().performClick()
        compose.onNodeWithText("Two marker cards verified",substring=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Four markers verified",substring=true).assertDoesNotExist()
        compose.onNodeWithTag("resultTab0").performScrollTo().performClick()
        compose.runOnUiThread { vm.save() }
        compose.waitUntil(15000) { vm.state.value.saved }
        compose.runOnUiThread { vm.open(report.id) }
        compose.waitUntil(15000) { vm.state.value.detailReport?.id == report.id }
        assertEquals(CaptureProtocol.QUICK_REFERENCE,vm.state.value.detailReport!!.calibration.profile.protocol)
        val target=File(app.cacheDir,"quick-photo-evidence/result.pdf");target.outputStream().use { ResearchPdfExporter.write(report,it) };assertTrue(target.length() > 0)
        compose.runOnUiThread { vm.reanalyze(report) }
        compose.waitUntil(60000) { !vm.state.value.busy && vm.state.value.result?.id != report.id }
        val reanalysis=requireNotNull(vm.state.value.result);runs+=reanalysis.id
        assertEquals(report.id,reanalysis.provenance!!.parentRunId);assertEquals(report.calibration.sampleRegion,reanalysis.calibration.sampleRegion);assertEquals(report.capture,reanalysis.capture)
    }
    @Test fun importedSourceProvenanceAndPendingReviewRecovery() {
        compose.runOnUiThread { vm.importQuickPhoto(Uri.parse("content://com.granulyx.fm.test.quick/fixture")) }
        compose.waitUntil(30000) { vm.state.value.quickDraft != null && !vm.state.value.busy || vm.state.value.message?.contains("failed",ignoreCase=true) == true }
        assertNotNull(vm.state.value.message,vm.state.value.quickDraft)
        val draft=requireNotNull(vm.state.value.quickDraft);runs+=draft.id
        assertEquals(DraftPhase.REGION_PENDING,runBlocking { app.drafts.current() }!!.phase)
        assertEquals(AcquisitionSource.IMPORT,draft.request.originalCapture!!.acquisitionSource)
        assertFalse(draft.request.originalCapture!!.acquisitionTimeKnown);assertEquals(0L,draft.request.originalCapture!!.createdAtEpochMs)
        val store=ViewModelStore();lateinit var fresh: GranulyxViewModel
        try {
            compose.runOnUiThread { fresh=GranulyxViewModel(app,SavedStateHandle());store.put("fresh",fresh) }
            compose.waitUntil(15000) { fresh.state.value.ready && fresh.state.value.recoveredDraft != null }
            compose.runOnUiThread { fresh.resumeRecovered() }
            compose.waitUntil(20000) { fresh.state.value.quickDraft != null }
            assertNull(fresh.state.value.result);assertEquals(draft.request.originalCapture,fresh.state.value.quickDraft!!.request.originalCapture)
        } finally { compose.runOnUiThread { store.clear() } }
        val report=analyze();assertFalse(report.capture.acquisitionTimeKnown);assertEquals("Unknown (imported photo)",report.capture.device)
    }
    @Test fun browsingGuidesDoesNotConfirmPreparationOrCapture() {
        compose.runOnUiThread { vm.confirmFlatSurface(false) }
        compose.onNodeWithTag("continueCapture").performScrollTo().assertIsNotEnabled()
        val tour=ViewModelProvider(compose.activity)[com.granulyx.fm.guide.ScreenTourViewModel::class.java]
        compose.runOnUiThread { tour.start(com.granulyx.fm.guide.ScreenTourPhase.SETUP);tour.next();tour.next() }
        compose.onNodeWithText("Use dry coarse stones with gaps.",substring=true).assertExists()
        compose.runOnUiThread { tour.next();tour.next() }
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithTag("themeSYSTEM").assertExists()
        compose.runOnUiThread { tour.start(com.granulyx.fm.guide.ScreenTourPhase.SETTINGS);repeat(4){tour.next()} }
        compose.onNodeWithText("Export the two marker cards.",substring=true).assertExists()
        compose.runOnUiThread { tour.close() }
        assertFalse(vm.state.value.flatSurfaceConfirmed);assertNull(runBlocking { app.drafts.current() });assertNull(vm.state.value.result)
        screenshot("quick-settings")
    }
    @Test fun realQuickPreviewUsesTwoMarkerGuidanceAndNeverCapturesDuringTour() {
        compose.onNodeWithTag("continueCapture").performScrollTo().assertIsEnabled().performClick()
        try { compose.waitUntil(20000) { compose.onAllNodesWithTag("cameraPreview").fetchSemanticsNodes().size == 1 } }
        catch(e: Throwable) { screenshot("quick-camera-failure");throw AssertionError("Quick camera did not open: screen=${vm.state.value.screen}, busy=${vm.state.value.busy}, message=${vm.state.value.message}",e) }
        compose.waitUntil(20000) { compose.onAllNodesWithText("Markers 0/2",substring=true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("captureAnalyze").assertIsNotEnabled()
        compose.onNodeWithText("Capture and review area").assertExists()
        val tour=ViewModelProvider(compose.activity)[com.granulyx.fm.guide.ScreenTourViewModel::class.java]
        compose.runOnUiThread { tour.start(com.granulyx.fm.guide.ScreenTourPhase.CAMERA);tour.next() }
        compose.onNodeWithText("Include markers 10 and 11",substring=true).assertExists()
        compose.runOnUiThread { tour.close() }
        screenshot("quick-camera")
        assertNull(runBlocking { app.drafts.current() });assertNull(vm.state.value.result)
        compose.runOnUiThread { vm.go(Screen.SETUP) }
        compose.onNodeWithTag("continueCapture").assertExists()
    }

}
