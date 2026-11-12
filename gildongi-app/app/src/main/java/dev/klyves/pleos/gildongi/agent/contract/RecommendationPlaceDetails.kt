package dev.klyves.pleos.gildongi.agent.contract

import java.time.LocalDate

internal enum class TourContentType(val id: String) {
    ATTRACTION("12"),
    CULTURE("14"),
    EVENT("15"),
    LEISURE("28"),
    LODGING("32"),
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
)

internal enum class PhotoSource { WIKIMEDIA, TOUR_API }

internal data class PlacePhoto(
    val placeKey: String,
    val id: String,
    val url: String,
    val sourceUrl: String,
    val authorHtml: String,
    val license: String,
    val licenseUrl: String,
    val source: PhotoSource = PhotoSource.WIKIMEDIA,
)
