package com.example

import com.example.media.ActiveMediaTarget
import com.example.media.AutoWebMediaBridge
import com.example.media.AutoWebMediaJs
import com.example.media.WebMediaAction
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AutoWebMediaBridgeTest {

    private val owner = Any()
    private val staleOwner = Any()

    @Before
    fun setUp() {
        AutoWebMediaBridge.resetSession()
    }

    @After
    fun tearDown() {
        AutoWebMediaBridge.clearHandlers(owner)
        AutoWebMediaBridge.resetSession()
    }

    @Test
    fun parsePollResultHandlesPlayingAndTitle() {
        val playing = AutoWebMediaJs.parsePollResult("\"1|Mavi Duvar\"")
        assertEquals(true to "Mavi Duvar", playing)

        val paused = AutoWebMediaJs.parsePollResult("\"0|YouTube Music\"")
        assertEquals(false to "YouTube Music", paused)

        assertNull(AutoWebMediaJs.parsePollResult("null"))
        assertNull(AutoWebMediaJs.parsePollResult(""))
    }

    @Test
    fun webPlaybackTakesControlAndStaysActiveWhenPaused() {
        AutoWebMediaBridge.updateWebStatus(
            isMusic = true,
            isPlaying = false,
            title = "YouTube Music",
            url = "https://music.youtube.com"
        )
        assertEquals(ActiveMediaTarget.RADIO, AutoWebMediaBridge.state.value.target)

        AutoWebMediaBridge.updateWebStatus(
            isMusic = true,
            isPlaying = true,
            title = "Test Şarkı",
            url = "https://music.youtube.com/watch?v=1"
        )
        assertEquals(ActiveMediaTarget.WEB_BROWSER, AutoWebMediaBridge.state.value.target)
        assertTrue(AutoWebMediaBridge.state.value.isPlaying)
        assertEquals("Test Şarkı", AutoWebMediaBridge.state.value.title)

        // Pausing web keeps WEB_BROWSER target so steering wheel play resumes the song
        AutoWebMediaBridge.updateWebStatus(
            isMusic = true,
            isPlaying = false,
            title = "Test Şarkı",
            url = "https://music.youtube.com/watch?v=1"
        )
        assertEquals(ActiveMediaTarget.WEB_BROWSER, AutoWebMediaBridge.state.value.target)
        assertFalse(AutoWebMediaBridge.state.value.isPlaying)
    }

    @Test
    fun executeActionRoutesToOwnerAndIgnoresStaleClear() {
        val received = mutableListOf<WebMediaAction>()
        var pausedOnlyCount = 0
        AutoWebMediaBridge.registerHandlers(
            ownerToken = owner,
            onAction = { received.add(it) },
            onPauseOnly = { pausedOnlyCount++ }
        )

        AutoWebMediaBridge.clearHandlers(staleOwner)
        assertTrue(AutoWebMediaBridge.executeAction(WebMediaAction.NEXT))
        assertTrue(AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS))
        assertEquals(listOf(WebMediaAction.NEXT, WebMediaAction.PREVIOUS), received)

        AutoWebMediaBridge.stopAndHandOffToRadio()
        assertEquals(1, pausedOnlyCount)
        assertEquals(ActiveMediaTarget.RADIO, AutoWebMediaBridge.state.value.target)
        assertFalse(AutoWebMediaBridge.state.value.isPlaying)
    }
}
