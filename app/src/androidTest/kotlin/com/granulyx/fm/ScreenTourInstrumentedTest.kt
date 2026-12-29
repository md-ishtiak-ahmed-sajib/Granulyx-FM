package com.granulyx.fm

import android.Manifest
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.pressBack
import androidx.test.rule.GrantPermissionRule
import com.granulyx.fm.data.*
import com.granulyx.fm.guide.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.security.MessageDigest

class ScreenTourInstrumentedTest {
    @get:Rule val permission = GrantPermissionRule.grant(Manifest.permission.CAMERA)
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GranulyxViewModel
    private lateinit var tour: ScreenTourViewModel
    private lateinit var settings: UserSettings
    private lateinit var appearance: AppearancePreferences
    private var invitation = false
    private var verificationId: String? = null
    private var cameraSampleId: String? = null
    private val flags = mutableMapOf<ScreenTourKind, Boolean>()
    private val app get() = compose.activity.application as GranulyxApplication
    @Before fun before() {
        settings = runBlocking { app.settings.load() }
        appearance = runBlocking { app.appearance.preferences.first() }
        invitation = runBlocking { app.guidePreferences.invitationHandled() }
        ScreenTourKind.entries.forEach { flags[it] = runBlocking { app.guidePreferences.screenTourHandled(it) } }
        runBlocking {
            ScreenTourKind.entries.forEach { app.guidePreferences.setScreenTourHandled(it, true) }
            app.appearance.save(AppearancePreferences(reduceMotion = true))
        }
        compose.runOnUiThread {
            vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java]
            tour = ViewModelProvider(compose.activity, ScreenTourViewModel.Factory)[ScreenTourViewModel::class.java]
        }
        compose.waitUntil(15_000) { vm.state.value.ready }
    }
    @After fun after() {
        compose.runOnUiThread { tour.close() }
        runBlocking {
            verificationId?.let { app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ?",arrayOf(it)) }
            cameraSampleId?.let { app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ?",arrayOf(it)) }
            app.settings.save(settings); app.appearance.save(appearance)
            flags.forEach { (kind, handled) -> app.guidePreferences.setScreenTourHandled(kind, handled) }
            app.guidePreferences.setInvitationHandled(invitation)
        }
    }
    private fun click(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
    private fun next() {
        // Platform keyboard inset animations are outside Compose's idle clock.
        compose.waitUntil(5000) { compose.onNodeWithTag("screenTourNext").isDisplayed() }
        compose.onNodeWithTag("screenTourNext").assertIsEnabled().assertIsDisplayed().performClick()
    }
    private fun step(phase: ScreenTourPhase, index: Int) {
        compose.waitUntil(5000) { tour.state.value.phase == phase && tour.state.value.step == index }
        compose.onNodeWithTag("screenTourCoach").assertIsDisplayed()
        val target = screenTourSteps.getValue(phase)[index].target
        try { compose.waitUntil(5000) { compose.onNodeWithTag("screenTourTarget_${target.name}").isDisplayed() } } catch(e: Exception) { shot("unreachable-${target.name}");throw e }
        compose.onNodeWithTag("screenTourTarget_${target.name}").assertIsDisplayed()
        compose.onNodeWithTag("screenTourNext").assertHeightIsAtLeast(48.dp)
    }
    private fun files(root: File): Map<String, String> = if (!root.exists()) emptyMap() else root.walkTopDown().filter { it.isFile }.associate {
        it.relativeTo(root).path to MessageDigest.getInstance("SHA-256").digest(it.readBytes()).joinToString("") { b -> "%02x".format(b) }
    }
    private fun shot(name: String) {
        val file = File(app.filesDir, "verification/screen-tour-$name.png").apply { parentFile!!.mkdirs() }
        // SurfaceView pixels belong to the native window, not Compose's draw tree.
        val bitmap = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!
        bitmap.let { file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle() }
    }
    @Test fun settingsAllTenStepsReadWithoutScientificActions() {
        val photos = files(File(app.filesDir, "analyses")); val captures = files(File(app.cacheDir, "captures"))
        val history = vm.state.value.history
        compose.onNodeWithTag("navSettings").performClick(); click("settingsScreenGuide")
        repeat(10) { index ->
            step(ScreenTourPhase.SETTINGS, index)
            // Short landscape screens hide navigation to reserve the real target's space.
            if(compose.onAllNodesWithTag("navCapture").fetchSemanticsNodes().isNotEmpty()) compose.onNodeWithTag("navCapture").assertIsNotEnabled()
            if (index == 0 || index == 4 || index == 7) shot("settings-$index")
            next()
        }
        compose.onNodeWithTag("screenTourCoach").assertDoesNotExist()
        assertEquals(settings, runBlocking { app.settings.load() })
        assertEquals(photos, files(File(app.filesDir, "analyses"))); assertEquals(captures, files(File(app.cacheDir, "captures")))
        assertEquals(history, vm.state.value.history)
        click("settingsScreenGuide"); step(ScreenTourPhase.SETTINGS, 0)
        pressBack(); compose.onNodeWithTag("screenTourCoach").assertDoesNotExist()
        assertEquals(Screen.SETTINGS, vm.state.value.screen)
    }
    @Test fun realOptionalEditsAndInvalidSaveKeepDraftAndSavedTray() {
        compose.onNodeWithTag("navSettings").performClick(); click("settingsScreenGuide")
        step(ScreenTourPhase.SETTINGS, 0)
        compose.onNodeWithTag("themeDARK").performClick()
        compose.waitUntil(5000) { vm.state.value.appearance.theme == ThemePreference.DARK }
        compose.onNodeWithTag("reduceMotion").assertIsNotEnabled()
        next(); step(ScreenTourPhase.SETTINGS, 1)
        compose.onNodeWithTag("reduceMotion").performClick()
        compose.waitUntil(5000) { !vm.state.value.appearance.reduceMotion }
        next(); step(ScreenTourPhase.SETTINGS, 2)
        compose.onNodeWithTag("Dark matte ROI (off = light)").performClick()
        next(); next(); step(ScreenTourPhase.SETTINGS, 4)
        val saved = settings.profile.background.name.lowercase().replaceFirstChar { it.titlecase() }
        compose.onNodeWithTag("screenTourInfo").assertTextContains("Saved tray: $saved.", substring = true)
        compose.onNodeWithTag("screenTourInfo").assertTextContains("not saved", substring = true)
        assertEquals(settings, runBlocking { app.settings.load() })
        next(); next(); step(ScreenTourPhase.SETTINGS, 6)
        compose.onNodeWithTag("densityInput").performTextReplacement("2711")
        next(); step(ScreenTourPhase.SETTINGS, 7)
        compose.onNodeWithTag("thicknessInput").performTextReplacement("2")
        next(); next(); step(ScreenTourPhase.SETTINGS, 9)
        compose.onNodeWithTag("saveSettings").performClick()
        compose.onNodeWithText("Enter positive finite density and thickness between 0 and 1.").assertExists()
        assertEquals(settings, runBlocking { app.settings.load() })
        next()
        compose.onNodeWithTag("densityInput").performScrollTo().assertTextContains("2711")
        compose.onNodeWithTag("thicknessInput").performScrollTo().assertTextContains("2")
    }
    @Test fun setupBlockedCanFinishAndRetainsOptionalSampleEdit() {
        compose.runOnUiThread { vm.saveSettings(settings.copy(profile = settings.profile.copy(printScaleVerified = false))) }
        compose.waitUntil(5000) { !vm.state.value.settings.profile.printScaleVerified }
        compose.onNodeWithTag("navCapture").performClick(); click("captureScreenGuide")
        step(ScreenTourPhase.SETUP, 0)
        compose.onNodeWithTag("sampleId").performTextReplacement("Sample-01")
        repeat(3) { next(); step(ScreenTourPhase.SETUP, it + 1) }
        compose.onNodeWithTag("continueCapture").assertIsNotEnabled()
        shot("blocked-setup"); next()
        assertEquals("Sample-01", vm.state.value.sampleId)
        assertEquals(Screen.SETUP, vm.state.value.screen)
        compose.onNodeWithTag("cameraPreview").assertDoesNotExist()
        assertNull(vm.state.value.stagingDirectory)
    }
    @Test fun recreationRestoresGuideAndKeyboardDraftAndBackStaysInSettings() {
        compose.onNodeWithTag("navSettings").performClick(); click("settingsScreenGuide")
        repeat(6) { next() }; step(ScreenTourPhase.SETTINGS, 6)
        compose.onNodeWithTag("densityInput").performTextReplacement("2718")
        compose.onNodeWithTag("densityInput").performClick() // native IME animation is outside the Compose idle clock
        compose.waitUntil(5000) { compose.onNodeWithTag("screenTourNext").isDisplayed() }
        compose.onNodeWithTag("screenTourNext").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        step(ScreenTourPhase.SETTINGS, 6)
        compose.onNodeWithTag("densityInput").assertTextContains("2718")
        pressBack(); step(ScreenTourPhase.SETTINGS, 5)
        compose.onNodeWithTag("screenTourSkip").performClick()
        compose.onNodeWithTag("densityInput").performScrollTo().assertTextContains("2718")
        assertEquals(settings, runBlocking { app.settings.load() })
    }
    @Test fun invitationsPersistIndependentlyAndManualReplayWorks() {
        runBlocking { ScreenTourKind.entries.forEach { app.guidePreferences.setScreenTourHandled(it, false) } }
        fun fresh() { compose.runOnUiThread {
            tour = ScreenTourViewModel(SavedStateHandle(), app.guidePreferences)
            val guide = ViewModelProvider(compose.activity, GuideViewModel.Factory)[GuideViewModel::class.java]
            compose.activity.setContent { GranulyxApp(vm, guide, tour) }
        } }
        fresh(); compose.waitUntil(5000) { tour.state.value.settingsOffer && tour.state.value.captureOffer }
        compose.onNodeWithTag("navSettings").performClick(); click("screenOfferSkip")
        compose.waitUntil(5000) { runBlocking { app.guidePreferences.screenTourHandled(ScreenTourKind.SETTINGS) } }
        assertFalse(runBlocking { app.guidePreferences.screenTourHandled(ScreenTourKind.CAPTURE) })
        compose.onNodeWithTag("navCapture").performClick(); click("screenOfferStart")
        step(ScreenTourPhase.SETUP, 0); compose.onNodeWithTag("screenTourSkip").performClick()
        compose.waitUntil(5000) { runBlocking { app.guidePreferences.screenTourHandled(ScreenTourKind.CAPTURE) } }
        fresh(); compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithTag("settingsTourOffer").assertDoesNotExist(); click("settingsScreenGuide"); step(ScreenTourPhase.SETTINGS, 0)
        assertEquals(invitation, runBlocking { app.guidePreferences.invitationHandled() })
    }
    @Test fun narrowLargeTextAndWideDarkReducedMotionKeepStepsReachable() {
        fun layout(density: Float, width: Int) { compose.runOnUiThread {
            val guide = ViewModelProvider(compose.activity, GuideViewModel.Factory)[GuideViewModel::class.java]
            compose.activity.setContent { CompositionLocalProvider(LocalDensity provides Density(density, 2f)) { Box(Modifier.width(width.dp).fillMaxHeight()) { GranulyxApp(vm, guide, tour) } } }
        } }
        layout(compose.activity.resources.displayMetrics.density, 320)
        compose.onNodeWithTag("navSettings").performClick(); click("settingsScreenGuide")
        repeat(10) { index -> step(ScreenTourPhase.SETTINGS, index); if (index == 7) shot("large-text"); next() }
        compose.runOnUiThread { vm.appearanceTheme(ThemePreference.DARK) }
        layout(1f, 640)
        compose.onNodeWithTag("navSettings").performClick(); click("settingsScreenGuide")
        repeat(10) { index -> step(ScreenTourPhase.SETTINGS, index); if (index == 4) shot("wide-dark"); next() }
    }
    @Test fun shortLandscapePanelKeepsLargeTextNavigationAndTargetReachable() {
        compose.runOnUiThread {
            val guide = ViewModelProvider(compose.activity, GuideViewModel.Factory)[GuideViewModel::class.java]
            compose.activity.setContent { CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                // This is a bounded content viewport, not the device window:
                // consume native pixel insets before changing its test density.
                Box(Modifier.width(640.dp).height(320.dp).consumeWindowInsets(WindowInsets.systemBars)) { GranulyxApp(vm, guide, tour) }
            } }
        }
        compose.onNodeWithTag("navSettings").performScrollTo().performClick()
        try { click("settingsScreenGuide") } catch (failure: Throwable) {
            shot("short-failure")
            File(app.filesDir, "verification/short-tour-tree.txt").writeText("screen=${vm.state.value.screen}\n" + compose.onRoot().printToString())
            throw failure
        }
        repeat(10) { index ->
            step(ScreenTourPhase.SETTINGS, index)
            compose.onNodeWithTag("screenTourBack").assertIsDisplayed()
            compose.onNodeWithTag("screenTourSkip").assertIsDisplayed()
            if (index == 7) shot("short-landscape")
            next()
        }
    }
    @Test fun deliberateTrayPickerPausesAndCancelledPickerResumesSameStep() {
        compose.onNodeWithTag("navSettings").performClick(); click("settingsScreenGuide")
        repeat(4) { next() }; step(ScreenTourPhase.SETTINGS, 4)
        compose.onNodeWithTag("exportTray").performClick()
        compose.waitUntil(5000) { tour.state.value.externalPaused }
        compose.waitUntil(15_000) { androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow?.packageName?.toString()?.contains("documentsui") == true }
        val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        val time = android.os.SystemClock.uptimeMillis()
        assertTrue(automation.injectInputEvent(android.view.KeyEvent(time, time, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BACK, 0), true))
        assertTrue(automation.injectInputEvent(android.view.KeyEvent(time, time + 1, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_BACK, 0), true))
        compose.waitUntil(10_000) { !tour.state.value.externalPaused }
        step(ScreenTourPhase.SETTINGS, 4)
        assertEquals(settings, runBlocking { app.settings.load() })
        compose.onNodeWithTag("screenTourSkip").performClick()
    }
    @Test fun actualDeviceRotationRestoresStepAndDraft() {
        val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        val originalRotation = compose.activity.window.decorView.display.rotation
        try {
            compose.onNodeWithTag("navSettings").performClick(); click("settingsScreenGuide")
            repeat(6) { next() }; step(ScreenTourPhase.SETTINGS, 6)
            compose.onNodeWithTag("densityInput").performTextReplacement("2721")
            compose.onNodeWithTag("densityInput").assertTextContains("2721")
            assertTrue(automation.setRotation(if (originalRotation == 1) 0 else 1))
            // Recreation detaches the old decor before the new window is attached.
            compose.waitUntil(10_000) { compose.activity.window.decorView.display?.rotation?.let { it != originalRotation } == true }
            step(ScreenTourPhase.SETTINGS, 6)
            compose.onNodeWithTag("densityInput").assertTextContains("2721")
            compose.onNodeWithTag("screenTourNext").assertIsDisplayed()
            assertEquals(settings, runBlocking { app.settings.load() })
        } finally { automation.setRotation(originalRotation); automation.setRotation(android.app.UiAutomation.ROTATION_UNFREEZE) }
    }
    @Test fun enabledContinueEntersCameraTourAndFocusUsesSingleRealPreview() {
        verificationId = installTestTray(app,settings.profile)
        compose.waitUntil(10_000) { vm.state.value.verifications.any { it.id == verificationId } }
        compose.runOnUiThread { vm.saveSettings(settings.copy(profile = settings.profile.copy(printScaleVerified = true))) }
        compose.waitUntil(5000) { vm.state.value.settings.profile.printScaleVerified }
        val photos = files(File(app.filesDir, "analyses")); val captures = files(File(app.cacheDir, "captures"))
        compose.onNodeWithTag("navCapture").performClick(); click("captureScreenGuide")
        compose.onNodeWithTag("sampleId").performTextReplacement("screen-tour-camera-test")
        repeat(3) { next() }; step(ScreenTourPhase.SETUP, 3)
        compose.onNodeWithTag("continueCapture").assertIsEnabled().performClick()
        compose.waitUntil(5000) { vm.state.value.sampleUuid != null }; cameraSampleId = vm.state.value.sampleUuid
        step(ScreenTourPhase.CAMERA, 0)
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("cameraPreview").fetchSemanticsNodes().size == 1 }
        fun previews(view: View): List<PreviewView> = if (view is PreviewView) listOf(view) else if (view is ViewGroup) (0 until view.childCount).flatMap { previews(view.getChildAt(it)) } else emptyList()
        lateinit var original: PreviewView
        compose.runOnUiThread { original = previews(compose.activity.window.decorView).single() }
        next(); step(ScreenTourPhase.CAMERA, 1); next(); step(ScreenTourPhase.CAMERA, 2)
        compose.waitUntil(20_000) { compose.onNodeWithTag("cameraPreview").fetchSemanticsNode().config.contains(SemanticsActions.OnClick) }
        compose.waitUntil(30_000) {
            compose.onNodeWithTag("liveGuidance").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text != "Opening camera…"
        }
        compose.waitForIdle()
        compose.onNodeWithTag("cameraPreview").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("cameraPreview").performTouchInput { click(center) }
        // AndroidView dispatch and the native focus callback are outside Compose's clock.
        compose.waitUntil(1000) { compose.onAllNodesWithTag("focusFeedback").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("focusFeedback").assertExists()
        compose.onNodeWithTag("cameraPreview").performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
        compose.runOnUiThread { assertSame(original, previews(compose.activity.window.decorView).single()) }
        shot("camera-focus"); next(); step(ScreenTourPhase.CAMERA, 3)
        next(); step(ScreenTourPhase.CAMERA, 4)
        compose.onNodeWithTag("captureAnalyze").assertIsNotEnabled() // phone/emulator scene lacks the controlled tray
        next(); compose.onNodeWithTag("screenTourCoach").assertDoesNotExist()
        compose.runOnUiThread { assertSame("Closing the guide must retain the preview", original, previews(compose.activity.window.decorView).single()) }
        assertEquals(Screen.CAPTURE, vm.state.value.screen); assertNull(vm.state.value.stagingDirectory)
        assertEquals(photos, files(File(app.filesDir, "analyses"))); assertEquals(captures, files(File(app.cacheDir, "captures")))
        compose.onNodeWithTag("captureScreenGuide").performClick(); step(ScreenTourPhase.CAMERA, 0)
        compose.runOnUiThread { assertSame("Replaying the guide must retain the preview", original, previews(compose.activity.window.decorView).single()) }
        pressBack(); assertEquals(Screen.CAPTURE, vm.state.value.screen)
    }
}
