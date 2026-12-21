package com.lifeos.app.features.travel.domain.model

import kotlinx.datetime.LocalDate

/**
 * Partial-update input for [com.lifeos.app.features.travel.domain.repository.TravelRepository.updateTrip],
 * sent by the Edit Trip form. Every field is `null` = "leave unchanged",
 * matching the backend's own PATCH semantics.
 *
 * Deliberately its own type rather than reusing [Trip]: [Trip] has no
 * `title`/`description`/real dates at all (it only ever carries a
 * pre-formatted [Trip.dateRangeLabel]) — a real update request needs real,
 * unambiguous values to send over the wire, not a display string to
 * reverse-parse.
 */
data class UpdateTripRequest(
    val title: String? = null,
    val description: String? = null,
    val destination: String? = null,
    val country: String? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val coverImageUrl: String? = null,
    val status: TripStatus? = null,
    /** The user agreed to lose the program days that don't fit the new dates; without it such an update is refused. */
    val removeItineraryOutsideDates: Boolean = false,
)
