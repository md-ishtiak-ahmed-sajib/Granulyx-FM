package com.granulyx.fm

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.pressBack
import com.granulyx.fm.data.*
import com.granulyx.fm.guide.GuideViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import java.io.File

class PremiumUiInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GranulyxViewModel
    private lateinit var previous: AppearancePreferences
    private val app get() = compose.activity.application as GranulyxApplication
    @Before fun before() {
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15_000) { vm.state.value.ready }
        previous = runBlocking { app.appearance.preferences.first() }
        runBlocking { app.appearance.save(AppearancePreferences()) }
        compose.waitUntil(5000) { vm.state.value.appearance == AppearancePreferences() }
    }
    @After fun after() { runBlocking { app.appearance.save(previous) } }
    private fun shot(name: String) {
        val file = File(app.filesDir,"verification/premium-$name.png").apply { parentFile!!.mkdirs() }
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!.let { bitmap -> file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }; bitmap.recycle() }
    }
    @Test fun tabsRetainSettingsEditsAndSampleIdAcrossRecreation() {
        compose.onNodeWithTag("navCapture").performClick()
        compose.onNodeWithTag("sampleId").performTextReplacement("premium-draft")
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithText("Density kg/m³").performScrollTo().performTextReplacement("2719")
        compose.onNodeWithTag("navHistory").performClick()
        compose.onNodeWithTag("historySearch").performTextInput("no-match-123")
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithText("Density kg/m³").performScrollTo().assertTextContains("2719")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Density kg/m³").performScrollTo().assertTextContains("2719")
        compose.onNodeWithTag("navCapture").performClick()
        compose.onNodeWithTag("sampleId").assertTextContains("premium-draft")
        compose.onNodeWithTag("navHistory").performClick()
        compose.onNodeWithTag("historySearch").assertTextContains("no-match-123")
    }
    @Test fun themesPersistAndAccessibilityPreferencesStaySeparate() {
        val scientific = runBlocking { app.settings.load() }
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithTag("themeDARK").performScrollTo().performClick()
        compose.waitUntil(5000) { vm.state.value.appearance.theme == ThemePreference.DARK }
        compose.onNodeWithTag("navHome").performClick(); shot("dark-glass-home")
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithTag("reduceMotion").performScrollTo().performClick()
        compose.onNodeWithTag("reduceTransparency").performScrollTo().performClick()
        compose.waitUntil(5000) { vm.state.value.appearance.reduceMotion && vm.state.value.appearance.reduceTransparency }
        compose.onNodeWithTag("navHome").performClick(); shot("dark-home")
        compose.activityRule.scenario.recreate()
        assertEquals(ThemePreference.DARK, vm.state.value.appearance.theme)
        assertEquals(scientific, runBlocking { app.settings.load() })
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithTag("themeLIGHT").performScrollTo().performClick()
        compose.waitUntil(5000) { vm.state.value.appearance.theme == ThemePreference.LIGHT }
        compose.onNodeWithTag("navHome").performClick(); shot("light-home")
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithTag("reduceTransparency").performScrollTo().performClick()
        compose.waitUntil(5000) { !vm.state.value.appearance.reduceTransparency }
        compose.onNodeWithTag("navHome").performClick(); shot("light-glass-home")
    }
    @Test fun repeatedTabsAndBackDoNotCreateDuplicateScreens() {
        repeat(4) { compose.onNodeWithTag("navHistory").performClick() }
        compose.onAllNodesWithTag("historySearch").assertCountEquals(1)
        pressBack()
        compose.onNodeWithTag("newAnalysis").assertExists()
        compose.onNodeWithTag("navSettings").performClick()
        pressBack(); compose.onNodeWithTag("newAnalysis").assertExists()
    }
    @Test fun compactLargeTextKeepsNavigationAndSetupUsable() {
        compose.runOnUiThread {
            val guide = ViewModelProvider(compose.activity,GuideViewModel.Factory)[GuideViewModel::class.java]
            compose.activity.setContent { CompositionLocalProvider(LocalDensity provides Density(compose.activity.resources.displayMetrics.density,2f)) { Box(Modifier.width(320.dp).fillMaxHeight()) { GranulyxApp(vm,guide) } } }
        }
        compose.onNodeWithTag("navCapture").performClick()
        compose.onNodeWithTag("sampleId").performScrollTo().performTextInput("large-text")
        compose.onNodeWithTag("continueCapture").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("navSettings").assertIsDisplayed().performClick()
        compose.onNodeWithText("Density kg/m³").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("settingsHelp").performScrollTo().assertIsDisplayed()
    }
    @Test fun wideLayoutUsesReachableRailAndPreservesFlow() {
        compose.runOnUiThread {
            val guide = ViewModelProvider(compose.activity,GuideViewModel.Factory)[GuideViewModel::class.java]
            compose.activity.setContent { CompositionLocalProvider(LocalDensity provides Density(1f,1f)) { Box(Modifier.width(640.dp).fillMaxHeight()) { GranulyxApp(vm,guide) } } }
        }
        compose.onNodeWithTag("navHistory").assertIsDisplayed().performClick()
        compose.onNodeWithTag("historySearch").assertIsDisplayed()
        compose.onNodeWithTag("navCapture").performClick()
        compose.onNodeWithTag("sampleId").assertIsDisplayed()
    }
}
