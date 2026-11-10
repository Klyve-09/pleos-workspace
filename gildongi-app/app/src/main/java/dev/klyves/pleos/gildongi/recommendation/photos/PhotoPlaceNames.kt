package dev.klyves.pleos.gildongi.recommendation.photos

import dev.klyves.pleos.gildongi.recommendation.RecommendationPlace

/** Geographic aliases come from the verified place's address, never from a fixed venue list. */
internal fun photoNamesMatch(place: RecommendationPlace, title: String): Boolean {
    val areas = place.address.split(' ').mapNotNull { word ->
        listOf("특별자치시", "특별시", "광역시", "시", "군", "구")
            .firstOrNull { word.endsWith(it) }?.let { word.removeSuffix(it) }
            ?.takeIf { it.length >= 2 }
    }.toSet()
    fun variants(name: String): Set<String> {
        val qualified = Regex("\\(([^)]*)\\)$").replace(name) { match ->
            if (match.groupValues[1] in areas) "" else match.value
        }
        val clean = qualified.filter(Char::isLetterOrDigit)
            .replaceFirst(Regex("^옛"), "구").removeSuffix("본관")
        return setOf(clean) + areas.filter { clean.startsWith(it) }.map(clean::removePrefix)
    }
    return variants(place.name).intersect(variants(title)).any(String::isNotBlank)
}
