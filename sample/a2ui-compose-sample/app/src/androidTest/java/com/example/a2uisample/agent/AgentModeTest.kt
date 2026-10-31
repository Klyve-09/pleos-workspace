package com.example.a2uisample.agent

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AgentModeTest {
    @Test
    fun autoPreservesClaudePriorityAndSupportsJevOnlyKey() {
        assertEquals(AgentMode.FAKE, AgentMode.resolve("auto", false, false))
        assertEquals(AgentMode.CLAUDE, AgentMode.resolve("auto", true, false))
        assertEquals(AgentMode.JEV, AgentMode.resolve("auto", false, true))
        assertEquals(AgentMode.CLAUDE, AgentMode.resolve("auto", true, true))
        assertEquals(AgentMode.JEV, AgentMode.resolve("jev", true, true))
        assertEquals(AgentMode.FAKE, AgentMode.resolve("fake", true, true))
    }

    @Test
    fun explicitModesRejectMissingKeysAndUnknownNames() {
        assertTrue(runCatching { AgentMode.resolve("jev", true, false) }.isFailure)
        assertTrue(runCatching { AgentMode.resolve("claude", false, true) }.isFailure)
        assertTrue(runCatching { AgentMode.resolve("unknown", true, true) }.isFailure)
    }
}
