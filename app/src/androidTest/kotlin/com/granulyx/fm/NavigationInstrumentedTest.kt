package com.granulyx.fm

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class NavigationInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun homeGatesCaptureAndSettingsRemainReachable() {
        val app = compose.activity.application as GranulyxApplication
        val original = runBlocking { app.settings.load() }
        lateinit var vm: GranulyxViewModel
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15_000) { vm.state.value.ready }
        try {
        // Establish the unverified fixture explicitly; a user's verified tray
        // must not invalidate this gate check or be permanently changed.
        compose.runOnUiThread { vm.saveSettings(original.copy(profile = original.profile.copy(printScaleVerified = false))) }
        compose.waitUntil(5000) { !vm.state.value.settings.profile.printScaleVerified }
        compose.onNodeWithTag("navCapture").performClick()
        compose.onNodeWithTag("continueCapture").assertIsNotEnabled()
        compose.onNodeWithText("Physical sample ID").performScrollTo().performTextReplacement("instrumented-sample")
        compose.onNodeWithTag("continueCapture").assertIsNotEnabled()
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithText("Density kg/m³").performScrollTo().assertExists()
        compose.onNodeWithTag("navHome").performClick()
        compose.onNodeWithTag("navCapture").performClick()
        compose.onNodeWithTag("sampleId").assertTextContains("instrumented-sample")
        } finally { runBlocking { app.settings.save(original) } }
    }
}
