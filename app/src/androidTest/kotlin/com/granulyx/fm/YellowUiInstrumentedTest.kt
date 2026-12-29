package com.granulyx.fm

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.granulyx.fm.data.*
import com.granulyx.fm.ui.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import java.io.File

class YellowUiInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GranulyxViewModel
    private lateinit var previous: AppearancePreferences
    private val app get() = compose.activity.application as GranulyxApplication
    @Before fun before() {
        compose.runOnUiThread { vm = ViewModelProvider(compose.activity)[GranulyxViewModel::class.java] }
        compose.waitUntil(15_000) { vm.state.value.ready }
        previous = runBlocking { app.appearance.preferences.first() }
    }
    @After fun after() { if(::previous.isInitialized) runBlocking { app.appearance.save(previous) } }
    private fun contrast(a: Color,b: Color): Float = (maxOf(a.luminance(),b.luminance())+.05f)/(minOf(a.luminance(),b.luminance())+.05f)
    private fun shot(name: String) {
        val target=File(app.filesDir,"verification/yellow-$name.png").apply { parentFile!!.mkdirs() }
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!.let { bitmap -> target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }; bitmap.recycle() }
    }
    @Test fun textControlsChartsAndGlassMeetContrastTargets() {
        for((scheme,roles) in listOf(YellowLightScheme to YellowLightRoles,YellowDarkScheme to YellowDarkRoles)) {
            val textPairs=listOf(scheme.onSurface to scheme.surface,scheme.onBackground to scheme.background,
                scheme.primary to scheme.surface,scheme.primary to scheme.background,
                scheme.onPrimaryContainer to scheme.primaryContainer,scheme.onSecondaryContainer to scheme.secondaryContainer,
                scheme.onSurfaceVariant to scheme.surface,scheme.onSurfaceVariant to scheme.background,
                scheme.onErrorContainer to scheme.errorContainer,roles.onAction to roles.action,
                roles.onSuccessContainer to roles.successContainer,roles.onWarningContainer to roles.warningContainer)
            for((ink,fill) in textPairs) assertTrue("Unreadable text contrast ${contrast(ink,fill)}",contrast(ink,fill)>=4.5f)
            for(fill in listOf(scheme.surface,scheme.background)) assertTrue("Control outline",contrast(scheme.outline,fill)>=3f)
            for(ink in listOf(roles.chartEstimate,roles.chartComparison)) assertTrue("Chart contrast",contrast(ink,scheme.surface)>=3f)
            // Glass uses opaque gradient stops. Every interpolated fill must support ordinary text.
            for(n in 0..20) {
                val t=n/20f
                val fill=androidx.compose.ui.graphics.lerp(scheme.primaryContainer,scheme.surface,t)
                assertTrue("Glass body contrast",contrast(scheme.onSurface,fill)>=4.5f)
                assertTrue("Glass supporting contrast",contrast(scheme.onSurfaceVariant,fill)>=4.5f)
            }
        }
    }
    @Test fun compactLargeTextKeepsEvidenceAndActionsReachable() {
        for(dark in listOf(false,true)) {
            compose.runOnUiThread { compose.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f,2f)) {
                    PremiumTheme(dark,reducedMotion=true,reducedTransparency=true) {
                        Surface { Column(Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            SectionTitle("Research estimate")
                            EvidenceRow("Specimen coverage","Detected visible coarse fraction only",Modifier.testTag("yellowEvidence"))
                            ResearchStatus.entries.forEach { StatusRow("${it.name}: marker and quality evidence",status = it) }
                            PrimaryAction({},Modifier.fillMaxWidth().testTag("yellowPrimary")) { Text("Continue") }
                            OutlinedButton({},Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("yellowSecondary")) { Text("Review settings") }
                        } }
                    }
                }
            } }
            compose.onNodeWithTag("yellowEvidence").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("yellowPrimary").performScrollTo().assertIsDisplayed()
            assertTrue(compose.onNodeWithTag("yellowPrimary").fetchSemanticsNode().boundsInRoot.height >= 48f)
            compose.onNodeWithTag("yellowSecondary").performScrollTo().assertIsDisplayed()
            shot(if(dark) "components-dark-320-200" else "components-light-320-200")
        }
    }
    @Test fun themesAndScreensPreserveScientificPreferences() {
        val scientific=runBlocking { app.settings.load() }
        for(theme in listOf(ThemePreference.LIGHT,ThemePreference.DARK)) {
            runBlocking { app.appearance.save(AppearancePreferences(theme=theme)) }
            compose.waitUntil(5000) { vm.state.value.appearance.theme == theme }
            for(screen in listOf("Home","Capture","History","Settings")) {
                compose.onNodeWithTag("nav$screen").performClick()
                compose.onNodeWithTag("nav$screen").assertIsSelected()
                shot("${theme.name.lowercase()}-${screen.lowercase()}")
            }
        }
        assertEquals(scientific,runBlocking { app.settings.load() })
    }
}
