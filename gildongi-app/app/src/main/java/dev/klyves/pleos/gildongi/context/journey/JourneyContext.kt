package dev.klyves.pleos.gildongi.context.journey

/** A description received through the Gleo interface, not a verbatim STT transcript. */
data class JourneyContext(val situationText: String, val revision: Long) {
    companion object {
        const val MAX_SITUATION_CHARACTERS = 200

        fun normalize(text: String): String {
            val normalized = text.trim().replace(Regex("\\s+"), " ")
            require(normalized.isNotBlank()) { "A journey description is required." }
            require(normalized.codePointCount(0, normalized.length) <= MAX_SITUATION_CHARACTERS) {
                "The journey description must not exceed $MAX_SITUATION_CHARACTERS characters."
            }
            return normalized
        }
    }
}
