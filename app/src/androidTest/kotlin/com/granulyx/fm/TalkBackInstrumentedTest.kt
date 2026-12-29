package com.granulyx.fm

import android.app.UiAutomation
import android.os.SystemClock
import android.view.accessibility.*
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.data.ScreenTourKind
import com.granulyx.fm.guide.*
import kotlinx.coroutines.runBlocking
import org.json.*
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/** Real service focus/actions, with no camera, saving or deletion. Speech listening remains a human check. */
class TalkBackInstrumentedTest {
    @Test fun realServiceFocusesTabsCleanerAndContextualGuide() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        Assume.assumeTrue("Run with the explicit TalkBack harness",InstrumentationRegistry.getArguments().getString("realTalkBack") == "true")
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val manager = instrumentation.targetContext.getSystemService(AccessibilityManager::class.java)
        assertTrue("TalkBack must be connected, not just installed",manager.getEnabledAccessibilityServiceList(-1).any { it.id.startsWith("com.google.android.marvin.talkback/") })
        val events = CopyOnWriteArrayList<Int>()
        automation.setOnAccessibilityEventListener { events += it.eventType }
        val evidence = JSONArray()
        fun all(node: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> = if(node == null) emptyList() else listOf(node) + (0 until node.childCount).flatMap { all(node.getChild(it)) }
        fun await(test: () -> Boolean) {
            val end = SystemClock.uptimeMillis()+15000
            while(SystemClock.uptimeMillis()<end) { if(test()) return; SystemClock.sleep(100) }
            fail("Timed out waiting for native accessibility state")
        }
        fun find(label: String, scroll: Boolean = false): AccessibilityNodeInfo {
            fun visibleMatch(): AccessibilityNodeInfo? = all(automation.rootInActiveWindow).firstOrNull {
                it.isVisibleToUser && (it.text?.toString() == label || it.contentDescription?.toString() == label)
            }
            visibleMatch()?.let { return it }
            if(scroll) {
                // Settings retains its scroll position after returning from Storage.
                // A guide near the top needs backward scrolling, just as a user does.
                for(direction in listOf(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD,AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                    repeat(24) {
                        visibleMatch()?.let { return it }
                        all(automation.rootInActiveWindow).firstOrNull { it.isScrollable && it.isVisibleToUser }
                            ?.performAction(direction)
                        SystemClock.sleep(250)
                    }
                }
            }
            val visible = all(automation.rootInActiveWindow).filter { it.isVisibleToUser }.mapNotNull { it.text?.toString() ?: it.contentDescription?.toString() }
            error("No accessible control: $label; visible controls: $visible")
        }
        fun action(label: String, scroll: Boolean = false): AccessibilityNodeInfo {
            var node = find(label,scroll)
            while(!node.isClickable && node.parent != null) node = node.parent
            assertTrue("$label is not reachable",node.isEnabled && node.isClickable)
            assertTrue("$label cannot take accessibility focus",node.isAccessibilityFocused || node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
            assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            evidence.put(JSONObject().put("label",label).put("class",node.className).put("selected",node.isSelected).put("checkable",node.isCheckable))
            return node
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var vm: GranulyxViewModel; lateinit var app: GranulyxApplication; lateinit var tour: ScreenTourViewModel
            scenario.onActivity { activity -> vm = ViewModelProvider(activity)[GranulyxViewModel::class.java]; app = activity.application as GranulyxApplication; tour = ViewModelProvider(activity,ScreenTourViewModel.Factory)[ScreenTourViewModel::class.java] }
            await { vm.state.value.ready }
            val settings = vm.state.value.settings; val report = vm.state.value.result?.id; val history = vm.state.value.history.map { it.id }
            val oldFolder = runBlocking { app.cleanerPreferences.folder() }
            val oldFlag = runBlocking { app.guidePreferences.screenTourHandled(ScreenTourKind.SETTINGS) }
            val directory = File(app.cacheDir,"cleaner-temporary/a11y-${UUID.randomUUID()}").apply { mkdirs(); File(this,"owned.txt").writeText("a11y") }
            try {
                action("Capture"); await { vm.state.value.screen == Screen.SETUP }
                action("History"); await { vm.state.value.screen == Screen.HISTORY }
                action("Settings"); await { vm.state.value.screen == Screen.SETTINGS }
                runBlocking { app.cleanerPreferences.setFolder(null) }
                scenario.onActivity { vm.go(Screen.CLEANER) }
                await { all(automation.rootInActiveWindow).any { it.text?.toString() == "Storage cleaner" } }
                val filter = action(app.getString(R.string.clean_old_filter),true)
                assertTrue("Filter must expose one named checkable control",filter.isCheckable)
                action(app.getString(R.string.clean_old_filter),true)
                // Close without selecting or deleting any item; native Back uses the app's callback.
                scenario.onActivity { vm.go(Screen.SETTINGS) }; await { vm.state.value.screen == Screen.SETTINGS }
                // Start from the real accessible entry after the Settings screen
                // is drawn, not the earlier ViewModel route-observation mirror.
                action("Settings guide",true)
                await { all(automation.rootInActiveWindow).any { it.text?.toString() == "Next" } }
                action("Next"); await { tour.state.value.step == 1 }
                action("Back"); await { tour.state.value.step == 0 }
                action("Skip"); await { tour.state.value.phase == null }
                assertTrue(directory.exists()); assertEquals(settings,vm.state.value.settings); assertEquals(report,vm.state.value.result?.id); assertEquals(history,vm.state.value.history.map { it.id })
                assertTrue(events.contains(AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED))
                File(app.filesDir,"verification/talkback.json").apply { parentFile!!.mkdirs(); writeText(JSONObject().put("talkback_connected",true).put("focus_events",events.count { it == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED }).put("controls",evidence).put("speech_listening","not automated").toString(2)) }
            } finally {
                scenario.onActivity { tour.close() }
                runBlocking { app.cleanerPreferences.setFolder(oldFolder); app.guidePreferences.setScreenTourHandled(ScreenTourKind.SETTINGS,oldFlag) }
                directory.deleteRecursively()
            }
        }
        automation.setOnAccessibilityEventListener(null)
    }
}
