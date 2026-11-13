package dev.klyves.pleos.gildongi.data.place.tour

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.klyves.pleos.gildongi.agent.contract.GildongiAgentInput
import dev.klyves.pleos.gildongi.agent.contract.GildongiJourneySession
import dev.klyves.pleos.gildongi.agent.contract.GildongiLookupRequest
import dev.klyves.pleos.gildongi.agent.contract.GildongiModelChoice
import dev.klyves.pleos.gildongi.agent.contract.GildongiPlaceQuery
import dev.klyves.pleos.gildongi.agent.contract.GildongiPreparedRecommendation
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationModelProvider
import dev.klyves.pleos.gildongi.agent.contract.GildongiRecommendationModelSession
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.GildongiRouteQuery
import dev.klyves.pleos.gildongi.agent.contract.GildongiSelectionRequest
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlaces
import dev.klyves.pleos.gildongi.agent.contract.RecommendationProviderError
import dev.klyves.pleos.gildongi.agent.contract.RoadEstimate
import dev.klyves.pleos.gildongi.agent.runtime.RecommendationEngine
import dev.klyves.pleos.gildongi.agent.travel.GildongiTravelPolicy
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.model.TripJourney
import dev.klyves.pleos.gildongi.context.model.TripSnapshot
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.data.network.RecommendationHttp
import dev.klyves.pleos.gildongi.data.photo.PlacePhotoProvider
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

// 범위: 실제 TourAPI 파싱·Travel 정책·공통 추천 엔진을 조합한다.
// HTTP·Kakao 조회/경로·모델 선택은 고정 응답이므로 실서비스 품질·접근 가능성을 보장하지 않는다.
@RunWith(AndroidJUnit4::class)
class TourRecommendationPlacesTest {
    private val origin = PlacePoint(35.991, 126.712)
    private val today = LocalDate.of(2026, 11, 10)

    // 검증: 관광명소·행사·숙박을 함께 조회해 총 세 후보의 경로를 평가하고, 행사 선호를 반영한 후보 목록에서 모델 선택을 한 번 수행한다.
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
            modelProvider = models { selection ->
                val kind = selection.kind
                val verified = selection.options
                choices++
                assertEquals(PlaceRequest.CONTEXTUAL, kind)
                assertEquals(
                    setOf(PlaceRequest.ATTRACTION, PlaceRequest.EVENT, PlaceRequest.LODGING),
                    verified.map { PlaceRequest.valueOf(requireNotNull(it.category)) }.toSet(),
                )
                assertEquals(
                    PlaceRequest.EVENT,
                    PlaceRequest.valueOf(requireNotNull(verified.first().category)),
                )
                assertEquals(
                    listOf("p0"),
                    verified.filter {
                        it.matchesContext == true
                    }.map { it.id },
                )
                "p0"
            },

            elapsed = { 1L },
        )
        val plan = GildongiTravelPolicy.plan("축제를 보러 가족과 여행 중")
        val result = engine.execute(
            input(PlaceRequest.CONTEXTUAL),
            GildongiPreparedRecommendation(origin, null, GildongiTravelPolicy, plan),
        )
        assertEquals(PlaceRequest.EVENT, result.selected?.category)
        assertEquals("tour:1", result.selected?.place?.providerId)
        assertEquals(listOf(35.994, 35.992, 35.993), routes)
        assertTrue(queried.containsAll(listOf("12", "32", "searchFestival2")))
        assertEquals(1, choices)
    }

    // 검증: 행사 API가 오류를 반환해도 성공한 숙박 후보를 남겨 공통 엔진이 선택할 수 있다.
    // 범위: 응답 코드 22를 즉시 반환한다. 실제 통신 지연·시간 초과·전체 유형 실패는 재현하지 않는다.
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
            modelProvider = models { selection ->
                val verified = selection.options
                assertEquals(
                    PlaceRequest.LODGING,
                    PlaceRequest.valueOf(requireNotNull(verified.single().category)),
                )
                "p0"
            },

            elapsed = { 1L },
        )
        val plan = GildongiTravelPolicy.plan("여행 중")
        val result = engine.execute(
            input(PlaceRequest.CONTEXTUAL),
            GildongiPreparedRecommendation(origin, null, GildongiTravelPolicy, plan),
        )
        assertEquals("tour:7", result.selected?.place?.providerId)
    }

    // 검증: 고정 날짜 2026-11-10부터 7일 뒤까지 겹치는 가까운 행사만 경로 검증·선택으로 전달하고, 종료/범위 밖/잘못된 날짜/먼 장소는 제외한다.
    // 범위: 주입한 날짜의 요청 인자를 검사한다. 한국 시각 자정 전환이나 기본 시스템 시계는 확인하지 않는다.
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
            modelProvider = models { selection ->
                val kind = selection.kind
                val verified = selection.options
                assertEquals(PlaceRequest.EVENT, kind)
                assertEquals(listOf("p0", "p1"), verified.map { it.id })
                "p0"
            },

            elapsed = { 1L },
        )
        val selected =
            requireNotNull(
                engine.execute(
                    input(PlaceRequest.EVENT),
                    GildongiPreparedRecommendation(origin, null, GildongiTravelPolicy),
                ).selected,
            )
        assertEquals("tour:1", selected.place.providerId)
        assertEquals(listOf(35.994, 35.992), routes)
        assertEquals(0, selected.place.tour?.event?.daysUntilStart)
    }

    // 검증: 숙박 콘텐츠의 설명·입퇴실 시각을 읽고, 이미 연결된 대표 사진을 추가 키워드 조회 없이 HTTPS URL로 반환한다.
    // 범위: 사진 URL·메타데이터까지만 확인하며 이미지 다운로드·표시와 실제 숙박 이용 가능성은 확인하지 않는다.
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
        ).search(GildongiTravelPolicy.query(PlaceRequest.LODGING, origin))
            .single()
        val details = requireNotNull(api.details(requireNotNull(place.tour)))
        assertEquals("A guest house.", details.overview)
        assertEquals("15:00", details.checkIn)
        assertEquals("11:00", details.checkOut)
        val photo = requireNotNull(PlacePhotoProvider(tour = api).find(place))
        assertEquals(place.id, photo.placeKey)
        assertEquals("https://tong.visitkorea.or.kr/lodging.jpg", photo.url)
    }

    // 검증: 같은 장소의 TourAPI 정보를 결합할 때 Kakao ID·접근 좌표를 유지하고, TourAPI 키가 없으면 관광명소는 Kakao 후보를 쓰되 행사는 401로
    // 실패한다.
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
        val linked = TourRecommendationPlaces(
            kakao,
            api,
        ).search(GildongiTravelPolicy.query(PlaceRequest.ATTRACTION, origin))
            .single()
        assertEquals(local.providerId, linked.providerId)
        assertEquals(guide, linked.approach)
        assertEquals("1", linked.tour?.contentId)
        val noKey = TourRecommendationPlaces(kakao, TourApi())
        assertEquals(
            listOf(local),
            noKey.search(GildongiTravelPolicy.query(PlaceRequest.ATTRACTION, origin)),
        )
        val failure = try {
            noKey.search(GildongiTravelPolicy.query(PlaceRequest.EVENT, origin))
            null
        } catch (error: RecommendationProviderError) {
            error
        }
        assertEquals(401, failure?.code)
    }

    // 범위: 경로 질의의 목적지에 고정 거리/시간을 반환한다. Kakao 접근 좌표 탐색·도로 응답 파싱은 우회한다.
    private class KakaoFixture(
        private val local: List<RecommendationPlace> = emptyList(),
        private val drive: (PlacePoint) -> RoadEstimate? = { null },
    ) : RecommendationPlaces {
        override suspend fun search(query: GildongiPlaceQuery) = local

        override suspend fun route(query: GildongiRouteQuery) = drive(query.destination)
    }

    // 범위: 활성 여정만 만든 뒤 준비 완료 입력을 엔진에 직접 전달하므로 Agent의 정차·위치 준비 검사는 우회한다.
    private fun input(kind: PlaceRequest) = GildongiAgentInput(
        1,
        GildongiJourneySession("fixture", 1, 1, null),
        GildongiRequestSource.SCREEN,
        kind,
        TripSnapshot(
            TripJourney(JourneyEntryPhase.ACTIVE, "fixture", JourneyContext("여행 중", 1), 1, null),
        ),
        TripTime(1, 1),
    )

    // 범위: 선택 ID와 확신도 1.0을 직접 반환한다. Jev 통신 실패·낮은 확신도·판단 보류는 재현하지 않는다.
    private fun models(choose: (GildongiSelectionRequest) -> String?) =
        object : GildongiRecommendationModelProvider {
            override suspend fun load() = object : GildongiRecommendationModelSession {
                override val hasClaude = false
                override suspend fun select(request: GildongiSelectionRequest) =
                    choose(request)?.let { GildongiModelChoice(it, 1.0) }
                override suspend fun selectLookup(request: GildongiLookupRequest): PlaceRequest? =
                    error("No lookup model is expected")
            }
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
