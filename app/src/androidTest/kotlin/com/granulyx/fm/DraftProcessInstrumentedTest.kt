package com.granulyx.fm

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.model.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID

/** Run seed and check in different processes; the adb harness force-stops between them. */
class DraftProcessInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun privateDraftSurvivesForceStop() {
        val action = InstrumentationRegistry.getArguments().getString("probeAction")
        Assume.assumeNotNull(action) // Explicit harness only: ordinary suites must not leave a draft.
        val app = compose.activity.application as GranulyxApplication
        lateinit var vm: GranulyxViewModel
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15000) { vm.state.value.ready }
        val marker = File(app.filesDir,"lifecycle-probe.json")
        if(action!!.startsWith("seed-")) {
            require(!marker.exists() && runBlocking { app.drafts.current() == null }) { "Preserve any real draft." }
            val sample = installTestSample(app,"process-test-${UUID.randomUUID().toString().take(8)}")
            val tray = installTestTray(app,CalibrationProfile())
            val id = UUID.randomUUID().toString(); val directory = app.drafts.directory(id).apply { mkdirs() }
            val request = AnalysisRequest(id,sample.label,directory.path,"synthetic-device","synthetic-camera",123,CalibrationProfile(printScaleVerified = true),DefaultCoarseConfiguration,MassAssumptions(),provenance = RunProvenance(sample.id,sample.projectId,UUID.randomUUID().toString(),456,"synthetic-process",verificationId = tray))
            val target = File(directory,if(action == "seed-partial") "original.partial.jpg" else "original.jpg")
            InstrumentationRegistry.getInstrumentation().context.assets.open("synthetic-dark.jpg").use { input -> target.outputStream().use { input.copyTo(it) } }
            val result = if(action == "seed-completed") runBlocking { app.pipeline.analyze(request) {} } else null
            val draft = DraftSession(id,request,if(result != null) DraftPhase.COMPLETED else if(action == "seed-partial") DraftPhase.CAPTURE_PENDING else DraftPhase.PROCESSING,result)
            runBlocking { app.drafts.put(draft) }; marker.writeText(ReportJson.encodeToString(draft))
        } else {
            val seeded = ReportJson.decodeFromString<DraftSession>(marker.readText())
            try {
                assertEquals(seeded,vm.state.value.recoveredDraft)
                compose.runOnUiThread { vm.resumeRecovered() }
                if(action == "check-partial") {
                    compose.waitUntil(10000) { vm.state.value.message?.contains("did not finish") == true }
                    assertNull(vm.state.value.result); assertFalse(vm.state.value.busy)
                } else {
                    compose.waitUntil(60000) { vm.state.value.result != null && !vm.state.value.busy }
                    val result = vm.state.value.result!!
                    assertEquals(seeded.id,result.id); assertEquals(seeded.request.assumptions,result.assumptions)
                    if(seeded.result != null) assertEquals(seeded.result,result)
                }
            } finally {
                runBlocking { app.drafts.current()?.takeIf { it.id == seeded.id }?.let { app.drafts.discard(it.id) }
                    withContext(Dispatchers.IO) {
                        val p = seeded.request.provenance!!
                        app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ? OR ownerId = ?",arrayOf(p.sampleUuid,p.sampleUuid))
                        app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ?",arrayOf(p.verificationId))
                        marker.delete()
                    }
                }
            }
        }
    }
}
