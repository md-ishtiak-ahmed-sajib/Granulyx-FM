package com.granulyx.fm

import android.net.Uri
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.data.UserSettings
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
    private val fixtureIds = mutableListOf<String>()
    @Before fun before() {
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15_000) { vm.state.value.ready }
        previousSettings = vm.state.value.settings
        compose.runOnUiThread { vm.saveSettings(UserSettings(profile = CalibrationProfile(printScaleVerified = true))) }
        compose.waitUntil(10_000) { vm.state.value.settings.profile.printScaleVerified }
    }
    @After fun after() {
        val app = compose.activity.application as GranulyxApplication
        runBlocking { withContext(Dispatchers.IO) {
            // Remove only IDs created by this test; never clear user history.
            val olderFixtures = app.repository.observeHistory().first().filter { it.sampleId in setOf("workflow-first","workflow-second") }
                .filter { app.repository.get(it.id)?.report?.capture?.cameraId == "fixture-camera" }.map { it.id }
            (fixtureIds + olderFixtures).distinct().forEach { id ->
                app.database.openHelper.writableDatabase.execSQL("DELETE FROM reports WHERE id = ?",arrayOf(id))
                app.repository.directory(id).deleteRecursively()
                File(app.cacheDir,"captures/$id").deleteRecursively()
            }
        } }
        compose.runOnUiThread { vm.saveSettings(previousSettings) }
        compose.waitUntil(10_000) { vm.state.value.settings == previousSettings }
    }
    private fun capture(sample: String, valid: Boolean = true): String {
        var file: File? = null
        compose.runOnUiThread { vm.sampleId(sample); file = vm.beginCapture("fixture-camera") }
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
    @Test fun acceptedFixtureCanSaveReopenCompareAndExportOffline() {
        val first = capture("workflow-first")
        assertTrue(vm.state.value.analysis.toString(), vm.state.value.analysis is AnalysisState.Completed)
        compose.onNodeWithText("workflow-first").assertExists()
        assertNull(vm.state.value.result!!.fm.fm)
        assertEquals(3,vm.state.value.result!!.particles.size)
        assertEquals(64,vm.state.value.result!!.capture.sourceSha256!!.length)
        save()
        val second = capture("workflow-second")
        save()
        compose.waitUntil(10_000) { vm.state.value.history.any { it.id == second } }
        compose.runOnUiThread { vm.open(first) }
        compose.waitUntil(10_000) { vm.state.value.result?.id == first && vm.state.value.stagingDirectory == null }
        assertTrue(vm.imageFile(vm.state.value.result!!,"original.jpg").isFile)
        compose.runOnUiThread { vm.select(first); vm.select(second); vm.compare() }
        compose.waitUntil(10_000) { vm.state.value.screen == Screen.COMPARE }
        assertEquals(2,vm.state.value.comparison.size)
        compose.runOnUiThread { vm.open(first) }
        compose.waitUntil(10_000) { vm.state.value.screen == Screen.RESULTS }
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
        compose.runOnUiThread { vm.sampleId("cancelled-fixture"); source = vm.beginCapture(); vm.cancel(); vm.captured(source!!.parentFile!!.name) }
        fixtureIds += source!!.parentFile!!.name
        assertEquals(AnalysisState.Cancelled,vm.state.value.analysis)
        assertNull(vm.state.value.result)
        assertFalse(vm.state.value.busy)
    }
}
