package com.granulyx.fm

import android.graphics.Bitmap
import android.media.ExifInterface
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.data.*
import com.granulyx.fm.guide.*
import com.granulyx.fm.model.*
import com.granulyx.fm.ui.DisplayImages
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID

class UiStabilityInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GranulyxViewModel
    private lateinit var appearance: AppearancePreferences
    private val flags = mutableMapOf<ScreenTourKind, Boolean>()
    private val files = mutableListOf<File>()
    private val app get() = compose.activity.application as GranulyxApplication
    @Before fun before() {
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15000) { vm.state.value.ready }
        appearance = runBlocking { app.appearance.preferences.first() }
        runBlocking {
            app.appearance.save(AppearancePreferences())
            ScreenTourKind.entries.forEach { flags[it] = app.guidePreferences.screenTourHandled(it); app.guidePreferences.setScreenTourHandled(it, true) }
        }
    }
    @After fun after() {
        runBlocking { app.appearance.save(appearance); flags.forEach { (k,v) -> app.guidePreferences.setScreenTourHandled(k,v) } }
        files.forEach { it.deleteRecursively() }
    }
    private fun layout(width: Int, fontScale: Float) {
        compose.runOnUiThread {
            val guide = ViewModelProvider(compose.activity, GuideViewModel.Factory)[GuideViewModel::class.java]
            compose.activity.setContent { CompositionLocalProvider(LocalDensity provides Density(compose.activity.resources.displayMetrics.density, fontScale)) {
                Box(Modifier.width(width.dp).fillMaxHeight()) { GranulyxApp(vm, guide) }
            } }
        }
    }
    private fun screenshot(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        // Native window drawing can trail Compose semantics after a guide closes.
        android.os.SystemClock.sleep(250)
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(app.filesDir,"verification/$name.png").apply {
                parentFile!!.mkdirs()
                outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
            }
            bitmap.recycle()
        }
    }
    private fun injectLockedSample() {
        compose.runOnUiThread {
            val project = ProjectRecord("ui-test-project", "Long project name that wraps on a small screen", 1)
            val sample = SampleRecord("ui-test-sample", project.id, "UI specimen", 1, locked = true)
            vm.mutable.value = vm.state.value.copy(projects = listOf(project), projectId = project.id, samples = listOf(sample), sampleUuid = sample.id, sampleId = sample.label)
        }
    }
    private fun assertSampleBounds() {
        compose.onNodeWithTag("sampleProject").performScrollTo()
        // Clipped bounds are empty for controls below the viewport at 200% text.
        // Compare actual layout positions, including the off-screen rows.
        fun bounds(tag: String): androidx.compose.ui.geometry.Rect {
            val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
            return androidx.compose.ui.geometry.Rect(node.positionInRoot, androidx.compose.ui.geometry.Size(node.size.width.toFloat(), node.size.height.toFloat()))
        }
        val label = bounds("sampleProject")
        val add = bounds("newSample")
        val choose = bounds("chooseSample")
        val repeated = bounds("repeatSampleExplanation")
        assertTrue("Project label $label overlaps buttons $add / $choose", label.bottom <= minOf(add.top, choose.top))
        assertTrue("Repeated-photo explanation $repeated overlaps buttons $add / $choose", repeated.top >= maxOf(add.bottom, choose.bottom))
        assertFalse("Action buttons overlap", add.overlaps(choose))
        compose.onNodeWithTag("newSample").assertHeightIsAtLeast(48.dp)
    }
    @Test fun sampleControlsHaveSeparateBounds() {
        injectLockedSample(); compose.onNodeWithTag("navCapture").performClick(); assertSampleBounds()
    }
    @Test fun sampleControlsWrapAt320DpAnd200PercentTextInDarkTheme() {
        runBlocking { app.appearance.save(AppearancePreferences(theme = ThemePreference.DARK)) }
        injectLockedSample(); layout(320,2f)
        compose.onNodeWithTag("navCapture").performClick(); assertSampleBounds()
        compose.onNodeWithTag("continueCapture").performScrollTo().assertIsDisplayed()
        screenshot("portrait-320dp-200percent")
    }
    @Test fun screenObservationCannotOverwritePendingNavigation() {
        compose.runOnUiThread { vm.go(Screen.LIBRARY); val id = vm.state.value.pendingNavigation!!.id; vm.screenShown(Screen.SETTINGS); vm.acknowledgeNavigation("stale-command"); assertEquals(id, vm.state.value.pendingNavigation!!.id) }
        compose.onNodeWithText("Projects and samples").assertIsDisplayed()
        compose.waitUntil(5000) { vm.state.value.pendingNavigation == null }
        compose.runOnUiThread { vm.go(Screen.HOME) }
        compose.onNodeWithTag("newAnalysis").assertExists()
    }
    @Test fun deliberateTabSelectionSupersedesOlderNavigationRequest() {
        compose.runOnUiThread { vm.go(Screen.LIBRARY); vm.mainTabSelected(); assertNull(vm.state.value.pendingNavigation) }
        compose.onNodeWithTag("navHistory").performClick()
        compose.onNodeWithTag("historySearch").assertIsDisplayed()
        compose.waitUntil(5000) { vm.state.value.screen == Screen.HISTORY }
        compose.onNode(hasText("Projects and samples") and !hasClickAction()).assertDoesNotExist()
    }
    @Test fun settingsSubpageSurvivesSwitchingAndRepeatedSelectedTab() {
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithTag("densityInput").performScrollTo().performTextReplacement("2799")
        compose.runOnUiThread { vm.go(Screen.CLEANER) }
        compose.waitUntil(5000) { vm.state.value.screen == Screen.CLEANER && vm.state.value.pendingNavigation == null }
        compose.onNodeWithTag("navHistory").performClick()
        compose.onNodeWithTag("navSettings").performClick()
        compose.waitUntil(5000) { vm.state.value.screen == Screen.CLEANER }
        repeat(3) { compose.onNodeWithTag("navSettings").performClick() }
        assertEquals(Screen.CLEANER, vm.state.value.screen)
        pressBack()
        compose.onNodeWithTag("densityInput").performScrollTo().assertTextContains("2799")
        pressBack(); compose.onNodeWithTag("newAnalysis").assertExists()
    }
    @Test fun mainTabsDoNotLeaveOutgoingContentDuringTransition() {
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithTag("navHistory").performClick()
            compose.mainClock.advanceTimeBy(32)
            compose.onNodeWithTag("historySearch").assertIsDisplayed()
            compose.onNodeWithTag("newAnalysis").assertDoesNotExist()
            compose.onNodeWithTag("navCapture").performClick()
            compose.mainClock.advanceTimeBy(32)
            compose.onNodeWithTag("sampleId").assertIsDisplayed()
            compose.onNodeWithTag("historySearch").assertDoesNotExist()
        } finally { compose.mainClock.autoAdvance = true }
    }
    @Test fun displayCacheBoundsOrientationAndChangedFiles() {
        val dir = File(app.cacheDir, "ui-images-${UUID.randomUUID()}").apply { mkdirs() }; files += dir
        val file = File(dir, "photo.jpg")
        fun write(w: Int,h: Int) { Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888).let { b -> file.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG,90,it) }; b.recycle() } }
        write(2560,1280)
        ExifInterface(file.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "6"); saveAttributes() }
        val first = runBlocking { DisplayImages.load(file.path,true,1024) }!!
        assertTrue(maxOf(first.width,first.height) <= 1024); assertTrue(first.height > first.width)
        assertSame(first,runBlocking { DisplayImages.load(file.path,true,1024) })
        write(800,400)
        val next = runBlocking { DisplayImages.load(file.path,true,1024) }!!
        assertNotSame(first,next); assertFalse(first.isRecycled)
        assertTrue(DisplayImages.cachedBytes <= 16*1024*1024)
        assertNull(runBlocking { DisplayImages.load(File(dir,"missing.jpg").path,false) })
    }
    @Test fun imagePressureAndTrimKeepVisibleBitmapAndScientificDraft() {
        val dir = File(app.cacheDir,"ui-pressure-${UUID.randomUUID()}").apply { mkdirs() }; files += dir
        val source = Bitmap.createBitmap(2048,1536,Bitmap.Config.ARGB_8888)
        try {
            val firstFile = File(dir,"first.jpg"); firstFile.outputStream().use { source.compress(Bitmap.CompressFormat.JPEG,80,it) }
            val visible = runBlocking { DisplayImages.load(firstFile.path,false) }!!
            compose.runOnUiThread { vm.sampleId("Pressure test draft") }
            repeat(12) { index ->
                source.eraseColor(android.graphics.Color.rgb(index*10,70,100))
                val file = File(dir,"photo-$index.jpg"); file.outputStream().use { source.compress(Bitmap.CompressFormat.JPEG,80,it) }
                assertNotNull(runBlocking { DisplayImages.load(file.path,false) })
                assertTrue(DisplayImages.cachedBytes <= 16*1024*1024)
            }
            compose.runOnUiThread { app.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) }
            assertEquals(0,DisplayImages.cachedBytes); assertFalse(visible.isRecycled)
            assertEquals(2048,visible.width); assertEquals("Pressure test draft",vm.state.value.sampleId)
            assertNotSame(visible,runBlocking { DisplayImages.load(firstFile.path,false) })
        } finally { source.recycle() }
    }
    @Test fun navigationLabelsAndDraftSurviveWideShortLargeTextLayouts() {
        for(theme in listOf(ThemePreference.LIGHT,ThemePreference.DARK)) {
            runBlocking { app.appearance.save(AppearancePreferences(theme = theme,reduceMotion = true,reduceTransparency = true)) }
            compose.runOnUiThread {
                val guide = ViewModelProvider(compose.activity,GuideViewModel.Factory)[GuideViewModel::class.java]
                compose.activity.setContent { CompositionLocalProvider(LocalDensity provides Density(1f,2f)) {
                    Box(Modifier.requiredSize(650.dp,320.dp).consumeWindowInsets(WindowInsets.safeDrawing)) { GranulyxApp(vm,guide) }
                } }
            }
            compose.onNodeWithTag("navCapture").performScrollTo().performClick()
            compose.onNodeWithTag("navCapture").assertIsSelected().assertHeightIsAtLeast(48.dp)
            compose.runOnUiThread { vm.sampleId("Wide draft") }
            compose.onNodeWithTag("navSettings").performScrollTo().performClick(); compose.onNodeWithTag("navCapture").performScrollTo().performClick()
            compose.onNodeWithTag("sampleId").performScrollTo().assertTextContains("Wide draft")
            compose.onNodeWithTag("continueCapture").performScrollTo().assertIsDisplayed()
        }
    }
    @Test fun actualLandscapeAtLargeTextKeepsCaptureAndGuideReachable() {
        val originalOrientation = compose.activity.requestedOrientation
        try {
            compose.runOnUiThread { compose.activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            compose.waitUntil(15000) { compose.activity.window.decorView.width > compose.activity.window.decorView.height && compose.activity.window.decorView.display != null }
            for(theme in listOf(ThemePreference.LIGHT,ThemePreference.DARK)) {
                runBlocking { app.appearance.save(AppearancePreferences(theme = theme,reduceMotion = true)) }
                compose.runOnUiThread {
                    val guide = ViewModelProvider(compose.activity,GuideViewModel.Factory)[GuideViewModel::class.java]
                    compose.activity.setContent { CompositionLocalProvider(LocalDensity provides Density(compose.activity.resources.displayMetrics.density,2f)) { GranulyxApp(vm,guide) } }
                }
                compose.onNodeWithTag("navCapture").performScrollTo().performClick()
                compose.onNodeWithTag("sampleId").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("continueCapture").performScrollTo().assertIsDisplayed()
                compose.runOnUiThread { ViewModelProvider(compose.activity,ScreenTourViewModel.Factory)[ScreenTourViewModel::class.java].start(ScreenTourPhase.SETUP) }
                compose.onNodeWithTag("screenTourNext").assertIsDisplayed().performClick()
                compose.onNodeWithTag("screenTourSkip").assertIsDisplayed().performClick()
                compose.waitUntil(5000) { compose.onAllNodesWithTag("screenTourSkip").fetchSemanticsNodes().isEmpty() }
                compose.onNodeWithTag("continueCapture").performScrollTo().assertIsDisplayed()
                screenshot("landscape-${theme.name.lowercase()}")
            }
        } finally { compose.runOnUiThread { compose.activity.requestedOrientation = originalOrientation } }
    }
    @Test fun denseParticleListIsLazyAndSelectionSurvivesResultTabs() {
        val dir = File(app.cacheDir,"ui-analysis-${UUID.randomUUID()}").apply { mkdirs() }; files += dir
        InstrumentationRegistry.getInstrumentation().context.assets.open("synthetic-dark.jpg").use { input -> File(dir,"original.jpg").outputStream().use { input.copyTo(it) } }
        val base = runBlocking { app.pipeline.analyze(AnalysisRequest(UUID.randomUUID().toString(),"UI fixture",dir.path,"synthetic test","fixture",1,CalibrationProfile(printScaleVerified = true),DefaultCoarseConfiguration,MassAssumptions(),false)) {} }
        val report = base.copy(particles = List(1000) { base.particles.first().copy(id = (it+1).toLong()) })
        compose.runOnUiThread { vm.mutable.value = vm.state.value.copy(result = report, saved = false, stagingDirectory = dir.path); vm.go(Screen.RESULTS) }
        compose.onNodeWithTag("resultTab2").performClick()
        compose.onAllNodes(hasTestTag("particle_1000")).assertCountEquals(0)
        compose.onNodeWithTag("particleList").performScrollToNode(hasTestTag("particle_1000"))
        compose.onNodeWithTag("particle_1000").performClick()
        compose.onNodeWithText("Particle 1000 · accepted").performScrollTo().assertExists()
        compose.onNodeWithTag("resultTab0").performClick(); compose.onNodeWithTag("resultTab2").performClick()
        compose.onNodeWithText("Particle 1000 · accepted").performScrollTo().assertExists()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("inspectorImage").fetchSemanticsNodes().isNotEmpty() }
        compose.runOnUiThread { app.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) }
        compose.onNodeWithTag("inspectorImage").assertExists()
        compose.onNodeWithText("Particle 1000 · accepted").assertExists()
    }
}
