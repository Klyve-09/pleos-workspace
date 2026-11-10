package dev.klyves.pleos.gildongi.recommendation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JourneyRecommendationPlanTest {
    @Test
    fun overnightTravelPrefersLodgingAndAlsoLooksForAttractionsAndEvents() {
        val plan = JourneyRecommendationPlan.from("가족과 군산으로 1박 2일 여행 중")
        assertEquals(
            listOf(PlaceRequest.LODGING, PlaceRequest.ATTRACTION, PlaceRequest.EVENT),
            plan.categories,
        )
        assertEquals(setOf(PlaceRequest.LODGING), plan.preferred)
    }

    @Test
    fun dayTripPrefersTheRequestedEventAndSkipsLodging() {
        val plan = JourneyRecommendationPlan.from("서울로 당일치기, 숙소 없이 공연을 보러 가는 중")
        assertEquals(listOf(PlaceRequest.EVENT, PlaceRequest.ATTRACTION), plan.categories)
        assertEquals(setOf(PlaceRequest.EVENT), plan.preferred)
    }

    @Test
    fun commuteUsesDestinationCategoriesUnlessTravelIsExpressed() {
        val commute = JourneyRecommendationPlan.from("안양으로 출근 중")
        assertTrue(commute.commute)
        assertEquals(listOf(PlaceRequest.PARKING, PlaceRequest.CONVENIENCE), commute.categories)
        val trip = JourneyRecommendationPlan.from("퇴근하고 군산으로 여행 중")
        assertFalse(trip.commute)
        assertEquals(setOf(PlaceRequest.ATTRACTION, PlaceRequest.EVENT), trip.preferred)
    }
}
