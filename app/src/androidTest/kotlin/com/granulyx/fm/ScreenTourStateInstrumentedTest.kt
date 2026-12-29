package com.granulyx.fm

import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.granulyx.fm.data.*
import com.granulyx.fm.guide.*
import org.junit.Test
import org.junit.Assert.*

class ScreenTourStateInstrumentedTest {
    private class Preferences(private val fail: Boolean = false) : ScreenTourPreferences {
        val handled = mutableSetOf<ScreenTourKind>()
        override suspend fun screenTourHandled(kind: ScreenTourKind): Boolean { if (fail) error("storage failure"); return kind in handled }
        override suspend fun setScreenTourHandled(kind: ScreenTourKind, handled: Boolean) {
            if (fail) error("storage failure")
            if (handled) this.handled += kind else this.handled -= kind
        }
    }
    @Test fun invitationsAreIndependentAndReplayStartsAtPhaseBeginning() = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val preferences = Preferences()
        val vm = ScreenTourViewModel(SavedStateHandle(), preferences)
        assertTrue(vm.state.value.settingsOffer); assertTrue(vm.state.value.captureOffer)
        vm.skipOffer(ScreenTourKind.SETTINGS)
        assertFalse(vm.state.value.settingsOffer); assertTrue(vm.state.value.captureOffer)
        vm.start(ScreenTourPhase.SETTINGS); repeat(10) { vm.next() }
        assertNull(vm.state.value.phase)
        vm.start(ScreenTourPhase.SETTINGS); assertEquals(0, vm.state.value.step)
        vm.back(); assertNull(vm.state.value.phase)
        val fresh = ScreenTourViewModel(SavedStateHandle(), preferences)
        assertFalse(fresh.state.value.settingsOffer); assertTrue(fresh.state.value.captureOffer)
    }
    @Test fun primitiveStateRestoresAndNormalContinueChangesPhase() = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val saved = SavedStateHandle(); val preferences = Preferences()
        val vm = ScreenTourViewModel(saved, preferences)
        vm.start(ScreenTourPhase.SETUP); repeat(3) { vm.next() }; vm.pauseExternal()
        val restored = ScreenTourViewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }), preferences)
        assertEquals(vm.state.value, restored.state.value)
        restored.resumeExternal(); restored.routeShown("capture/camera", false)
        assertEquals(ScreenTourPhase.CAMERA, restored.state.value.phase); assertEquals(0, restored.state.value.step)
        restored.next(); restored.back(); assertEquals(0, restored.state.value.step)
        restored.routeShown("capture/analysis", true); assertNull(restored.state.value.phase)
        restored.start(ScreenTourPhase.SETTINGS); restored.routeShown("home", false); assertNull(restored.state.value.phase)
        restored.start(ScreenTourPhase.SETUP); restored.routeShown("capture/camera", false); assertNull(restored.state.value.phase)
    }
    @Test fun failedPreferencesAndMissingTargetDoNotBlockReading() = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val vm = ScreenTourViewModel(SavedStateHandle(), Preferences(true))
        assertTrue(vm.state.value.preferenceFailed)
        vm.start(ScreenTourPhase.CAMERA); repeat(5) { vm.next() }; assertNull(vm.state.value.phase)
        assertTrue(vm.state.value.preferenceFailed)
        assertEquals(19, screenTourSteps.values.sumOf { it.size })
        assertEquals(19, screenTourSteps.values.flatten().map { it.id }.toSet().size)
    }
}
