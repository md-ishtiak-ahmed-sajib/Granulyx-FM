package com.granulyx.fm

import android.Manifest
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.espresso.Espresso.pressBack
import com.granulyx.fm.data.GuidePreferences
import com.granulyx.fm.guide.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.security.MessageDigest

class GuideInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var real: GranulyxViewModel
    private lateinit var guide: GuideViewModel
    private val app get() = compose.activity.application as GranulyxApplication
    private var previousInvitation = false
    @Before fun before() {
        previousInvitation = runBlocking { app.guidePreferences.invitationHandled() }
        compose.runOnUiThread {
            real = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java]
            guide = ViewModelProvider(compose.activity, GuideViewModel.Factory)[GuideViewModel::class.java]
        }
        compose.waitUntil(15_000) { real.state.value.ready }
    }
    @After fun after() { runBlocking { app.guidePreferences.setInvitationHandled(previousInvitation) } }
    private fun click(tag: String) {
        compose.waitUntil(10000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }
    private fun next() = compose.onNodeWithTag("tourNext").assertIsEnabled().performClick()
    private fun chapter(index: Int) {
        click("tourChapters"); click("chapter$index")
        compose.onNodeWithTag("tourStep").assertTextEquals("Step ${index+1} of 7")
    }
    private fun files(root: File): Map<String,String> = if(!root.exists()) emptyMap() else root.walkTopDown().filter { it.isFile }.associate {
        it.relativeTo(root).path to MessageDigest.getInstance("SHA-256").digest(it.readBytes()).joinToString("") { b -> "%02x".format(b) }
    }
    private fun screenshot(name: String) {
        val file=File(app.filesDir,"verification/$name.png").apply { parentFile!!.mkdirs() }
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!.let { bitmap ->
            file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
            bitmap.recycle()
        }
    }

    @Test fun allExamplesAreInteractiveAndIsolatedFromRealWork() {
        compose.runOnUiThread { real.sampleId("guide-unsaved-sample") }
        val original = real.state.value
        val settings = runBlocking { app.settings.load() }
        val images = files(File(app.filesDir,"analyses"))
        val captures = files(File(app.cacheDir,"captures"))
        val permission = compose.activity.checkSelfPermission(Manifest.permission.CAMERA)
        click("homeHelp"); screenshot("help-home"); click("helpStartTour")
        screenshot("tour-tray")
        click("demoLight"); compose.onNodeWithTag("demoLight").assertIsSelected()
        next(); click("demoTouching")
        compose.onNodeWithText("Move the stones apart. Touching stones may merge or be excluded.").assertExists()
        next(); click("demoCovered"); click("demoCapture")
        compose.onNodeWithTag("tourStep").assertTextEquals("Step 3 of 7")
        compose.onNodeWithTag("demoCaptureGuidance").assertTextContains("marker missing",substring=true)
        click("demoCovered"); click("demoCapture")
        compose.onNodeWithTag("tourStep").assertTextEquals("Step 4 of 7")
        click("demoChart"); compose.onNodeWithTag("demoGradationChart").assertExists()
        click("demoOverlay"); compose.onNodeWithTag("demoParticleOverlay").assertExists()
        click("demoTable"); compose.onNodeWithTag("demoSieveTable").assertExists()
        screenshot("tour-result")
        next(); click("demoSave"); compose.onNodeWithTag("demoHistoryCard").assertExists(); click("demoReopen")
        compose.onNodeWithText("Example report reopened").assertExists()
        next(); compose.onNodeWithTag("demoCompare").assertIsNotEnabled()
        click("demoSelectA"); click("demoSelectB"); click("demoCompare")
        compose.onNodeWithText("Compatible example comparison").assertExists()
        next()
        DemoExport.entries.forEach { format ->
            click("demoExport${format.name}")
            compose.onNodeWithTag("demoExportPreview").assertTextEquals("${format.name} preview — no file created")
            compose.onNodeWithTag("guideModal").assertExists()
        }
        next() // returns to originating Help
        compose.onNodeWithTag("helpStartTour").assertExists()
        compose.onNodeWithTag("guideClose").performClick()
        assertEquals(original, real.state.value)
        assertEquals(settings, runBlocking { app.settings.load() })
        assertEquals(images, files(File(app.filesDir,"analyses")))
        assertEquals(captures, files(File(app.cacheDir,"captures")))
        assertEquals(permission, compose.activity.checkSelfPermission(Manifest.permission.CAMERA))
    }

    @Test fun helpAndTourBackPreserveSettingsDraftAcrossRecreation() {
        compose.onNodeWithTag("navSettings").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Density kg/m³").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("Density kg/m³").performScrollTo().performTextReplacement("2711")
        val settingsBefore = runBlocking { app.settings.load() }
        click("settingsHelp"); click("helpTopic1")
        compose.onNodeWithText("Hold the phone flat above the tray. Tap the stones to focus.",substring=true).assertExists()
        click("helpStartTour"); chapter(2); click("demoCovered")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("tourStep").assertTextEquals("Step 3 of 7")
        compose.onNodeWithTag("demoCovered").assertIsOn()
        pressBack(); compose.onNodeWithTag("tourStep").assertTextEquals("Step 2 of 7")
        pressBack(); pressBack() // step 1 -> Help
        compose.onNodeWithTag("helpTopic1").assertExists()
        pressBack() // Help -> same Settings screen, not Home
        compose.onNodeWithText("Density kg/m³").assertTextContains("2711")
        assertEquals(Screen.SETTINGS,real.state.value.screen)
        assertEquals(settingsBefore,runBlocking { app.settings.load() })
    }

    @Test fun chapterSelectionAndOptionalExercisesAllowReplay() {
        click("homeTour"); chapter(6)
        compose.onNodeWithTag("tourNext").assertTextEquals("Finish"); next()
        compose.onNodeWithTag("guideModal").assertDoesNotExist()
        click("homeTour"); compose.onNodeWithTag("tourStep").assertTextEquals("Step 1 of 7")
        next(); compose.onNodeWithTag("tourBack").performClick()
        compose.onNodeWithTag("tourStep").assertTextEquals("Step 1 of 7")
        compose.onNodeWithTag("guideClose").performClick()
        click("homeTour")
        repeat(7) { next() }
        compose.onNodeWithTag("guideModal").assertDoesNotExist()
        assertFalse(guide.state.value.demoSaved)
    }

    @Test fun allHelpTopicsExpandAndCollapseWithoutLeavingHelp() {
        click("homeHelp")
        helpTopics.indices.forEach { index ->
            click("helpTopic$index")
            compose.onNodeWithTag("helpTopic$index").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"Expanded"))
            click("helpTopic$index")
            compose.onNodeWithTag("helpTopic$index").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"Collapsed"))
        }
        compose.onNodeWithTag("guideClose").performClick()
        assertEquals(Screen.HOME,real.state.value.screen)
    }

    @Test fun invitationSkipAndStartPersistButManualTourRemainsAvailable() {
        runBlocking { app.guidePreferences.setInvitationHandled(false) }
        fun freshGuide() {
            compose.runOnUiThread {
                guide = GuideViewModel(SavedStateHandle(),app.guidePreferences)
                compose.activity.setContent { GranulyxApp(real,guide) }
            }
        }
        freshGuide()
        compose.waitUntil(5_000) { guide.state.value.invitationVisible }
        click("invitationSkip")
        compose.waitUntil(5_000) { runBlocking { app.guidePreferences.invitationHandled() } }
        freshGuide(); compose.waitForIdle()
        compose.onNodeWithTag("guideInvitation").assertDoesNotExist()
        click("homeTour"); compose.onNodeWithTag("tourStep").assertTextEquals("Step 1 of 7")
        compose.onNodeWithTag("guideClose").performClick()
        runBlocking { app.guidePreferences.setInvitationHandled(false) }; freshGuide()
        compose.waitUntil(5_000) { guide.state.value.invitationVisible }
        click("invitationStart")
        compose.onNodeWithTag("tourStep").assertTextEquals("Step 1 of 7")
        compose.waitUntil(5_000) { runBlocking { app.guidePreferences.invitationHandled() } }
        compose.onNodeWithTag("guideClose").performClick(); freshGuide()
        compose.onNodeWithTag("guideInvitation").assertDoesNotExist()
    }

    @Test fun narrowScreenAtLargeFontKeepsTourControlsAndDiagramDescriptions() {
        compose.runOnUiThread {
            guide.startTour()
            compose.activity.setContent {
                val current = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(current.density, fontScale = 2f)) {
                    GranulyxTheme {
                        Box(Modifier.fillMaxSize()) { GuidePanel(guide.state.collectAsStateForTest(),guide,Modifier.width(320.dp).fillMaxHeight()) }
                    }
                }
            }
        }
        screenshot("tour-large-initial")
        compose.onNodeWithTag("guideModal").assertWidthIsEqualTo(320.dp)
        compose.onNodeWithTag("tourNext").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("tourBack").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("guideClose").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        click("demoLight")
        compose.onNodeWithContentDescription("Illustration: four corner markers",substring=true).assertExists()
        repeat(6) { next() }
        click("demoExportJSON")
        compose.onNodeWithTag("demoExportPreview").assertTextEquals("JSON preview — no file created")
        screenshot("tour-large-text")
        next()
        compose.onNodeWithTag("guideModal").assertDoesNotExist()
    }
}

@androidx.compose.runtime.Composable
private fun kotlinx.coroutines.flow.StateFlow<GuideUiState>.collectAsStateForTest(): GuideUiState = collectAsStateWithLifecycle().value

class GuideStateInstrumentedTest {
    private class Preferences(var handled: Boolean = false, val fail: Boolean = false) : GuidePreferences {
        override suspend fun invitationHandled(): Boolean { if(fail) error("storage failure"); return handled }
        override suspend fun setInvitationHandled(handled: Boolean) { if(fail) error("storage failure"); this.handled=handled }
    }
    @Test fun primitiveSavedStateRestoresAllChoicesAndNewTourResetsThem() {
        val instrumentation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val saved=SavedStateHandle(); val preferences=Preferences()
            val first=GuideViewModel(saved,preferences)
            first.openHelp(); first.topic(4); first.startTour(); first.chapter(6)
            first.darkTray(false); first.touching(true); first.markerCovered(true); first.demoCapture()
            first.resultTab(DemoResultTab.OVERLAY); first.demoSave(); first.demoReopen()
            first.selectA(true); first.selectB(true); first.demoCompare(); first.demoExport(DemoExport.ZIP)
            val restored=GuideViewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }),preferences)
            assertEquals(first.state.value,restored.state.value)
            restored.endTour(); assertEquals(GuidePage.HELP,restored.state.value.page)
            restored.startTour(); assertEquals(0,restored.state.value.step)
            assertFalse(restored.state.value.demoSaved); assertNull(restored.state.value.export)
        }
    }
    @Test fun preferenceFailureNeverBlocksHelpOrNavigation() {
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val vm=GuideViewModel(SavedStateHandle(),Preferences(fail=true))
            assertTrue(vm.state.value.preferenceFailed)
            vm.openHelp(); assertEquals(GuidePage.HELP,vm.state.value.page)
            vm.startTour(); repeat(7) { vm.next() }
            assertEquals(GuidePage.HELP,vm.state.value.page)
            assertTrue(vm.state.value.preferenceFailed)
        }
    }
}
