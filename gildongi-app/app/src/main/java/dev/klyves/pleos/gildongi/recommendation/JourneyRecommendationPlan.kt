package dev.klyves.pleos.gildongi.recommendation

internal class JourneyRecommendationPlan private constructor(
    val categories: List<PlaceRequest>,
    val preferred: Set<PlaceRequest>,
) {
    val commute: Boolean get() = categories.firstOrNull()?.commute == true

    companion object {
        private val travelCues = linkedMapOf(
            PlaceRequest.ATTRACTION to CategoryCue(
                "관광|명소|구경|둘러보|산책|박물관|유적|\\b(?:sightseeing|attractions?|museums?)\\b",
            ),
            PlaceRequest.EVENT to CategoryCue(
                "축제|행사|전시|공연|콘서트|페스티벌|\\b(?:events?|festivals?|exhibitions?|concerts?)\\b",
            ),
            PlaceRequest.LODGING to CategoryCue(
                "숙박|숙소|호텔|펜션|리조트|게스트하우스|캠핑|차박|하룻밤|묵[을으고]|[1-9]\\d*\\s*박|" +
                    "\\b(?:lodging|hotels?|overnight|guesthouses?|camping)\\b",
            ),
        )
        private val dayTrip =
            Regex("당일\\s*(?:치기|여행|나들이)|\\bday[- ]trip\\b", RegexOption.IGNORE_CASE)
        private val commute =
            Regex("출근|퇴근|통근|\\b(?:commut(?:e|ing)|(?:to|from) work)\\b", RegexOption.IGNORE_CASE)
        private val travel =
            Regex("여행|나들이|데이트|\\b(?:trip|travel|vacation)\\b", RegexOption.IGNORE_CASE)

        fun from(situationText: String): JourneyRecommendationPlan {
            val allowed = travelCues.filter { (kind, cue) ->
                !cue.exclusion.containsMatchIn(situationText) &&
                    (kind != PlaceRequest.LODGING || !dayTrip.containsMatchIn(situationText))
            }
            val named = allowed.filterValues { it.mention.containsMatchIn(situationText) }.keys
            if (named.isEmpty() &&
                commute.containsMatchIn(situationText) &&
                !travel.containsMatchIn(situationText)
            ) {
                return JourneyRecommendationPlan(
                    listOf(PlaceRequest.PARKING, PlaceRequest.CONVENIENCE),
                    emptySet(),
                )
            }
            val preferred = named.ifEmpty {
                allowed.keys - PlaceRequest.LODGING
            }
            val categories = preferred + allowed.keys
            return JourneyRecommendationPlan(categories.toList(), preferred)
        }
    }

    private class CategoryCue(words: String) {
        val mention = Regex(words, RegexOption.IGNORE_CASE)
        val exclusion = Regex(
            "(?:$words)\\s*(?:은|는|이|가|을|를)?\\s*" +
                "(?:필요\\s*(?:가\\s*)?없|없이|안\\s*[하해할]|빼|제외|말고)|" +
                "\\b(?:no|without|skip)\\s+(?:$words)",
            RegexOption.IGNORE_CASE,
        )
    }
}
