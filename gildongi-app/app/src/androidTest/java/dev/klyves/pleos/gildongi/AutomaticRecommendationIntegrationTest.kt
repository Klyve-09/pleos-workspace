package dev.klyves.pleos.gildongi

import android.content.Intent
import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.gildongi.agent.contract.RecommendationStatus
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationOutput
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Optional live test: stationary Ilsan GPS, P/0 publisher, map/model keys and permissions required.
// Sends only the journey + guidance Intent; never sends a recommendation command.
@RunWith(AndroidJUnit4::class)
class AutomaticRecommendationIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun commuteShowsAndRefreshesACardWithoutARecommendationCommand() {
        assumeTrue(
            InstrumentationRegistry.getArguments().getString("verifyParkedAuto") == "true",
        )
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "${context.packageName}.OPEN_JOURNEY_CONTEXT"
            putExtra("situationText", "서울역까지 출근중")
            putExtra("destinationName", "서울역")
        }
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            lateinit var output: StateFlow<RecommendationOutput>
            scenario.onActivity { output = it.recommendationOutput }
            compose.waitUntil(30_000) {
                output.value.status == RecommendationStatus.SELECTED &&
                    output.value.current?.card is RecommendationCard.Place
            }
            val first = output.value.current!!
            Log.i("GildongiParkedAutoTest", "firstCard=${first.id}")
            compose.onNodeWithTag("recommendation-panel").assertIsDisplayed()
            compose.waitUntil(90_000) {
                val current = output.value.current
                current != null && current.id != first.id &&
                    output.value.status == RecommendationStatus.SELECTED
            }
            val refreshed = output.value.current!!
            assertTrue(refreshed.card is RecommendationCard.Place)
            assertEquals(first.session, refreshed.session)
            assertTrue(refreshed.expiresAt > first.expiresAt)
            compose.onNodeWithTag("recommendation-panel").assertIsDisplayed()
            Log.i("GildongiParkedAutoTest", "refreshedCard=${refreshed.id}")
        }
    }
}
