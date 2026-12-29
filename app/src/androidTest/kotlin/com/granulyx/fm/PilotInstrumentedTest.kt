package com.granulyx.fm

import androidx.compose.ui.test.*
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.granulyx.fm.model.*
import java.io.File
import org.junit.*
import org.junit.Assert.*

class PilotInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun browsePilotWithoutWriting() {
        val vm = compose.runOnIdle { ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15000) { vm.state.value.ready }
        val file = File(compose.activity.filesDir,"pilot-v1.json")
        val before = if(file.exists()) file.readText() else null
        compose.onNodeWithTag("navHistory").performClick()
        compose.onNodeWithTag("pilotEntry").performScrollTo().performClick()
        compose.onNodeWithText("Worksheet").performScrollTo().performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Worksheet").assertIsSelected()
        compose.onNodeWithText("Attempts").performScrollTo().performClick()
        compose.onNodeWithText("Validation").performScrollTo().performClick()
        compose.waitForIdle()
        val shot = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!
        File(compose.activity.filesDir,"verification/pilot.png").apply { parentFile!!.mkdirs() }
            .outputStream().use { shot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
        compose.onNodeWithText("Close pilot").performClick()
        compose.onNodeWithTag("historySearch").assertExists()
        assertEquals(before,if(file.exists()) file.readText() else null)
    }

    @Test fun syntheticWorksheetIsPreviewOnly() {
        val specimen = SampleRecord("fixture","project","Synthetic sample",0)
        val ui = AppState(projectId = "project", samples = listOf(specimen))
        compose.runOnUiThread {
            compose.activity.setContent { GranulyxTheme { Column { PilotEntry(ui) } } }
        }
        compose.onNodeWithTag("pilotEntry").performClick()
        compose.onNodeWithText("Worksheet").performScrollTo().performClick()
        compose.onNodeWithText("Synthetic sample",substring = true).performScrollTo().performClick()
        val values = mapOf("Worksheet reference" to "Synthetic", "Starting dry mass (g)" to "110",
            "19.0 mm (g)" to "10", "12.5 mm (g)" to "20", "9.5 mm (g)" to "30",
            "4.75 mm (g)" to "40", "Pan (g)" to "5")
        values.forEach { (tag,value) -> compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(value) }
        compose.onNodeWithText("Recovered 105.000 g",substring=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Save practice revision").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("I checked",substring=true).performScrollTo().performClick()
        compose.onNodeWithText("Save practice revision").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("Pan (g)").performScrollTo().performTextClearance()
        compose.onNodeWithText("Save practice revision").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Close pilot").performClick()
    }

    @Test fun isolatedPilotRoundTripAndCorruption() {
        val f = File(compose.activity.cacheDir,"pilot-${java.util.UUID.randomUUID()}")
        try {
            val a = PilotAttempt("id","sample",1,CaptureProtocol.CONTROLLED_TRAY,1,"focus")
            val book = PilotBook(attempts=listOf(a))
            PilotStore(f).update { book }
            assertEquals(book,PilotStore(f).read())
            f.writeText("broken")
            assertTrue(runCatching { PilotStore(f).update { PilotBook() } }.isFailure)
            assertEquals("broken",f.readText())
        } finally { f.delete() }
    }
}
