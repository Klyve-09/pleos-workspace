package dev.klyves.pleos.gildongi

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.text.LinkAnnotation
import androidx.core.text.HtmlCompat
import dev.klyves.pleos.gildongi.agent.contract.PhotoSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePhoto
import dev.klyves.pleos.gildongi.agent.contract.RecommendationPlace
import dev.klyves.pleos.gildongi.agent.contract.TourPlace
import dev.klyves.pleos.gildongi.ui.contract.GildongiPlaceContent
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

// 테스트 전용 관측 포트: UI에 실제로 반환한 사진 메타데이터를 보관한다. 별도 재조회로 사진을 추정하지 않는다.
internal class RecordingPlaceContent(private val delegate: GildongiPlaceContent) :
    GildongiPlaceContent {
    data class Lookup(val place: RecommendationPlace, val photo: PlacePhoto?)

    private val completed = ConcurrentHashMap<String, Lookup>()

    fun completed(placeId: String): Lookup? = completed[placeId]

    override suspend fun photo(place: RecommendationPlace): PlacePhoto? =
        delegate.photo(place).also { completed[place.id] = Lookup(place, it) }

    override suspend fun details(tour: TourPlace) = delegate.details(tour)
}

// 검증: 렌더러에 전달한 메타데이터와 화면의 공급자·저작자·라이선스 문구 및 두 권리 링크를 정확히 대조한다.
internal fun SemanticsNodeInteraction.assertPhotoCredit(
    context: Context,
    photo: PlacePhoto,
): SemanticsNodeInteraction {
    val author = HtmlCompat.fromHtml(photo.authorHtml, HtmlCompat.FROM_HTML_MODE_LEGACY)
        .toString().trim()
    val credit = if (photo.source == PhotoSource.TOUR_API) {
        R.string.recommendation_photo_tour_credit
    } else {
        R.string.recommendation_photo_credit
    }
    assertTextEquals(
        context.getString(credit, author) + " · " +
            context.getString(R.string.recommendation_photo_source) + " · " + photo.license,
    )
    val text = fetchSemanticsNode().config[SemanticsProperties.Text].single()
    val urls = text.getLinkAnnotations(0, text.length).map { (it.item as? LinkAnnotation.Url)?.url }
    assertEquals(listOf(photo.sourceUrl, photo.licenseUrl), urls)
    assertEquals(photo.source, assertValidPhotoCredit(context))
    return this
}

// 검증: 메타데이터 주입점이 없는 실제 Home에서는 화면 자체의 사진 권리 문구·출처/라이선스 링크를 검사한다.
// 장소 정보의 TourAPI 연결 여부는 판단 근거로 쓰지 않으며, 이 검사는 원격 원본과 같은 사진인지까지 보장하지 않는다.
internal fun SemanticsNodeInteraction.assertValidPhotoCredit(context: Context): PhotoSource {
    val text = fetchSemanticsNode().config[SemanticsProperties.Text].single()
    val links = text.getLinkAnnotations(0, text.length)
    assertEquals("사진 출처와 라이선스 링크가 각각 한 개 필요하다", 2, links.size)
    val sourceLink = links[0]
    val licenseLink = links[1]
    val sourceUrl = requireNotNull(sourceLink.item as? LinkAnnotation.Url).url
    val licenseUrl = requireNotNull(licenseLink.item as? LinkAnnotation.Url).url
    val source = URI(sourceUrl)
    val license = URI(licenseUrl)
    for (url in listOf(source, license)) {
        assertEquals("https", url.scheme)
        assertTrue(
            "권리 링크에 사용자 정보·별도 포트가 없어야 한다",
            url.userInfo == null && url.port in setOf(-1, 443),
        )
    }
    assertEquals(
        context.getString(R.string.recommendation_photo_source),
        text.text.substring(sourceLink.start, sourceLink.end),
    )
    assertEquals(" · ", text.text.substring(sourceLink.end, licenseLink.start))
    assertEquals(text.length, licenseLink.end)
    val prefix = text.text.substring(0, sourceLink.start)
    assertTrue(prefix.endsWith(" · "))
    val credit = prefix.removeSuffix(" · ")
    val licenseLabel = text.text.substring(licenseLink.start, licenseLink.end)
    return when (source.host) {
        "www.data.go.kr" -> {
            assertEquals("/data/15101578/openapi.do", source.path)
            assertEquals("www.kogl.or.kr", license.host)
            assertTrue(licenseLabel in setOf("KOGL 1", "KOGL 3"))
            assertEquals("/info/licenseType${licenseLabel.last()}.do", license.path)
            assertEquals(
                context.getString(R.string.recommendation_photo_tour_credit, "한국관광공사"),
                credit,
            )
            PhotoSource.TOUR_API
        }
        "commons.wikimedia.org" -> {
            assertTrue(source.path.startsWith("/wiki/File:"))
            assertEquals("creativecommons.org", license.host)
            val paths = mapOf(
                "CC BY 4.0" to "/licenses/by/4.0",
                "CC BY-SA 4.0" to "/licenses/by-sa/4.0",
                "CC0" to "/publicdomain/zero/1.0",
            )
            assertTrue("허용된 Wikimedia 라이선스여야 한다", licenseLabel in paths)
            assertEquals(paths[licenseLabel], license.path.trimEnd('/'))
            val marker = "__photo_author__"
            val template = context.getString(R.string.recommendation_photo_credit, marker)
            val before = template.substringBefore(marker)
            val after = template.substringAfter(marker)
            assertTrue(credit.startsWith(before) && credit.endsWith(after))
            assertTrue(credit.removePrefix(before).removeSuffix(after).isNotBlank())
            PhotoSource.WIKIMEDIA
        }
        else -> throw AssertionError("허용되지 않은 사진 권리 출처: ${source.host}")
    }
}
