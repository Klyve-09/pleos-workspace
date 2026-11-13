package dev.klyves.pleos.gildongi.agent.policy

import dev.klyves.pleos.gildongi.agent.contract.GildongiModelChoice
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionOption
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionRequest
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace

internal object GildongiSelectionPolicy {
    fun orderedCandidates(places: List<VerifiedPlace>): List<VerifiedPlace> = places.sortedWith(
        compareBy(
            { !it.matchesContext },
            { it.place.tour?.event?.daysUntilStart ?: 0 },
            { it.detour?.seconds ?: it.road.seconds },
            { it.detour?.meters ?: it.road.meters },
        ),
    )

    fun request(kind: PlaceRequest, places: List<VerifiedPlace>): GildongiSelectionRequest {
        val contextual = kind == PlaceRequest.CONTEXTUAL
        val comparison = when {
            kind == PlaceRequest.EVENT ->
                "1) lower eventDayPriority; 2) lower seconds; 3) lower meters; " +
                    "4) lower numeric suffix in id. "
            places.firstOrNull()?.category?.commute == true ->
                "1) lower extra driving seconds; 2) lower extra driving meters; " +
                    "3) lower numeric suffix in id. "
            contextual ->
                "1) matchesContext=true before false; 2) lower eventDayPriority; " +
                    "3) lower seconds; 4) lower meters; 5) lower numeric suffix in id. "
            else ->
                "1) lower seconds; 2) lower meters; 3) lower numeric suffix in id. "
        }
        val instructions =
            "Compare these verified candidates using this exact priority order: " +
                comparison +
                "Stop at the first unequal field. All listed candidates are eligible. " +
                "Candidates equal on every field are equally acceptable; " +
                "use the ID tie-break instead of deferring. " +
                "Compare only the supplied facts, " +
                "not unstated personal taste or live availability. " +
                "Choose none if the candidates list is empty. " +
                "Choose defer only if a required comparison field is missing or invalid."
        val options = places.mapIndexed { index, option ->
            val days = option.place.tour?.event?.daysUntilStart
            val id = "p$index"
            val meters = option.detour?.meters ?: option.road.meters
            val seconds = option.detour?.seconds ?: option.road.seconds
            GildongiSelectionOption(
                id,
                meters,
                seconds,
                "Verified candidate $id: choose this candidate only if it wins " +
                    "the ordered comparison.",
                days,
                option.category.name.takeIf {
                    contextual
                },
                option.matchesContext.takeIf { contextual },
                (days ?: 0).takeIf { contextual || kind == PlaceRequest.EVENT },
            )
        }
        return GildongiSelectionRequest(kind, instructions, options)
    }

    fun accepted(choice: GildongiModelChoice?, request: GildongiSelectionRequest): String? =
        choice?.choice?.takeIf { id ->
            choice.confidence in 0.70..1.0 &&
                (id in setOf("none", "defer") || request.options.any { it.id == id })
        }
}
