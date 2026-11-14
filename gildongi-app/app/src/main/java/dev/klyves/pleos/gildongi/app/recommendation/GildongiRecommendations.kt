package dev.klyves.pleos.gildongi.app.recommendation

import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.input.command.RecommendationStart
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.output.recommendation.GildongiRecommendationOutputController
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationAction
import dev.klyves.pleos.gildongi.ui.contract.GildongiRecommendationUi

/** Application glue: request execution and output state each have a single, separate owner. */
internal class GildongiRecommendations(
    private val runner: GildongiRecommendationRunner,
    private val output: GildongiRecommendationOutputController,
    private val automatic: GildongiParkedRecommendations? = null,
) : GildongiRecommendationUi {
    override val state get() = output.state

    override fun search(kind: PlaceRequest, expectedRevision: Long) {
        runner.start(
            kind,
            expectedRevision,
            GildongiRequestSource.SCREEN,
        ).feedback?.let(output::showStatus)
    }

    fun startSearch(
        kind: PlaceRequest,
        expectedRevision: Long,
        source: GildongiRequestSource,
    ): RecommendationStart = runner.start(kind, expectedRevision, source)

    override fun showSummary(expectedRevision: Long) = output.showSummary(expectedRevision)
    override fun showChecklist(expectedRevision: Long) = output.showChecklist(expectedRevision)
    override fun act(action: RecommendationAction, id: Long, revision: Long) =
        output.act(action, id, revision)
    override fun dismissConfirmation(id: Long) = output.dismissConfirmation(id)
    override fun confirmDestination(id: Long) = output.confirmDestination(id)
    fun onPresentation(value: VehiclePresentation) {
        runner.onTripUpdated()
        output.onPresentation(value)
    }

    fun onTripUpdated(snapshot: TripSnapshot) {
        runner.onTripUpdated(snapshot)
        output.onTripUpdated(snapshot)
    }

    fun canContinueSpeech(id: Long): Boolean = output.canContinueSpeech(id)

    fun updateAutomatic(snapshot: TripSnapshot, allowed: Boolean) {
        if (!allowed && runner.cancelAutomatic()) automatic?.pause(retry = true)
        automatic?.update(snapshot, allowed, state.value)
    }

    fun pauseAutomatic() {
        val cancelled = runner.cancelAutomatic()
        automatic?.pause(retry = cancelled)
    }

    fun clear(keepForRecreation: Boolean = false) {
        runner.clear()
        output.clear(keepForRecreation)
    }
}
