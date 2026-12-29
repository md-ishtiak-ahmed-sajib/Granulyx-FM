package com.granulyx.fm

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.data.*
import com.granulyx.fm.model.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID

class StorageCleanerInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GranulyxViewModel
    private lateinit var directory: File
    private val app get() = compose.activity.application as GranulyxApplication
    private var previousFolder: String? = null
    private var nativeTree: android.net.Uri? = null
    @Before fun before() {
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15000) { vm.state.value.ready }
        Assume.assumeTrue("Preserve the user's unfinished session",runBlocking { app.drafts.current() == null })
        previousFolder = runBlocking { app.cleanerPreferences.folder() }; runBlocking { app.cleanerPreferences.setFolder(null) }
        directory = File(app.cacheDir,"cleaner-temporary/${UUID.randomUUID()}").apply { mkdirs(); File(this,"preview.jpg").writeText("owned-cleaner-test") }
        compose.runOnUiThread { vm.go(Screen.CLEANER) }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("cleanerScreen").fetchSemanticsNodes().isNotEmpty() }
    }
    @After fun after() { if(::directory.isInitialized) {
        directory.deleteRecursively()
        app.contentResolver.persistedUriPermissions.filter { it.uri.authority == "com.granulyx.fm.test.cleaner" || it.uri == nativeTree }.forEach { grant -> runCatching { app.contentResolver.releasePersistableUriPermission(grant.uri,(if(grant.isReadPermission) android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or (if(grant.isWritePermission) android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)) } }
        runBlocking { app.cleanerPreferences.setFolder(previousFolder) }
    } }
    private fun selectTemporary() {
        val cleaner = ViewModelProvider(compose.activity,StorageCleanerViewModel.factory(vm))[StorageCleanerViewModel::class.java]
        compose.waitUntil(15000) { cleaner.state.value.phase == CleanerPhase.READY }
        scroll("cleanerExpandTEMPORARY").performClick()
        // IDs are opaque; Android can alias /data/user/0 to /data/data.
        val id = cleaner.state.value.scan!!.items.single { it.category == CleanupCategory.TEMPORARY && it.name == directory.name }.id
        scroll("cleanerItem$id").performClick()
    }
    private fun scroll(tag: String): SemanticsNodeInteraction {
        compose.onNodeWithTag("cleanerScreen").performScrollToNode(hasTestTag(tag))
        return compose.onNodeWithTag(tag)
    }
    private fun review() { scroll("cleanerReview").performClick() }
    private fun evidence(name: String) {
        compose.waitForIdle()
        Thread.sleep(300) // Let the platform window draw before the evidence screenshot.
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        image?.let { bitmap -> val file = File(app.cacheDir,"cleaner-evidence/$name.png"); file.parentFile!!.mkdirs(); file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }; bitmap.recycle() }
    }
    @Test fun cancelledConfirmationAndBrowsingPreserveFilesAndSettings() {
        val settings = vm.state.value.settings; val count = vm.state.value.history.size
        scroll("cleanerReview").assertIsNotEnabled()
        selectTemporary(); evidence("selection-light"); review()
        compose.onNodeWithTag("cleanerCancel").performClick()
        assertTrue(directory.exists()); assertEquals(settings,vm.state.value.settings); assertEquals(count,vm.state.value.history.size)
        compose.onNodeWithTag("navHome").performClick(); assertTrue(directory.exists())
    }
    @Test fun confirmedCleanupShowsOutcomesAndPreservesResearch() {
        val before = vm.state.value.history.map { it.id }; selectTemporary(); review()
        compose.onNodeWithTag("cleanerDelete").assertIsDisplayed()
        evidence("confirmation")
        compose.onNodeWithTag("cleanerDelete").performClick()
        compose.waitUntil(15000) { !directory.exists() }
        scroll("cleanerRetry").assertExists()
        assertEquals(before,vm.state.value.history.map { it.id })
    }
    @Test fun smallDarkLargeTextKeepsConfirmationReachable() {
        lateinit var cleaner: StorageCleanerViewModel
        compose.runOnUiThread {
            cleaner = ViewModelProvider(compose.activity,StorageCleanerViewModel.factory(vm))[StorageCleanerViewModel::class.java]
            compose.activity.setContentForCleanerTest(cleaner)
        }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("cleanerScreen").fetchSemanticsNodes().isNotEmpty() }
        selectTemporary(); review()
        compose.onNodeWithTag("cleanerDelete").assertIsDisplayed()
        evidence("confirmation-dark-large")
        compose.onNodeWithTag("cleanerCancel").performClick(); assertTrue(directory.exists())
    }
    @Test fun folderPickerUsesOnlyTestProviderAndPersistsGrant() {
        val nativeFolder = InstrumentationRegistry.getArguments().getString("cleanerNativeFolder")
        require(nativeFolder == null || nativeFolder.matches(Regex("primary:Download/Granulyx-Cleaner-Test-[a-f0-9-]{36}")))
        val tree = android.provider.DocumentsContract.buildTreeDocumentUri(if(nativeFolder == null) "com.granulyx.fm.test.cleaner" else "com.android.externalstorage.documents",nativeFolder ?: "root")
        if(nativeFolder != null) nativeTree = tree
        runBlocking { app.cleanerPreferences.setFolder(tree.toString()) }
        val cleaner = ViewModelProvider(compose.activity,StorageCleanerViewModel.factory(vm))[StorageCleanerViewModel::class.java]
        compose.runOnUiThread { cleaner.scan() }
        compose.waitUntil(15000) { cleaner.state.value.phase == CleanerPhase.READY }
        scroll("cleanerFolder").performClick()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun tap(label: String): Boolean {
            val nodes = automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(label).orEmpty()
            for(node in nodes) { var target: android.view.accessibility.AccessibilityNodeInfo? = node
                while(target != null) { if(target.isClickable && target.isEnabled) return target.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK); target = target.parent }
            }
            return false
        }
        Thread.sleep(800)
        val useDeadline = System.currentTimeMillis()+10000
        var chosen = false
        while(System.currentTimeMillis()<useDeadline && !chosen) {
            val label = nativeFolder?.substringAfterLast('/') ?: "Granulyx app cleaner fixtures"
            val correctFolderShown = nativeFolder == null || automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(label).orEmpty().isNotEmpty()
            if(correctFolderShown) chosen = tap("ALLOW ACCESS TO \"${label.uppercase(java.util.Locale.ROOT)}\"") || tap("USE THIS FOLDER") || tap("Use this folder") || tap("SELECT") || tap("Select")
            Thread.sleep(200)
        }
        if(!chosen) {
            fun dump(node: android.view.accessibility.AccessibilityNodeInfo?, indent: String = "") {
                if(node == null) return
                android.util.Log.e("CleanerPickerFixture","$indent${node.viewIdResourceName}: ${node.text} / ${node.contentDescription} enabled=${node.isEnabled} clickable=${node.isClickable}")
                for(index in 0 until node.childCount) dump(node.getChild(index),indent+" ")
            }
            dump(automation.rootInActiveWindow)
        }
        assertTrue("Confirm only the owned provider folder",chosen)
        val allowDeadline = System.currentTimeMillis()+5000
        while(System.currentTimeMillis()<allowDeadline && app.contentResolver.persistedUriPermissions.none { it.uri == tree }) { tap("ALLOW"); tap("Allow"); Thread.sleep(200) }
        compose.waitUntil(15000) { app.contentResolver.persistedUriPermissions.any { it.uri == tree } }
        assertEquals(tree.toString(),runBlocking { app.cleanerPreferences.folder() })
        if(nativeFolder != null) {
            compose.waitUntil(15000) { cleaner.state.value.phase == CleanerPhase.READY && cleaner.state.value.scan?.items?.any { it.name == "old.zip" && it.eligible } == true }
            val rows = cleaner.state.value.scan!!.items.filter { it.category == CleanupCategory.BACKUP }
            assertEquals(setOf("old.zip","new.zip"),rows.map { it.name }.toSet())
            assertFalse(rows.single { it.name == "new.zip" }.eligible)
            val old = rows.single { it.name == "old.zip" }
            scroll("cleanerExpandBACKUP").performClick(); scroll("cleanerItem${old.id}").performClick()
            review(); compose.onNodeWithTag("cleanerDelete").performClick()
            compose.waitUntil(15000) { cleaner.state.value.phase == CleanerPhase.COMPLETED }
            assertEquals(CleanupDisposition.DELETED,cleaner.state.value.outcomes.single().disposition)
            assertEquals(setOf("new.zip"),SafBackupDocuments(app.contentResolver).list(tree.toString()).map { it.name }.toSet())
        }
        assertTrue(directory.exists())
    }
    @Test fun recreationRetainsSelectionWithoutAutomaticDelete() {
        selectTemporary(); compose.activityRule.scenario.recreate()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("cleanerScreen").fetchSemanticsNodes().isNotEmpty() }
        val cleaner = ViewModelProvider(compose.activity,StorageCleanerViewModel.factory(vm))[StorageCleanerViewModel::class.java]
        compose.waitUntil(15000) { cleaner.state.value.phase == CleanerPhase.READY }
        scroll("cleanerReview").assertIsEnabled()
        assertTrue(directory.exists()); review(); compose.onNodeWithTag("cleanerCancel").performClick()
    }
}

private fun MainActivity.setContentForCleanerTest(cleaner: StorageCleanerViewModel) {
    setContent {
        val density = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density,2f)) {
            com.granulyx.fm.ui.PremiumTheme(dark = true,reducedMotion = true) {
                androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background,contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface) {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.requiredWidth(320.dp)) { StorageCleanerScreen(cleaner) }
                }
            }
        }
    }
}
