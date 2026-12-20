package com.lifeos.app.features.travel.data.mapper

import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.core.date.AppToday
import com.lifeos.app.features.travel.data.dto.ItineraryItemDto
import com.lifeos.app.features.travel.data.dto.TravelDashboardDto
import com.lifeos.app.features.travel.data.dto.TripDto
import com.lifeos.app.features.travel.domain.model.AccommodationInfo
import com.lifeos.app.features.travel.domain.model.AiTripSummary
import com.lifeos.app.features.travel.domain.model.DayPeriod
import com.lifeos.app.features.travel.domain.model.ItineraryActivity
import com.lifeos.app.features.travel.domain.model.ItineraryDay
import com.lifeos.app.features.travel.domain.model.TravelListData
import com.lifeos.app.features.travel.domain.model.TravelStatistics
import com.lifeos.app.features.travel.domain.model.TravelStyle
import com.lifeos.app.features.travel.domain.model.Trip
import com.lifeos.app.features.travel.domain.model.TripDetail
import com.lifeos.app.features.travel.domain.model.TripStatus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * Data-layer DTO <-> domain-model mapping for saved trips (a generated plan's
 * mapping is in `TripPlanMappers.kt`), per docs/12-project-architecture.md#repository-pattern.
 * Anything the backend doesn't have maps to `null` or an empty list, never to
 * made-up content.
 */
fun TripDto.toDomain(): Trip {
    val start = LocalDate.parse(startDate)
    val end = LocalDate.parse(endDate)
    val statusEnum = TripStatus.valueOf(status)
    val daysUntilStart = AppToday.date.daysUntil(start)
    return Trip(
        id = id,
        destinationCity = destination,
        destinationCountry = country,
        dateRangeLabel = formatDateRangeLabel(start, end),
        status = statusEnum,
        coverImageUrl = coverImageUrl,
        hasAiPlan = aiPlan != null,
        daysUntilStart = if (statusEnum == TripStatus.PLANNED && daysUntilStart >= 0) daysUntilStart else null,
        photoCount = null,
        travelStyle = TravelStyle.valueOf(category),
    )
}

/** "12-18 Ekim · 7 Gün" for a same-month range, widening to include the month/year on each side once they differ — see [AppDateFormatter]'s existing label primitives, reused rather than duplicated. */
private fun formatDateRangeLabel(start: LocalDate, end: LocalDate): String {
    val dayCount = start.daysUntil(end) + 1
    val range = when {
        start == end -> AppDateFormatter.toShortLabel(start)
        start.year != end.year -> "${AppDateFormatter.toFullLabel(start)} - ${AppDateFormatter.toFullLabel(end)}"
        start.monthNumber != end.monthNumber -> "${AppDateFormatter.toShortLabel(start)} - ${AppDateFormatter.toShortLabel(end)}"
        else -> "${start.dayOfMonth}-${AppDateFormatter.toShortLabel(end)}"
    }
    return "$range · $dayCount Gün"
}

/**
 * Groups the trip's flat itinerary items by real date into [ItineraryDay]s,
 * ordered chronologically; [ItineraryActivity.period] is the item's own
 * `dayPeriod` (an AI plan's suggestions have one), otherwise derived from
 * its real `startTime` (a null start time defaults to
 * [DayPeriod.MORNING], matching an all-day item having no more specific
 * placement). [ItineraryDay.title] is the real formatted date — never an
 * invented narrative title like the old fake data's "Varış ve Mağara Otele
 * Giriş", since the backend has no such field. `photoUrls` is always empty
 * and `bookingActionLabel` always `null` — no backend support for either.
 */
fun List<ItineraryItemDto>.toItineraryDays(): List<ItineraryDay> = this
    .groupBy { it.date }
    .toSortedMap()
    .values
    .mapIndexed { index, items ->
        ItineraryDay(
            dayNumber = index + 1,
            title = AppDateFormatter.toFullLabel(LocalDate.parse(items.first().date)),
            activities = items.sortedBy { it.orderIndex }.map { item ->
                ItineraryActivity(
                    period = item.dayPeriod?.let(DayPeriod::valueOf) ?: periodFor(item.startTime),
                    description = item.description?.let { "${item.title} — $it" } ?: item.title,
                )
            },
            photoUrls = emptyList(),
            bookingActionLabel = null,
        )
    }

private fun periodFor(startTime: String?): DayPeriod {
    val hour = startTime?.substringBefore(":")?.toIntOrNull() ?: return DayPeriod.MORNING
    return when {
        hour < 12 -> DayPeriod.MORNING
        hour < 18 -> DayPeriod.AFTERNOON
        else -> DayPeriod.EVENING
    }
}

/**
 * Combines the trip and its itinerary into the full [TripDetail]. The
 * accommodation is the first `ACCOMMODATION` itinerary item, if the user has
 * one. Summary, budget and packing list come from the saved AI plan.
 */
fun TripDto.toTripDetail(itineraryItems: List<ItineraryItemDto>): TripDetail = TripDetail(
    trip = toDomain(),
    aiSummary = aiPlan?.let { AiTripSummary(highlightMessage = it.summary, travelTips = it.tips) },
    itinerary = itineraryItems.toItineraryDays(),
    flight = null,
    accommodation = itineraryItems.firstOrNull { it.type == "ACCOMMODATION" }?.let {
        AccommodationInfo(
            hotelName = it.title,
            address = it.location.orEmpty(),
            checkInLabel = it.startTime.orEmpty(),
            checkOutLabel = it.endTime.orEmpty(),
        )
    },
    budget = aiPlan?.budget?.toDomainOrNull(),
    packingCategories = aiPlan?.packing.orEmpty().toPackingCategories(),
    documents = emptyList(),
    notes = "",
)

/**
 * [TravelDashboardDto] + the separately-fetched cancelled trips ->
 * [TravelListData]. `PLANNED`/`ONGOING` bucket into [TravelListData.upcomingTrips],
 * `COMPLETED`/`CANCELLED` into [TravelListData.pastTrips] — mobile's model
 * only has two buckets, so a currently-in-progress trip reads as "upcoming"
 * (not yet finished) rather than "past". [TravelStatistics.countriesVisitedCount]
 * counts the distinct countries of trips that are over and weren't cancelled;
 * [TravelListData.archivedTripCount]/[TravelListData.archivedYearRangeLabel]
 * are `0`/`""` — no backend "archived" concept exists, and the only screen
 * that reads them already shows a "coming soon" message when tapped.
 */
fun TravelDashboardDto.toTravelListData(cancelledTrips: List<TripDto>): TravelListData {
    val allDtos = upcomingTrips + activeTrips + completedTrips + cancelledTrips
    val upcoming = (upcomingTrips + activeTrips).map { it.toDomain() }
    val past = (completedTrips + cancelledTrips).map { it.toDomain() }
    return TravelListData(
        upcomingTrips = upcoming,
        pastTrips = past,
        statistics = TravelStatistics(
            totalTripCount = tripCount,
            countriesVisitedCount = allDtos
                .filter { it.status != TripStatus.CANCELLED.name && LocalDate.parse(it.endDate) < AppToday.date }
                .map { it.country.trim().lowercase() }
                .distinct()
                .size,
            upcomingTripCount = upcoming.size,
        ),
        archivedTripCount = 0,
        archivedYearRangeLabel = "",
    )
}
