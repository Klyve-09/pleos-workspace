package dev.klyves.pleos.gildongi.app.di

import android.content.Context
import android.os.SystemClock
import dev.klyves.pleos.gildongi.agent.commute.GildongiCommuteAgent
import dev.klyves.pleos.gildongi.agent.contract.GildongiClock
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationModelProvider
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationModelSession
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.routing.GildongiJourneyRouter
import dev.klyves.pleos.gildongi.agent.runtime.RecommendationEngine
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelAgent
import dev.klyves.pleos.gildongi.app.recommendation.GildongiParkedRecommendations
import dev.klyves.pleos.gildongi.app.recommendation.GildongiRecommendationReadiness
import dev.klyves.pleos.gildongi.app.recommendation.GildongiRecommendationRunner
import dev.klyves.pleos.gildongi.app.recommendation.GildongiRecommendations
import dev.klyves.pleos.gildongi.context.engine.TripContextEngine
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.data.model.RecommendationModels
import dev.klyves.pleos.gildongi.data.place.KakaoRecommendationPlaces
import dev.klyves.pleos.gildongi.data.place.tour.TourApi
import dev.klyves.pleos.gildongi.data.place.tour.TourRecommendationPlaces
import dev.klyves.pleos.gildongi.output.navigation.GildongiRecommendationNavigation
import dev.klyves.pleos.gildongi.output.recommendation.GildongiRecommendationOutputController
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationMemory
import dev.klyves.pleos.gildongi.output.speech.RecommendationVoiceReply
import dev.klyves.pleos.kakaonavi.NavigationState
import kotlinx.coroutines.CoroutineScope

/** The only production composition point for concrete recommendation providers and their owners. */
internal fun createGildongiRecommendations(
    context: Context,
    scope: CoroutineScope,
    memory: RecommendationMemory,
    tripState: () -> TripContextEngine.State,
    isParked: () -> Boolean,
    navigation: GildongiRecommendationNavigation,
    speechAllowed: () -> Boolean,
    onRead: (RecommendationCardEntry) -> Unit,
    onVoiceReply: (RecommendationVoiceReply) -> Unit,
    onOutputChanged: () -> Unit,
): GildongiRecommendations {
    val clock = object : GildongiClock {
        override fun now() = TripTime(SystemClock.elapsedRealtime(), System.currentTimeMillis())
    }
    val places =
        TourRecommendationPlaces(
            KakaoRecommendationPlaces(),
            TourApi.create(context.applicationContext),
        )
    val models = object : GildongiRecommendationModelProvider {
        override suspend fun load(): GildongiRecommendationModelSession? =
            RecommendationModels.load(context.applicationContext)
    }
    val engine = RecommendationEngine(places, models, SystemClock::elapsedRealtime)
    val router =
        GildongiJourneyRouter(listOf(GildongiTravelAgent(engine), GildongiCommuteAgent(engine)))
    lateinit var runner: GildongiRecommendationRunner
    val output = GildongiRecommendationOutputController(
        scope, memory, { tripState().snapshot }, isParked, navigation, speechAllowed,
        onRead, onVoiceReply, onOutputChanged,
        { runner.isRunning }, { runner.isCurrent(it.input, it.prepared) }, clock,
    )
    runner = GildongiRecommendationRunner(
        scope,
        tripState,
        {
            val map = navigation.state.value.navigation
            GildongiRecommendationReadiness(
                isParked(),
                map.phase in setOf(NavigationState.Phase.READY, NavigationState.Phase.GUIDING),
                map.mapReady,
            )
        },
        clock,
        memory::nextId,
        router,
        output::showStatus,
        output::accept,
        memory::recentPlaceIds,
    )
    val automatic = GildongiParkedRecommendations(
        clock,
        { revision ->
            runner.start(PlaceRequest.CONTEXTUAL, revision, GildongiRequestSource.AUTOMATIC)
        },
        output::showStatus,
    )
    return GildongiRecommendations(runner, output, automatic)
}
