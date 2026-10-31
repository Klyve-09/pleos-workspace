package com.example.a2uisample.agent

import android.content.res.Resources
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import com.example.a2uisample.BuildConfig
import kotlinx.coroutines.flow.Flow

/**
 * The agent side of the conversation. Each call returns a stream of A2UI v0.9.1 JSON messages
 * for the renderer.
 *
 * [FakeAgent] scripts a coffee order, [ClaudeAgent] generates troubleshooting screens, and
 * [JevAgent] classifies the brewing problem and renders app-owned troubleshooting screens.
 */
interface Agent {
    /** The opening turn: create the surface and show the first screen. */
    fun connect(): Flow<String>

    /** One agent turn in response to a user action. */
    fun respondTo(event: A2uiClientEventMessage): Flow<String>
}

/**
 * AGENT_MODE selects an agent explicitly. Auto prefers Claude when its key is present, then Jev
 * when only its key is present, and otherwise the offline agent. Only Claude needs the catalog.
 */
fun createAgent(catalogSchema: String, resources: Resources): Agent =
    when (
        AgentMode.resolve(
            BuildConfig.AGENT_MODE,
            hasClaudeKey = BuildConfig.ANTHROPIC_API_KEY.isNotBlank(),
            hasJevKey = BuildConfig.TYPESAFE_API_KEY.isNotBlank(),
        )
    ) {
        AgentMode.CLAUDE -> ClaudeAgent(
            apiKey = BuildConfig.ANTHROPIC_API_KEY,
            model = BuildConfig.ANTHROPIC_MODEL,
            catalogSchema = catalogSchema,
            resources = resources,
        )
        AgentMode.JEV -> JevAgent(
            resources = resources,
            provider = TypeSafeJevClient(BuildConfig.TYPESAFE_API_KEY, BuildConfig.TYPESAFE_MODEL),
        )
        AgentMode.FAKE -> FakeAgent(resources)
    }

internal enum class AgentMode {
    FAKE, CLAUDE, JEV;

    companion object {
        fun resolve(mode: String, hasClaudeKey: Boolean, hasJevKey: Boolean): AgentMode =
            when (mode) {
                "auto" -> when {
                    hasClaudeKey -> CLAUDE
                    hasJevKey -> JEV
                    else -> FAKE
                }
                "fake" -> FAKE
                "claude" -> CLAUDE.also { require(hasClaudeKey) { "ANTHROPIC_API_KEY is required" } }
                "jev" -> JEV.also { require(hasJevKey) { "TYPESAFE_API_KEY is required" } }
                else -> error("Unknown AGENT_MODE: $mode")
            }
    }
}
