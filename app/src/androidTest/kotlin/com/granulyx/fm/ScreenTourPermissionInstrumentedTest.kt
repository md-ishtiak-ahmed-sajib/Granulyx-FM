package com.granulyx.fm

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.granulyx.fm.data.*
import com.granulyx.fm.guide.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

/** Run on the owned API 29 AVD with CAMERA revoked; preserve the Pixel's grant. */
class ScreenTourPermissionInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun missingPermissionCanReadAllCameraStepsWithoutRequestOrPhoto() {
        Assume.assumeTrue(compose.activity.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
        val app = compose.activity.application as GranulyxApplication
        val original = runBlocking { app.settings.load() }
        val handled = runBlocking { app.guidePreferences.screenTourHandled(ScreenTourKind.CAPTURE) }
        lateinit var vm: GranulyxViewModel
        lateinit var tour: ScreenTourViewModel
        compose.runOnUiThread {
            vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java]
            tour = ViewModelProvider(compose.activity, ScreenTourViewModel.Factory)[ScreenTourViewModel::class.java]
        }
        compose.waitUntil(15_000) { vm.state.value.ready }
        val verification = installTestTray(app,original.profile)
        val sample = installTestSample(app,"permission-tour-${UUID.randomUUID().toString().take(8)}")
        try {
            compose.waitUntil(10000) { vm.state.value.verifications.any { it.id == verification } }
            compose.runOnUiThread { vm.selectSample(sample); vm.saveSettings(original.copy(profile = original.profile.copy(printScaleVerified = true))) }
            compose.waitUntil(5000) { vm.state.value.trayReady && vm.state.value.settings.profile.printScaleVerified }
            compose.onNodeWithTag("navCapture").performClick()
            compose.onNodeWithTag("sampleId").performScrollTo().performTextReplacement(sample.label)
            compose.onNodeWithTag("continueCapture").performScrollTo().performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithTag("allowCamera").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("allowCamera").assertIsDisplayed()
            compose.onNodeWithTag("captureScreenGuide").performClick()
            compose.onNodeWithTag("allowCamera").assertIsEnabled()
            repeat(5) { index ->
                compose.waitUntil(5000) { tour.state.value.phase == ScreenTourPhase.CAMERA && tour.state.value.step == index }
                compose.onNodeWithTag("screenTourNext").assertIsDisplayed().assertIsEnabled().performClick()
            }
            compose.onNodeWithTag("screenTourCoach").assertDoesNotExist()
            compose.onNodeWithTag("allowCamera").assertIsDisplayed()
            assertEquals(PackageManager.PERMISSION_DENIED, compose.activity.checkSelfPermission(Manifest.permission.CAMERA))
            assertNull(vm.state.value.stagingDirectory); assertNull(vm.state.value.result)
            // Only this deliberate action opens the OS prompt. Denying it
            // resumes the same step and keeps permission denied.
            compose.onNodeWithTag("captureScreenGuide").performClick()
            compose.onNodeWithTag("allowCamera").performClick()
            val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            compose.waitUntil(15_000) { automation.rootInActiveWindow?.packageName?.toString()?.contains("permissioncontroller") == true }
            assertTrue(tour.state.value.externalPaused)
            // API 29's runtime permission dialog does not dismiss with Back.
            // Use its observed native accessibility button, not app controls.
            val deny = automation.rootInActiveWindow?.findAccessibilityNodeInfosByText("Deny")
                ?.firstOrNull { it.isClickable && it.isEnabled }
            assertNotNull("The native permission dialog must expose its Deny button", deny)
            assertTrue(deny!!.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
            compose.waitUntil(10_000) { !tour.state.value.externalPaused }
            assertEquals(ScreenTourPhase.CAMERA, tour.state.value.phase); assertEquals(0, tour.state.value.step)
            assertEquals(PackageManager.PERMISSION_DENIED, compose.activity.checkSelfPermission(Manifest.permission.CAMERA))
        } finally {
            compose.runOnUiThread { tour.close() }
            runBlocking {
                withContext(Dispatchers.IO) {
                    app.database.openHelper.writableDatabase.execSQL("DELETE FROM research_records WHERE id = ? OR id = ?",arrayOf(verification,sample.id))
                }
                app.settings.save(original); app.guidePreferences.setScreenTourHandled(ScreenTourKind.CAPTURE, handled)
            }
        }
    }
}
