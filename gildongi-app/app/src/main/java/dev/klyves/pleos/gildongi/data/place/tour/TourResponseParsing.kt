package dev.klyves.pleos.gildongi.data.place.tour

import androidx.core.text.HtmlCompat
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.TourEventPeriod
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import org.json.JSONObject

internal fun tourEventPeriod(
    row: JSONObject,
    today: LocalDate,
    through: LocalDate,
): TourEventPeriod? {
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
