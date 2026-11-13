package dev.klyves.pleos.gildongi.agent.policy

import dev.klyves.pleos.gildongi.agent.contract.GildongiModelChoice
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionOption
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionRequest
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.VerifiedPlace

internal object GildongiSelectionPolicy {
    fun request(kind: PlaceRequest, places: List<VerifiedPlace>): GildongiSelectionRequest {
        val contextual = kind == PlaceRequest.CONTEXTUAL
        val instructions = when {
            kind == PlaceRequest.EVENT ->
                "Prefer events whose dates include today, then the soonest upcoming event. " +
                    "For equal dates, prefer the shortest verified driving time, then distance."
            kind == PlaceRequest.LODGING ->
                "Select nearby lodging by shortest verified driving time, then distance. " +
                    "Every listed option passed the road access checks."
            places.firstOrNull()?.category?.commute == true ->
                "Every listed candidate has passed the destination-access and detour checks. " +
                    "Select the verified candidate with the least extra driving time, " +
                    "then least extra distance. If both extra values are equal, " +
                    "choose the lowest numeric candidate ID (p0 before p1)."
            contextual ->
                "Select a verified option marked for the journey when one is available. " +
                    "When comparing events, prefer an event whose dates include today, " +
                    "then the soonest upcoming event. For otherwise comparable options, " +
                    "prefer shorter verified driving time, then distance."
            else ->
                "Select the verified candidate with the shortest driving time, then shortest distance."
        }
        val options = places.mapIndexed { index, option ->
            val days = option.place.tour?.event?.daysUntilStart
            val timing = when (days) {
                null -> ""
                0 -> " Its event dates include today."
                else -> " The event starts in $days days."
            }
            val fit = if (contextual) {
                " Category: ${option.category.name}. Journey priority: ${option.matchesContext}."
            } else {
                ""
            }
            val id = "p$index"
            val meters = option.detour?.meters ?: option.road.meters
            val seconds = option.detour?.seconds ?: option.road.seconds
            GildongiSelectionOption(
                id,
                meters,
                seconds,
                "Verified candidate $id: $seconds seconds and $meters meters.$fit$timing",
                days,
                option.category.name.takeIf {
                    contextual
                },
                option.matchesContext.takeIf { contextual },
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
