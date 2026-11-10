package dev.klyves.pleos.gildongi.recommendation.tour

import androidx.annotation.StringRes
import androidx.core.text.HtmlCompat
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.recommendation.PlacePoint
import dev.klyves.pleos.gildongi.recommendation.photos.PlacePhoto
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import org.json.JSONObject

internal enum class TourContentType(val id: String, @param:StringRes val label: Int) {
    ATTRACTION("12", R.string.recommendation_attraction),
    CULTURE("14", R.string.recommendation_culture),
    EVENT("15", R.string.recommendation_event),
    LEISURE("28", R.string.recommendation_leisure),
    LODGING("32", R.string.recommendation_lodging),
}

internal data class TourPlace(
    val contentId: String,
    val type: TourContentType,
    val phone: String?,
    val event: TourEventPeriod?,
    val photo: PlacePhoto?,
)

internal data class TourPlaceDetails(
    val overview: String?,
    val checkIn: String?,
    val checkOut: String?,
)

internal data class TourEventPeriod(
    val start: LocalDate,
    val end: LocalDate,
    val daysUntilStart: Int,
) {
    companion object {
        fun from(row: JSONObject, today: LocalDate, through: LocalDate): TourEventPeriod? {
            val start = row.eventDate("eventstartdate") ?: return null
            val end = row.eventDate("eventenddate") ?: return null
            if (end < start || end < today || start > through) return null
            return TourEventPeriod(
                start,
                end,
                ChronoUnit.DAYS.between(today, start).toInt().coerceAtLeast(0),
            )
        }

        private fun JSONObject.eventDate(field: String): LocalDate? {
            val date = optString(field).takeIf { it.length == 8 } ?: return null
            return try {
                LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE)
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }
}

private val whitespace = Regex("\\s+")

internal fun JSONObject.tourText(field: String, limit: Int): String? {
    val raw = (opt(field) as? String)?.takeIf(String::isNotBlank) ?: return null
    val text = HtmlCompat.fromHtml(raw.take(4_096), HtmlCompat.FROM_HTML_MODE_COMPACT)
        .toString().replace(whitespace, " ").trim()
    if (text.isEmpty()) return null
    return if (text.length <= limit) text else text.take(limit - 1).trimEnd() + "…"
}

internal fun JSONObject.tourPoint(): PlacePoint = PlacePoint(optDouble("mapy"), optDouble("mapx"))

private val contentIdPattern = Regex("[1-9][0-9]{0,15}")

internal fun JSONObject.tourContentId(): String? =
    optString("contentid").takeIf(contentIdPattern::matches)
