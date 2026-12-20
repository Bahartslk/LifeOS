package com.lifeos.app.features.travel.data.datasource

import com.lifeos.app.features.travel.domain.model.AccommodationPreference
import com.lifeos.app.features.travel.domain.model.AiTripSummary
import com.lifeos.app.features.travel.domain.model.BudgetSummary
import com.lifeos.app.features.travel.domain.model.DayPeriod
import com.lifeos.app.features.travel.domain.model.ItineraryActivity
import com.lifeos.app.features.travel.domain.model.ItineraryDay
import com.lifeos.app.features.travel.domain.model.PackingCategory
import com.lifeos.app.features.travel.domain.model.PackingItem
import com.lifeos.app.features.travel.domain.model.TransportationType
import com.lifeos.app.features.travel.domain.model.TravelCompanions
import com.lifeos.app.features.travel.domain.model.TravelListData
import com.lifeos.app.features.travel.domain.model.TravelStatistics
import com.lifeos.app.features.travel.domain.model.TravelStyle
import com.lifeos.app.features.travel.domain.model.Trip
import com.lifeos.app.features.travel.domain.model.TripCurrency
import com.lifeos.app.features.travel.domain.model.TripDetail
import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest
import com.lifeos.app.features.travel.domain.model.TripStatus
import kotlinx.datetime.LocalDate

/**
 * Sample data for the Travel screens' `@Preview`s only. It is not bound in
 * Koin and no production code path reads it.
 */
class FakeTravelDataSource {

    private val upcomingTrip = Trip(
        id = "trip-cappadocia",
        destinationCity = "Kapadokya",
        destinationCountry = "Türkiye",
        dateRangeLabel = "12-13 Kasım · 2 Gün",
        status = TripStatus.PLANNED,
        coverImageUrl = null,
        hasAiPlan = true,
        daysUntilStart = 4,
        photoCount = null,
    )

    private val pastTrip = Trip(
        id = "trip-paris",
        destinationCity = "Paris",
        destinationCountry = "Fransa",
        dateRangeLabel = "05-12 Eylül · 8 Gün",
        status = TripStatus.COMPLETED,
        coverImageUrl = null,
        hasAiPlan = false,
        daysUntilStart = null,
        photoCount = null,
    )

    private val summary = AiTripSummary(
        highlightMessage = "İki günde vadileri ve yeraltı şehirlerini sakin bir tempoda gezebilirsin.",
        travelTips = listOf("Rahat yürüyüş ayakkabısı giy.", "Balon turunu önceden araştır."),
    )

    private val itinerary = listOf(
        ItineraryDay(
            dayNumber = 1,
            title = "12 Kasım 2026",
            activities = listOf(
                ItineraryActivity(DayPeriod.MORNING, "Göreme'ye varıp konakladığın yere yerleşebilirsin."),
                ItineraryActivity(DayPeriod.AFTERNOON, "Göreme Açık Hava Müzesi'ni gezebilirsin."),
                ItineraryActivity(DayPeriod.EVENING, "Kasaba merkezinde yürüyüş yapabilirsin."),
            ),
            photoUrls = emptyList(),
            bookingActionLabel = null,
        ),
        ItineraryDay(
            dayNumber = 2,
            title = "13 Kasım 2026",
            activities = listOf(
                ItineraryActivity(DayPeriod.MORNING, "Aşk Vadisi'nde yürüyebilirsin."),
                ItineraryActivity(DayPeriod.AFTERNOON, "Avanos'ta çömlek atölyelerine bakabilirsin."),
                ItineraryActivity(DayPeriod.EVENING, "Dönüş için toparlanabilirsin."),
            ),
            photoUrls = emptyList(),
            bookingActionLabel = null,
        ),
    )

    private val budget = BudgetSummary(
        currency = TripCurrency.TRY,
        total = 20_000,
        accommodation = 8_000,
        transportation = 5_000,
        food = 3_500,
        activities = 2_500,
        miscellaneous = 1_000,
    )

    private val packing = listOf(
        PackingCategory("Belgeler", listOf(PackingItem("0-0", "Kimlik", isChecked = true))),
        PackingCategory(
            "Giyim",
            listOf(
                PackingItem("1-0", "Kalın mont", isChecked = false),
                PackingItem("1-1", "Yürüyüş botu", isChecked = false),
            ),
        ),
    )

    fun getTravelList(): TravelListData = TravelListData(
        upcomingTrips = listOf(upcomingTrip),
        pastTrips = listOf(pastTrip),
        statistics = TravelStatistics(totalTripCount = 2, countriesVisitedCount = 1, upcomingTripCount = 1),
        archivedTripCount = 0,
        archivedYearRangeLabel = "",
    )

    fun getTripDetail(): TripDetail = TripDetail(
        trip = upcomingTrip,
        aiSummary = summary,
        itinerary = itinerary,
        flight = null,
        accommodation = null,
        budget = budget,
        packingCategories = packing,
        documents = emptyList(),
        notes = "",
    )

    fun getTripDraft(): TripDraft = TripDraft(
        request = TripGenerationRequest(
            destinationCity = "Kapadokya",
            destinationCountry = "Türkiye",
            startDate = LocalDate(2026, 11, 12),
            endDate = LocalDate(2026, 11, 13),
            travelStyle = TravelStyle.ADVENTURE,
            budgetAmount = 20_000,
            currency = TripCurrency.TRY,
            companions = TravelCompanions.COUPLE,
            transportation = TransportationType.FLIGHT,
            accommodationPreference = AccommodationPreference.BOUTIQUE,
            additionalNotes = "",
        ),
        summary = summary,
        itinerary = itinerary,
        budget = budget,
        packingCategories = packing,
        remainingPlans = 2,
    )
}
