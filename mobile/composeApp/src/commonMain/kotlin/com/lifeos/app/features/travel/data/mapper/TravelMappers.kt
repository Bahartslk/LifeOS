package com.lifeos.app.features.travel.data.mapper

import com.lifeos.app.core.date.AppDateFormatter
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
fun TripDto.toDomain(today: LocalDate): Trip {
    val start = LocalDate.parse(startDate)
    val end = LocalDate.parse(endDate)
    val currentStatus = TripStatus.valueOf(status).on(today, start, end)
    val daysUntilStart = today.daysUntil(start)
    return Trip(
        id = id,
        destinationCity = destination,
        destinationCountry = country,
        dateRangeLabel = formatDateRangeLabel(start, end),
        status = currentStatus,
        coverImageUrl = coverImageUrl,
        hasAiPlan = aiPlan != null,
        daysUntilStart = daysUntilStart.takeIf { it >= 0 && currentStatus.isCurrent },
        photoCount = null,
        travelStyle = TravelStyle.valueOf(category),
    )
}

/**
 * The trip's status on [today]. The backend never moves a trip on by itself
 * (every trip stays `PLANNED` unless it is updated), so a trip whose dates
 * have passed reads as completed and one that has started as ongoing. What
 * the user decided (cancelled, completed) always stays.
 */
private fun TripStatus.on(today: LocalDate, start: LocalDate, end: LocalDate): TripStatus = when {
    !isCurrent -> this
    end < today -> TripStatus.COMPLETED
    start <= today -> TripStatus.ONGOING
    else -> this
}

/** Not over yet: neither completed nor cancelled. */
private val TripStatus.isCurrent: Boolean get() = this == TripStatus.PLANNED || this == TripStatus.ONGOING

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
 * Giriş", since the backend has no such field. `photoUrls` is always empty:
 * no backend support.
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
fun TripDto.toTripDetail(itineraryItems: List<ItineraryItemDto>, today: LocalDate): TripDetail = TripDetail(
    trip = toDomain(today),
    title = title,
    startDate = LocalDate.parse(startDate),
    endDate = LocalDate.parse(endDate),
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
    linkedTaskIds = itineraryItems.mapNotNull { it.taskId }.distinct(),
)

/**
 * [TravelDashboardDto] + the separately-fetched cancelled trips ->
 * [TravelListData]. The trips are grouped by their status on [today]
 * ([TripStatus.on]), not by the backend's stored buckets: one that is over
 * or cancelled goes to [TravelListData.pastTrips] (latest first), the rest,
 * the ongoing one included, to [TravelListData.upcomingTrips].
 * [TravelStatistics.countriesVisitedCount] counts the distinct countries of
 * trips that are over and weren't cancelled.
 */
fun TravelDashboardDto.toTravelListData(cancelledTrips: List<TripDto>, today: LocalDate): TravelListData {
    val allDtos = upcomingTrips + activeTrips + completedTrips + cancelledTrips
    val (upcoming, past) = allDtos.map { it to it.toDomain(today) }.partition { (_, trip) -> trip.status.isCurrent }
    return TravelListData(
        upcomingTrips = upcoming.sortedBy { (dto, _) -> dto.startDate }.map { (_, trip) -> trip },
        pastTrips = past.sortedByDescending { (dto, _) -> dto.endDate }.map { (_, trip) -> trip },
        statistics = TravelStatistics(
            totalTripCount = tripCount,
            countriesVisitedCount = allDtos
                .filter { it.status != TripStatus.CANCELLED.name && LocalDate.parse(it.endDate) < today }
                .map { it.country.trim().lowercase() }
                .distinct()
                .size,
            upcomingTripCount = upcoming.count { (_, trip) -> trip.status == TripStatus.PLANNED },
        ),
    )
}
