package com.example.a2uisample.agent

import org.json.JSONObject
import kotlin.math.abs

internal interface JevOption {
    val id: String
}

internal enum class BrewMethod(override val id: String) : JevOption {
    ESPRESSO("espresso"), POUR_OVER("pourOver"), FRENCH_PRESS("frenchPress"),
    DRIP("drip"), COLD_BREW("coldBrew"), UNKNOWN("unknown"),
}

internal enum class BrewTaste(override val id: String) : JevOption {
    SOUR("sour"), BITTER("bitter"), WEAK("weak"), ASTRINGENT("astringent"),
    FLAT("flat"), BALANCED("balanced"), UNKNOWN("unknown"),
}

internal enum class CoffeeTopic(override val id: String) : JevOption {
    COFFEE("coffee"), OTHER("other"), UNKNOWN("unknown"),
}

internal data class JevChoice<T>(val value: T, val confidence: Double)

internal data class JevDecision(
    val topic: JevChoice<CoffeeTopic>,
    val method: JevChoice<BrewMethod>,
    val taste: JevChoice<BrewTaste>,
)

/** TypeSafe System One wire contract, separate from networking and A2UI rendering. */
internal object JevProtocol {
    private val topics = linkedMapOf(
        CoffeeTopic.COFFEE to "Describing coffee, its preparation, taste, or the result of a previous coffee adjustment.",
        CoffeeTopic.OTHER to "Clearly unrelated to preparing or tasting coffee.",
        CoffeeTopic.UNKNOWN to "Too little information to tell whether this concerns coffee.",
    )
    private val methods = linkedMapOf(
        BrewMethod.ESPRESSO to "Espresso, a pressurized machine, or a timed espresso shot.",
        BrewMethod.POUR_OVER to "Manual pour-over, hand drip, V60, or Chemex.",
        BrewMethod.FRENCH_PRESS to "French press, cafetiere, or a plunger immersion brewer.",
        BrewMethod.DRIP to "An automatic filter or drip coffee machine.",
        BrewMethod.COLD_BREW to "Coffee steeped in cold water for several hours.",
        BrewMethod.UNKNOWN to "The brewing method is missing, ambiguous, or outside these options.",
    )
    private val tastes = linkedMapOf(
        BrewTaste.SOUR to "The current coffee tastes excessively sour or acidic.",
        BrewTaste.BITTER to "The current coffee tastes excessively bitter.",
        BrewTaste.WEAK to "The current coffee tastes thin, watery, or too weak.",
        BrewTaste.ASTRINGENT to "The current coffee tastes dry, harsh, or astringent.",
        BrewTaste.FLAT to "The current coffee tastes stale, flat, or lacks aroma.",
        BrewTaste.BALANCED to "The user explicitly says the current coffee tastes good, sweet, and balanced.",
        BrewTaste.UNKNOWN to "The current taste is missing, ambiguous, or outside these options.",
    )

    fun request(state: JSONObject, model: String): JSONObject =
        JSONObject()
            .put("model", model)
            .put("state", state)
            .put(
                "questions",
                JSONObject()
                    .put("topic", question("Is the current user request about coffee?", topics))
                    .put(
                        "method",
                        question(
                            "Which brewing method is being used? Use confirmed_method only when it is not unknown. " +
                                "Otherwise infer from current_event and problem. A method selection in current_event " +
                                "overrides older history. Never invent a missing method.",
                            methods,
                        ),
                    )
                    .put(
                        "taste",
                        question(
                            "What is the main CURRENT taste problem? Read current_event first. " +
                                "Explicit taste selections and the latest result override the original problem and history. " +
                                "If several tastes are selected, choose the dominant problem; choose balanced only if " +
                                "no problem taste is selected. Choose unknown if not specified.",
                            tastes,
                        ),
                    ),
            )

    private fun <T : JevOption> question(instructions: String, options: Map<T, String>): JSONObject =
        JSONObject()
            .put("type", "choice")
            .put("instructions", instructions)
            .put("criteria", JSONObject(options.mapKeys { it.key.id }))

    fun parse(response: JSONObject): JevDecision {
        val answers = response.getJSONObject("answers")
        require(answers.keys().asSequence().toSet() == setOf("topic", "method", "taste")) {
            "Unexpected Jev answer names"
        }
        return JevDecision(
            selected(answers, "topic", topics.keys),
            selected(answers, "method", methods.keys),
            selected(answers, "taste", tastes.keys),
        )
    }

    private fun <T : JevOption> selected(answers: JSONObject, name: String, options: Set<T>): JevChoice<T> {
        val answer = answers.getJSONObject(name)
        require(answer.getString("type") == "choice") { "Expected a choice answer" }
        val option = options.singleOrNull { it.id == answer.getString("choice") }
        requireNotNull(option) { "Jev selected an unknown option" }
        val confidence = probability(answer.get("confidence"))
        val distribution = answer.getJSONObject("probabilities")
        require(distribution.keys().asSequence().toSet() == options.map { it.id }.toSet()) {
            "Incomplete Jev probability distribution"
        }
        val probabilities = options.associateWith { probability(distribution.get(it.id)) }
        require(abs(probabilities.values.sum() - 1.0) < 0.02) { "Invalid Jev probability sum" }
        require(probabilities.getValue(option) >= probabilities.values.max() - 1e-6) {
            "Jev choice disagrees with its probabilities"
        }
        // A claimed high confidence must not override an almost uniform distribution.
        val uniform = 1.0 / options.size
        val derivedConfidence = ((probabilities.getValue(option) - uniform) / (1.0 - uniform)).coerceIn(0.0, 1.0)
        return JevChoice(option, minOf(confidence, derivedConfidence))
    }

    private fun probability(value: Any): Double {
        require(value is Number) { "Expected a numeric Jev probability" }
        return value.toDouble().also { require(it.isFinite() && it in 0.0..1.0) { "Invalid Jev probability" } }
    }
}
