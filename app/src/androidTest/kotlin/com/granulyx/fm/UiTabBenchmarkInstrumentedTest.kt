package com.granulyx.fm

import android.os.*
import android.view.FrameMetrics
import android.view.MotionEvent
import android.view.Window
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.data.AppearancePreferences
import com.granulyx.fm.data.ThemePreference
import com.granulyx.fm.model.AnalysisSummary
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue

/** Identical native-input workload can run against both pre-repair and repaired APKs. */
class UiTabBenchmarkInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun rapidTabsWith500TestOwnedReports() {
        Assume.assumeFalse("Physical-device frame timing is measured on the Pixel; emulator navigation has separate functional checks", Build.HARDWARE in setOf("ranchu", "goldfish"))
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = compose.activity.application as GranulyxApplication
        lateinit var vm: GranulyxViewModel
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15000) { vm.state.value.ready }
        val previous = runBlocking { app.appearance.preferences.first() }
        val controlled = AppearancePreferences(theme = ThemePreference.LIGHT)
        runBlocking { app.appearance.save(controlled) }
        compose.waitUntil(5000) { vm.state.value.appearance == controlled }
        // Reflect the primary constructor to retain every runtime field. This avoids
        // coupling this before/after benchmark to the changed navigation contract.
        compose.runOnUiThread {
            val state = vm.state.value
            val components = state.javaClass.methods.filter { it.name.matches(Regex("component[0-9]+")) }.sortedBy { it.name.removePrefix("component").toInt() }
            val values = components.map { it.invoke(state) }.toTypedArray()
            // History is component10 in both versions. ART orders reflected fields
            // alphabetically, so field enumeration cannot supply constructor order.
            assertSame(state.history, values[9])
            values[9] = List(500) { n -> AnalysisSummary("ui-benchmark-$n","UI specimen $n",n.toLong(),1000,null,"GEOMETRIC") }
            val constructor = state.javaClass.constructors.single { it.parameterCount == values.size }
            vm.mutable.value = constructor.newInstance(*values) as AppState
        }
        val positions = listOf("Home","Capture","History","Settings").associateWith { name ->
            val bounds = compose.onNodeWithTag("nav$name").fetchSemanticsNode().boundsInWindow
            bounds.center
        }
        fun tap(name: String) {
            val point = positions.getValue(name)
            val time = SystemClock.uptimeMillis()
            MotionEvent.obtain(time,time,MotionEvent.ACTION_DOWN,point.x,point.y,0).let { assertTrue(instrumentation.uiAutomation.injectInputEvent(it,true)); it.recycle() }
            MotionEvent.obtain(time,time+1,MotionEvent.ACTION_UP,point.x,point.y,0).let { assertTrue(instrumentation.uiAutomation.injectInputEvent(it,true)); it.recycle() }
        }
        val thread = HandlerThread("ui-frame-evidence").apply { start() }
        val frames = ConcurrentLinkedQueue<Pair<Long,Long>>()
        val listener = Window.OnFrameMetricsAvailableListener { _, m, _ ->
            val main = listOf(FrameMetrics.INPUT_HANDLING_DURATION, FrameMetrics.ANIMATION_DURATION, FrameMetrics.LAYOUT_MEASURE_DURATION, FrameMetrics.DRAW_DURATION).sumOf { m.getMetric(it).coerceAtLeast(0) }
            frames += m.getMetric(FrameMetrics.TOTAL_DURATION) to main
        }
        val results = JSONArray()
        val label = InstrumentationRegistry.getArguments().getString("uiProfileLabel","current")!!.replace(Regex("[^a-zA-Z0-9-]"),"")
        val runs = InstrumentationRegistry.getArguments().getString("uiProfileRuns","3")!!.toInt().also { require(it in 1..3) }
        val cycles = InstrumentationRegistry.getArguments().getString("uiProfileCycles","8")!!.toInt().also { require(it in 1..64) }
        fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }
        try {
            compose.waitForIdle()
            compose.runOnUiThread { compose.activity.window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper)) }
            repeat(2) { positions.keys.forEach { tap(it); SystemClock.sleep(200) } }
            repeat(runs) { run ->
                frames.clear()
                shell("dumpsys gfxinfo com.granulyx.fm reset")
                repeat(cycles) { positions.keys.forEach { tap(it); SystemClock.sleep(100) } }
                SystemClock.sleep(300)
                val totals = frames.map { it.first / 1e6 }.sorted()
                val main = frames.map { it.second / 1e6 }
                val raw = shell("dumpsys gfxinfo com.granulyx.fm framestats")
                File(app.filesDir,"verification/ui-gfx-$label-${run+1}.txt").apply { parentFile!!.mkdirs(); writeText(raw) }
                val totalFrames = Regex("Total frames rendered: ([0-9]+)").find(raw)!!.groupValues[1].toInt()
                val missedFrames = Regex("Janky frames: ([0-9]+)").find(raw)!!.groupValues[1].toInt()
                assertTrue("No frames recorded", totals.isNotEmpty())
                results.put(JSONObject().put("run",run+1).put("frames",totals.size).put("gfx_frames",totalFrames).put("gfx_missed",missedFrames).put("gfx_missed_percent",100.0*missedFrames/totalFrames).put("p95_total_ms",totals[((totals.size-1)*.95).toInt()]).put("p99_total_ms",totals[((totals.size-1)*.99).toInt()]).put("max_main_work_ms",main.max()).put("main_work_over_100ms",main.count { it > 100 }))
                assertTrue("Warm main-thread work exceeded 100 ms", main.max() <= 100)
            }
            compose.waitForIdle()
            compose.onNodeWithTag("navSettings").assertIsSelected()
            compose.onAllNodesWithTag("historySearch").assertCountEquals(0)
            compose.onAllNodesWithTag("sampleId").assertCountEquals(0)
            File(app.filesDir,"verification/ui-profile-$label.json").apply { parentFile!!.mkdirs(); writeText(JSONObject().put("theme","LIGHT").put("reports",500).put("switches_per_run",cycles*4).put("pause_ms",100).put("runs",results).toString(2)) }
        } finally {
            compose.activity.window.removeOnFrameMetricsAvailableListener(listener); thread.quitSafely()
            runBlocking { app.appearance.save(previous) }
        }
    }
}
