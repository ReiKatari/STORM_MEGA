package com.stormmega.emulator.ui

import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.ui.emulator.togglePauseTileVisibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseMenuReactiveToggleTest {

    @Test
    fun pauseTileToggleUpdatesReactiveStateSynchronously() {
        MegaPrefs.setHiddenPauseTiles(emptySet())
        assertTrue(MegaPrefs.hiddenPauseTilesState.value.isEmpty())

        val hiddenAudio = togglePauseTileVisibility(MegaPrefs.hiddenPauseTilesState.value, "audio", show = false)
        MegaPrefs.setHiddenPauseTiles(hiddenAudio)
        assertTrue("audio" in MegaPrefs.hiddenPauseTilesState.value)
        assertEquals(setOf("audio"), MegaPrefs.getHiddenPauseTiles())

        val hiddenTwo = togglePauseTileVisibility(MegaPrefs.hiddenPauseTilesState.value, "video", show = false)
        MegaPrefs.setHiddenPauseTiles(hiddenTwo)
        assertEquals(setOf("audio", "video"), MegaPrefs.hiddenPauseTilesState.value)

        val shownAudio = togglePauseTileVisibility(MegaPrefs.hiddenPauseTilesState.value, "audio", show = true)
        MegaPrefs.setHiddenPauseTiles(shownAudio)
        assertFalse("audio" in MegaPrefs.hiddenPauseTilesState.value)
        assertEquals(setOf("video"), MegaPrefs.hiddenPauseTilesState.value)

        MegaPrefs.setHiddenPauseTiles(emptySet())
        assertTrue(MegaPrefs.hiddenPauseTilesState.value.isEmpty())
    }
}
