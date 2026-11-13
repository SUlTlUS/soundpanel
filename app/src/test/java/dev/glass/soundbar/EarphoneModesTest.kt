package dev.glass.soundbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EarphoneModesTest {
    private val supported = listOf(1, 5, 10, 2)
    private val selected = EarphoneMode.ANC.bit or EarphoneMode.TRANSPARENCY.bit

    @Test fun currentModeOutsideSelectionKeepsItsIconAndEntersTheSelectedCycle() {
        val state = EarphoneModes.State("Headset", "address", 10, supported)
        assertEquals("qs_detail_tile_noise_reduction_adaptive", state.icon)
        assertEquals(5, state.next(selected))
        assertEquals(2, state.copy(mode = 5).next(selected))
        assertEquals(5, state.copy(mode = 2).next(selected))
    }

    @Test fun currentModeCanBeDisplayedWithoutACycleTarget() {
        val state = EarphoneModes.State("Headset", "address", 1, listOf(5, 2))
        assertEquals("qs_detail_tile_earphne", state.icon)
        assertNull(state.next(EarphoneMode.ADAPTIVE.bit))
        assertNull(state.next(0))
        assertEquals(2, state.next(EarphoneMode.TRANSPARENCY.bit))
        assertNull(state.copy(mode = 2).next(EarphoneMode.TRANSPARENCY.bit))
    }
}
