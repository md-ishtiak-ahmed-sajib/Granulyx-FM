package com.granulyx.fm

import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.data.UserSettings
import com.granulyx.fm.data.ScreenTourKind
import com.granulyx.fm.guide.GuideViewModel
import com.granulyx.fm.guide.DemoExport
import com.granulyx.fm.model.*
import org.junit.*
import org.junit.Assert.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.zip.ZipFile

/** Synthetic images prove software wiring, not physical sieve accuracy. */
class ResearchWorkflowInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GranulyxViewModel
    private lateinit var previousSettings: UserSettings
    private var previousInvitation = false
    private var previousSettingsTour = false
    private val fixtureIds = mutableListOf<String>()
    private var verificationId: String? = null
    private val sampleIds = mutableListOf<String>()
    @Before fun before() {
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15_000) { vm.state.value.ready }
        previousSettings = vm.state.value.settings
        previousInvitation = runBlocking { (compose.activity.application as GranulyxApplication).guidePreferences.invitationHandled() }
        previousSettingsTour = runBlocking { (compose.activity.application as GranulyxApplication).guidePreferences.screenTourHandled(ScreenTourKind.SETTINGS) }
        verificationId = installTestTray(compose.activity.application as GranulyxApplication, CalibrationProfile())
        compose.waitUntil(10_000) { vm.state.value.verifications.any { it.id == verificationId } }
        compose.runOnUiThread { vm.saveSettings(UserSettings(profile = CalibrationProfile(printScaleVerified = true))) }
        compose.waitUntil(10_000) { vm.state.value.settings.profile.printScaleVerified && vm.state.value.verifications.any { it.id == verificationId } }
    }
    @After fun after() {
        val app = compose.activity.application as GranulyxApplication
        runBlocking { withContext(Dispatchers.IO) {
            // Remove only IDs created by this test; never clear user history.
            val olderFixtures = app.repository.observeHistory().first().filter { it.sampleId in setOf("workflow-first","workflow-second") }
                .filter { app.repository.get(it.id)?.report?.capture?.cameraId == "fixture-camera" }.map { it.id }
            (fixtureIds + olderFixtures).distinct().forEach { id ->
                app.database.openHelper.writableDatabase.execSQL("DELETE FROM analysis_links WHERE reportId = ?",arrayOf(id))
                app.database.openHelper.writableDatabase.execSQL("DELETE FROM reports WHERE id = ?",arrayOf(id))
                app.repository.directory(id).deleteRecursively()
                File(app.cacheDir,"captures/$id").deleteRecursively()
            }
        } }
        runBlocking { withContext(Dispatchers.IO) {
            verificationId?.let { app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ?",arrayOf(it)) }
            sampleIds.forEach { app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE ownerId = ? OR id = ?",arrayOf(it,it)) }
            app.drafts.current()?.takeIf { it.id in fixtureIds }?.let { app.drafts.discard(it.id) }
            app.settings.save(previousSettings)
        } }
        compose.runOnUiThread { vm.mutable.value = vm.state.value.copy(settings = previousSettings) }
        compose.waitUntil(10_000) { vm.state.value.settings == previousSettings }
        runBlocking { app.guidePreferences.setInvitationHandled(previousInvitation) }
        runBlocking { app.guidePreferences.setScreenTourHandled(ScreenTourKind.SETTINGS, previousSettingsTour) }
    }
    private fun capture(sample: String, valid: Boolean = true): String {
        var file: File? = null
        val specimen = installTestSample(compose.activity.application as GranulyxApplication,sample)
        sampleIds += specimen.id
        compose.runOnUiThread { vm.selectSample(specimen); file = vm.beginCapture("fixture-camera") }
        assertNotNull(vm.state.value.message ?: vm.state.value.toString(),file)
        val source = requireNotNull(file)
        fixtureIds += source.parentFile!!.name
        if (valid) InstrumentationRegistry.getInstrumentation().context.assets.open("synthetic-dark.jpg").use { input -> source.outputStream().use { input.copyTo(it) } }
        else source.writeBytes(byteArrayOf(1,2,3))
        compose.runOnUiThread { vm.captured(source.parentFile!!.name) }
        compose.waitUntil(60_000) { !vm.state.value.busy }
        return source.parentFile!!.name
    }
    private fun save() {
        compose.runOnUiThread { vm.save() }
        compose.waitUntil(15_000) { !vm.state.value.busy }
        assertTrue(vm.state.value.message, vm.state.value.saved)
    }
    @Test fun isolatedPilotRecovery() {
        Assume.assumeTrue(runBlocking { vm.app.drafts.current() == null })
        val app = compose.activity.application as GranulyxApplication
        val tag = java.util.UUID.randomUUID().toString()
        val csv = File(app.cacheDir,"$tag.csv")
        val output = File(app.cacheDir,"$tag.json")
        val file = File(app.cacheDir,"$tag-pilot.json")
        val store = PilotStore(file)
        val pilot = compose.runOnIdle { PilotViewModel(app,store) }
        fun ready() { compose.waitUntil(15000) { !pilot.state.value.busy } }
        ready()
        try {
            val id = capture("synthetic-pilot")
            save()
            val sample = vm.state.value.samples.single { it.id == sampleIds.last() }
            csv.writeText("sample_id,aperture_um,mass,unit\n" +
                listOf("19000","12500","9500","4750","pan").mapIndexed { i,k ->
                    "${sample.label},$k,${(i+1)*10},g"
                }.joinToString("\n"))
            compose.runOnUiThread { pilot.importCsv(Uri.fromFile(csv),sample,listOf(sample)) }
            ready()
            val kg = requireNotNull(pilot.state.value.imported).second
            assertEquals(.05,kg.last(),1e-9)
            assertFalse(file.exists())
            val sheet = PilotSheet(tag,sample.id,1,"kg",.15,kg,"synthetic",
                com.granulyx.fm.domain.PilotStudy.apertures,true)
            compose.runOnUiThread { pilot.save(sheet) }
            ready()
            val a = PilotAttempt(tag+"-a",sample.id,2,CaptureProtocol.CONTROLLED_TRAY,1,"")
            compose.runOnUiThread { pilot.record(a,id) }
            ready()
            assertEquals(pilot.state.value.notice,1,pilot.state.value.book!!.attempts.size)
            compose.runOnUiThread { pilot.record(a.copy(id=tag+"-b",repeat=2),id) }
            ready()
            assertTrue(pilot.state.value.notice.contains("already linked"))
            compose.runOnUiThread { pilot.export(Uri.fromFile(output)) }
            ready()
            val book = ReportJson.decodeFromString<PilotBook>(output.readText())
            assertEquals(book,store.read())
            assertEquals(id,book.attempts.single().reportId)
            val stats = com.granulyx.fm.domain.PilotStudy.stats(book,sample.id,a.protocol)
            val source = runBlocking { app.repository.get(id)!!.report!! }
            assertTrue("Expected known fixture exclusions. Block: ${book.attempts.single().blocked}", source.exclusions.isNotEmpty())
            assertEquals("Excluded particles",book.attempts.single().blocked)
            assertNull(stats.mae)
            assertEquals(1,stats.accepted)
            assertEquals(0,stats.usable)
            val snapshot = vm.state.value.copy(projectId=sample.projectId,samples=listOf(sample))
            compose.runOnUiThread {
                compose.activity.setContent { GranulyxTheme { Column { PilotPanel(snapshot,pilot) } } }
            }
            fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
            tap("Attempts")
            compose.onNodeWithText(sample.label,substring=true).performScrollTo().performClick()
            tap("Correct repeat 1")
            tap("Remove mistaken link and reopen repeat")
            compose.onNodeWithTag("Correction reason").performScrollTo().performTextReplacement("Wrong repeat")
            tap("Review correction")
            compose.onNodeWithText("Cancel").performClick()
            assertEquals(book,store.read())
            tap("Review correction")
            compose.onNodeWithText("Confirm correction").performClick()
            ready()
            val corrected = store.read()
            assertTrue(corrected.attempts.isEmpty())
            assertEquals(id,corrected.corrections.single().before.reportId)
            assertNotNull(runBlocking { app.repository.get(id)?.report })
            compose.runOnUiThread { pilot.preview(Uri.fromFile(output)) }
            ready()
            assertTrue(pilot.state.value.preview!!.conflicts.isNotEmpty())
            compose.onNodeWithText("Confirm restore").assertIsNotEnabled()
            compose.onNodeWithText("Cancel").performClick()
            val document = Uri.parse("content://com.granulyx.fm.test.quick/pilot/$tag")
            compose.runOnUiThread { pilot.export(document) }
            ready()
            assertTrue(file.delete())
            compose.runOnUiThread { pilot.refresh() }
            ready()
            compose.runOnUiThread { pilot.preview(document) }
            ready()
            assertFalse(file.exists())
            assertEquals(2,pilot.state.value.preview!!.additions)
            compose.onNodeWithText("Cancel").performClick()
            assertFalse(file.exists())
            compose.runOnUiThread { pilot.preview(document) }
            ready()
            compose.onNodeWithText("Confirm restore").performClick()
            ready()
            assertEquals(corrected,store.read())
            compose.runOnUiThread { pilot.preview(document) }
            ready()
            assertEquals(0,pilot.state.value.preview!!.additions)
            compose.onNodeWithText("Cancel").performClick()
            output.writeText("broken")
            compose.runOnUiThread { pilot.preview(Uri.fromFile(output)) }
            ready()
            assertNull(pilot.state.value.preview)
            assertEquals(corrected,store.read())
        } finally {
            File(InstrumentationRegistry.getInstrumentation().context.cacheDir,"pilot-$tag.json").delete()
            csv.delete()
            output.delete()
            if (file.exists() && store.read().sheets.singleOrNull()?.id == tag &&
                store.read().attempts.all { it.id.startsWith(tag) }) file.delete()
        }
    }

    @Test fun acceptedFixtureCanSaveReopenCompareAndExportOffline() {
        val first = capture("workflow-first")
        assertTrue(vm.state.value.analysis.toString(), vm.state.value.analysis is AnalysisState.Completed)
        compose.onNodeWithText("workflow-first").assertExists()
        assertNull(vm.state.value.result!!.fm.fm)
        assertEquals(3,vm.state.value.result!!.particles.size)
        assertEquals(64,vm.state.value.result!!.capture.sourceSha256!!.length)
        fun screenshot(name: String) {
            val file = File(compose.activity.filesDir,"verification/premium-$name.png").apply { parentFile!!.mkdirs() }
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!.let { bitmap -> file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }; bitmap.recycle() }
        }
        screenshot("result-summary")
        compose.onNodeWithTag("resultTab1").performClick()
        compose.onNodeWithText("Mass kg").assertExists()
        screenshot("result-gradation")
        compose.onNodeWithTag("resultTab2").performClick()
        compose.onNodeWithText("Particle overlay").assertExists()
        screenshot("result-particles")
        compose.onNodeWithTag("resultTab3").performClick()
        compose.onNodeWithText("Calibration and quality").assertExists()
        screenshot("result-details")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("resultTab3").assertIsSelected()
        assertEquals(first, vm.state.value.result?.id)
        assertFalse(vm.state.value.saved)
        compose.onNodeWithTag("navHome").performClick()
        try {
            compose.waitUntil(5000) { compose.onAllNodesWithTag("resumeResult").fetchSemanticsNodes().isNotEmpty() }
        } catch (failure: Throwable) {
            val s = vm.state.value
            File(compose.activity.filesDir,"verification/recreation-navigation.txt").writeText("screen=${s.screen}; result=${s.result?.id}; saved=${s.saved}; busy=${s.busy}; navigation=${s.pendingNavigation}\n" + compose.onRoot().printToString())
            screenshot("recreation-navigation")
            throw failure
        }
        compose.onNodeWithTag("resumeResult").performScrollTo().performClick()
        compose.onNodeWithTag("resultTab3").assertIsSelected()
        compose.onNodeWithTag("resultTab0").performClick()
        compose.onNodeWithTag("exportReport").assertIsNotEnabled()
        val unsaved = vm.state.value
        compose.runOnUiThread {
            val guide=ViewModelProvider(compose.activity,GuideViewModel.Factory)[GuideViewModel::class.java]
            guide.openHelp(); guide.startTour(); guide.demoSave(); guide.demoReopen(); guide.demoExport(DemoExport.ZIP)
            repeat(7) { guide.next() }; guide.close()
        }
        assertEquals(unsaved,vm.state.value)
        assertFalse(vm.state.value.saved)
        val reportBeforeGuide = vm.state.value.result
        val stagingBeforeGuide = vm.state.value.stagingDirectory
        val savedSettingsBeforeGuide = vm.state.value.settings
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithTag("settingsScreenGuide").performScrollTo().performClick()
        repeat(10) { compose.onNodeWithTag("screenTourNext").performClick() }
        assertEquals(reportBeforeGuide, vm.state.value.result)
        assertEquals(stagingBeforeGuide, vm.state.value.stagingDirectory)
        assertEquals(savedSettingsBeforeGuide, vm.state.value.settings)
        assertFalse(vm.state.value.saved)
        compose.onNodeWithTag("navHome").performClick()
        compose.onNodeWithTag("resumeResult").performScrollTo().performClick()
        compose.onNodeWithTag("exportReport").assertIsNotEnabled()
        // Replacement must wait for a successful save before changing the flow.
        compose.runOnUiThread { vm.requestNewAnalysis() }
        compose.onNodeWithTag("draftSave").performClick()
        compose.waitUntil(15_000) { !vm.state.value.busy && vm.state.value.saved && vm.state.value.replacementDestination == null }
        compose.onNodeWithTag("sampleId").assertExists()
        assertEquals(first, vm.state.value.result?.id)
        val second = capture("workflow-second")
        compose.runOnUiThread { vm.open(first) }
        compose.waitUntil(10_000) { vm.state.value.detailReport?.id == first }
        assertEquals(second, vm.state.value.result?.id)
        assertFalse(vm.state.value.saved)
        assertTrue(vm.imageFile(vm.state.value.detailReport!!,"original.jpg").isFile)
        compose.runOnUiThread { vm.go(Screen.RESULTS) }
        save()
        compose.waitUntil(10_000) { vm.state.value.history.any { it.id == second } }
        compose.runOnUiThread { vm.select(first); vm.select(second); vm.compare() }
        compose.waitUntil(10_000) { vm.state.value.screen == Screen.COMPARE }
        assertEquals(2,vm.state.value.comparison.size)
        compose.runOnUiThread { vm.open(first) }
        compose.waitUntil(10_000) { vm.state.value.detailId == first && vm.state.value.detailReport?.id == first }
        compose.onNodeWithTag("exportReport").performClick()
        compose.onNodeWithText("CSV · Sieve table").assertExists()
        compose.onNodeWithText("ZIP · Report and photographs").assertExists()
        androidx.test.espresso.Espresso.pressBack()
        val csv = File(compose.activity.cacheDir,"workflow-export.csv")
        val zip = File(compose.activity.cacheDir,"workflow-export.zip")
        val pdf = File(compose.activity.filesDir,"verification/synthetic-research-report.pdf").apply { parentFile!!.mkdirs() }
        try {
            compose.runOnUiThread { vm.clearMessage(); vm.export(Uri.fromFile(csv),"csv") }
            compose.waitUntil(10_000) { vm.state.value.message != null }
            assertEquals("Export complete.",vm.state.value.message)
            assertTrue(csv.readText().contains("VISIBLE_COARSE_ONLY"))
            assertTrue(csv.readText().contains("fm_unavailable_reason"))
            compose.runOnUiThread { vm.clearMessage(); vm.export(Uri.fromFile(zip),"zip") }
            compose.waitUntil(10_000) { vm.state.value.message != null }
            assertEquals("Export complete.",vm.state.value.message)
            ZipFile(zip).use { assertTrue(it.getEntry("$first/report.json") != null); assertTrue(it.getEntry("$first/original.jpg") != null) }
            compose.runOnUiThread { vm.clearMessage(); vm.export(Uri.fromFile(pdf),"pdf") }
            compose.waitUntil(10_000) { vm.state.value.message != null }
            assertEquals("Export complete.",vm.state.value.message)
            val renderer = PdfRenderer(ParcelFileDescriptor.open(pdf,ParcelFileDescriptor.MODE_READ_ONLY))
            try { assertTrue(renderer.pageCount >= 2) } finally { renderer.close() }
        } finally { csv.delete(); zip.delete() }
    }
    @Test fun unreadableCaptureProducesExplanationAndNoResult() {
        capture("invalid-fixture",valid=false)
        assertTrue(vm.state.value.analysis.toString(),vm.state.value.analysis is AnalysisState.Rejected)
        assertNull(vm.state.value.result)
        assertFalse(vm.state.value.saved)
        compose.onNodeWithText("Recapture").assertExists()
    }
    @Test fun cancelledCaptureIgnoresItsLateCallback() {
        var source: File? = null
        val specimen = installTestSample(compose.activity.application as GranulyxApplication,"cancelled-fixture"); sampleIds += specimen.id
        compose.runOnUiThread { vm.selectSample(specimen); source = vm.beginCapture(); vm.cancel(); vm.captured(source!!.parentFile!!.name) }; fixtureIds += source!!.parentFile!!.name
        fixtureIds += source!!.parentFile!!.name
        compose.waitUntil(10000) { !vm.state.value.busy && vm.state.value.recoveredDraft != null }
        assertEquals(DraftPhase.INTERRUPTED,runBlocking { (compose.activity.application as GranulyxApplication).drafts.current() }!!.phase)
        assertEquals(AnalysisState.Cancelled,vm.state.value.analysis)
        assertNull(vm.state.value.result)
        assertFalse(vm.state.value.busy)
    }
    @Test fun replacementFailurePreservesDraftAndDiscardIsExplicit() {
        val id = capture("workflow-first")
        val report = vm.state.value.result!!
        val stage = File(vm.state.value.stagingDirectory!!)
        compose.runOnUiThread { vm.requestNewAnalysis() }
        compose.waitUntil(5000) { vm.state.value.replacementDestination != null }
        compose.onNodeWithText("Keep this result?").assertExists()
        val original = File(stage, "original.jpg")
        val held = File(stage, "held-original.jpg")
        assertTrue(original.renameTo(held))
        try {
            compose.runOnUiThread { vm.save(replaceAfterSave = true) }
            compose.waitUntil(15_000) { !vm.state.value.busy }
            assertTrue(vm.state.value.message!!.startsWith("Save failed:"))
            assertEquals(report, vm.state.value.result)
            assertFalse(vm.state.value.saved)
            assertNotNull(vm.state.value.replacementDestination)
        } finally { assertTrue(held.renameTo(original)) }
        compose.runOnUiThread { vm.keepDraft() }
        assertEquals(id, vm.state.value.result?.id)
        compose.runOnUiThread { vm.requestNewAnalysis(); vm.discardDraft() }
        compose.waitUntil(10_000) { !vm.state.value.busy && vm.state.value.result == null }
        assertFalse(stage.exists())
    }
}
