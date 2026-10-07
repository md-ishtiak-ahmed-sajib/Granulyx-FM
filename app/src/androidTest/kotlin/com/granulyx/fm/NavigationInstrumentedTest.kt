package com.granulyx.fm

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class NavigationInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun homeGatesCaptureAndSettingsRemainReachable() {
        compose.onNodeWithText("Capture specimen").assertIsNotEnabled()
        compose.onNodeWithText("Capture and measurement settings").performClick()
        compose.onNodeWithText("Settings",useUnmergedTree=true).assertExists()
        compose.onNodeWithText("Density kg/m³").assertExists()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Physical sample ID").performTextInput("instrumented-sample")
        compose.onNodeWithText("Capture specimen").assertIsNotEnabled()
    }
}
