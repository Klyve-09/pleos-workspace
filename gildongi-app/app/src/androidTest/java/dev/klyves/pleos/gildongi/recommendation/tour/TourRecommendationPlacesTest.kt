package dev.klyves.pleos.gildongi.recommendation.tour

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.klyves.pleos.gildongi.recommendation.JourneyRecommendationPlan
import dev.klyves.pleos.gildongi.recommendation.PlacePoint
import dev.klyves.pleos.gildongi.recommendation.PlaceRequest
import dev.klyves.pleos.gildongi.recommendation.RecommendationEngine
import dev.klyves.pleos.gildongi.recommendation.RecommendationHttp
import dev.klyves.pleos.gildongi.recommendation.RecommendationPlace
import dev.klyves.pleos.gildongi.recommendation.RecommendationPlaces
import dev.klyves.pleos.gildongi.recommendation.RecommendationProviderError
import dev.klyves.pleos.gildongi.recommendation.RoadEstimate
import dev.klyves.pleos.gildongi.recommendation.photos.PlacePhotoProvider
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TourRecommendationPlacesTest {
    private val origin = PlacePoint(35.991, 126.712)
    private val today = LocalDate.of(2026, 11, 10)

    @Test
    fun contextualRequestChecksAllThreeCategoriesBeforeMakingOneSelection() = runBlocking {
        val queried = ConcurrentHashMap.newKeySet<String>()
        val api = api { url ->
            val endpoint = url.pathSegments().last()
            val type = url.queryParameter("contentTypeId")
            queried.add(type ?: endpoint)
            when {
                endpoint == "searchFestival2" -> response(event(1, 35.994, "20261110", "20261114"))
                type == "12" -> response(row(2, "12", 35.992), row(3, "12", 35.9921))
                type == "32" -> response(row(4, "32", 35.993))
                else -> response()
            }
        }
        val routes = mutableListOf<Double>()
        val places = TourRecommendationPlaces(
            KakaoFixture { destination ->
                routes += destination.latitude
                if (destination.latitude ==
                    35.994
                ) {
                    RoadEstimate(900, 160)
                } else {
                    RoadEstimate(400, 60)
                }
            },
            api,
            today = { today },
        )
        var choices = 0
        val engine = RecommendationEngine(
            places,
            choose = { kind, verified ->
                choices++
                assertEquals(PlaceRequest.CONTEXTUAL, kind)
                assertEquals(
                    setOf(PlaceRequest.ATTRACTION, PlaceRequest.EVENT, PlaceRequest.LODGING),
                    verified.map { it.category }.toSet(),
                )
                assertEquals(PlaceRequest.EVENT, verified.first().category)
                assertEquals(
                    listOf("tour:1"),
                    verified.filter {
                        it.matchesContext
                    }.map { it.place.id },
                )
                "p0"
            },
            chooseLookup = { error("The context should be interpreted locally") },
            elapsed = { 1L },
        )
        val plan = JourneyRecommendationPlan.from("축제를 보러 가족과 여행 중")
        val result = engine.recommend(PlaceRequest.CONTEXTUAL, origin, null, plan)
        assertEquals(PlaceRequest.EVENT, result.selected?.category)
        assertEquals("tour:1", result.selected?.place?.providerId)
        assertEquals(listOf(35.994, 35.992, 35.993), routes)
        assertTrue(queried.containsAll(listOf("12", "32", "searchFestival2")))
        assertEquals(1, choices)
    }

    @Test
    fun aTourCategoryFailureLeavesTheOtherContextualCandidatesAvailable() = runBlocking {
        val api = api { url ->
            when {
                url.pathSegments().last() == "searchFestival2" -> response(code = "22")
                url.queryParameter("contentTypeId") == "32" -> response(row(7, "32", 35.993))
                else -> response()
            }
        }
        val places = TourRecommendationPlaces(KakaoFixture { RoadEstimate(600, 80) }, api)
        val engine = RecommendationEngine(
            places,
            choose = { _, verified ->
                assertEquals(PlaceRequest.LODGING, verified.single().category)
                "p0"
            },
            chooseLookup = { null },
            elapsed = { 1L },
        )
        val plan = JourneyRecommendationPlan.from("여행 중")
        val result = engine.recommend(PlaceRequest.CONTEXTUAL, origin, null, plan)
        assertEquals("tour:7", result.selected?.place?.providerId)
    }

    @Test
    fun onlyNearbyEventsInTheDateWindowReachRouteVerificationAndSelection() = runBlocking {
        val active = event(1, 35.994, "20261101", "20261112")
        val upcoming = event(2, 35.992, "20261114", "20261114")
        val api = api { url ->
            when (url.pathSegments().last()) {
                "locationBasedList2" -> response(
                    row(20, "12", origin.latitude).put("lDongRegnCd", "52")
                        .put("lDongSignguCd", "130"),
                )
                "searchFestival2" -> {
                    assertEquals("20261110", url.queryParameter("eventStartDate"))
                    assertEquals("20261117", url.queryParameter("eventEndDate"))
                    assertEquals("130", url.queryParameter("lDongSignguCd"))
                    response(
                        upcoming,
                        event(3, 35.993, "20261101", "20261109"),
                        event(4, 35.993, "20261118", "20261120"),
                        event(5, 36.0, "20261100", "20261115"),
                        event(6, 36.1, "20261110", "20261115"),
                        active,
                    )
                }
                else -> error("Unexpected TourAPI operation")
            }
        }
        val routes = mutableListOf<Double>()
        val places = TourRecommendationPlaces(
            KakaoFixture { destination ->
                routes += destination.latitude
                if (destination.latitude ==
                    35.994
                ) {
                    RoadEstimate(800, 120)
                } else {
                    RoadEstimate(400, 60)
                }
            },
            api,
            today = { today },
        )
        val engine = RecommendationEngine(
            places,
            choose = { kind, verified ->
                assertEquals(PlaceRequest.EVENT, kind)
                assertEquals(listOf("tour:1", "tour:2"), verified.map { it.place.id })
                "p0"
            },
            chooseLookup = { null },
            elapsed = { 1L },
        )
        val selected = requireNotNull(engine.recommend(PlaceRequest.EVENT, origin, null).selected)
        assertEquals("tour:1", selected.place.providerId)
        assertEquals(listOf(35.994, 35.992), routes)
        assertEquals(0, selected.place.tour?.event?.daysUntilStart)
    }

    @Test
    fun lodgingCarriesTheMatchedDetailsAndPhotoWithoutAnotherKeywordSearch() = runBlocking {
        val api = api { url ->
            when (url.pathSegments().last()) {
                "locationBasedList2" -> {
                    assertEquals("32", url.queryParameter("contentTypeId"))
                    response(
                        row(1, "32", 35.992).put("cpyrhtDivCd", "Type3")
                            .put("firstimage", "http://tong.visitkorea.or.kr/lodging.jpg"),
                        row(2, "12", 35.992),
                    )
                }
                "detailCommon2" -> response(
                    row(1, "32", 35.992).put("overview", "A <b>guest house</b>."),
                )
                "detailIntro2" -> {
                    assertEquals("1", url.queryParameter("contentId"))
                    response(
                        row(
                            1,
                            "32",
                            35.992,
                        ).put("checkintime", "15:00").put("checkouttime", "11:00"),
                    )
                }
                else -> error("Unexpected TourAPI operation")
            }
        }
        val place = TourRecommendationPlaces(
            KakaoFixture(),
            api,
        ).search(PlaceRequest.LODGING, origin)
            .single()
        val details = requireNotNull(api.details(requireNotNull(place.tour)))
        assertEquals("A guest house.", details.overview)
        assertEquals("15:00", details.checkIn)
        assertEquals("11:00", details.checkOut)
        val photo = requireNotNull(PlacePhotoProvider(tour = api).find(place))
        assertEquals(place.id, photo.placeKey)
        assertEquals("https://tong.visitkorea.or.kr/lodging.jpg", photo.url)
    }

    @Test
    fun attractionKeepsTheKakaoApproachAndWorksWithMissingTourCredentials() = runBlocking {
        val guide = PlacePoint(35.9911, 126.7121)
        val local = RecommendationPlace("kakao:1", "장소 1", "군산시 해망로 1", origin, guide, "kakao:1")
        val kakao = KakaoFixture(local = listOf(local))
        val api = api { url ->
            if (url.queryParameter("contentTypeId") == "12") {
                response(row(1, "12", origin.latitude))
            } else {
                response(code = "22")
            }
        }
        val linked = TourRecommendationPlaces(kakao, api).search(PlaceRequest.ATTRACTION, origin)
            .single()
        assertEquals(local.providerId, linked.providerId)
        assertEquals(guide, linked.approach)
        assertEquals("1", linked.tour?.contentId)
        val noKey = TourRecommendationPlaces(kakao, TourApi())
        assertEquals(listOf(local), noKey.search(PlaceRequest.ATTRACTION, origin))
        val failure = try {
            noKey.search(PlaceRequest.EVENT, origin)
            null
        } catch (error: RecommendationProviderError) {
            error
        }
        assertEquals(401, failure?.code)
    }

    private class KakaoFixture(
        private val local: List<RecommendationPlace> = emptyList(),
        private val drive: (PlacePoint) -> RoadEstimate? = { null },
    ) : RecommendationPlaces {
        override suspend fun search(kind: PlaceRequest, center: PlacePoint) = local

        override suspend fun route(origin: PlacePoint, destination: PlacePoint, via: PlacePoint?) =
            drive(destination)
    }

    private fun event(id: Int, latitude: Double, start: String, end: String) =
        row(id, "15", latitude).put("eventstartdate", start).put("eventenddate", end)

    private fun row(id: Int, type: String, latitude: Double) = JSONObject()
        .put("contentid", id.toString()).put("contenttypeid", type).put("title", "장소 $id")
        .put("addr1", "군산시 해망로 $id").put("mapx", origin.longitude).put("mapy", latitude)

    private fun response(vararg items: JSONObject, code: String = "0000") = JSONObject().put(
        "response",
        JSONObject().put("header", JSONObject().put("resultCode", code))
            .put(
                "body",
                JSONObject().put("items", JSONObject().put("item", JSONArray(items.toList()))),
            ),
    ).toString()

    private fun api(reply: (HttpUrl) -> String): TourApi {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertTrue(request.url().isHttps)
            assertEquals("apis.data.go.kr", request.url().host())
            assertEquals("fake-key", request.url().queryParameter("serviceKey"))
            assertNull(request.header("Authorization"))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK")
                .body(ResponseBody.create(MediaType.get("application/json"), reply(request.url())))
                .build()
        }.build()
        return TourApi(RecommendationHttp(client)) { "fake-key" }
    }
}
