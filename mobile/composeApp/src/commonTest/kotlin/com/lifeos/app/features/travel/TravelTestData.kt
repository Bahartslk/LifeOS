package com.lifeos.app.features.travel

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
import com.lifeos.app.features.travel.domain.model.TravelStyle
import com.lifeos.app.features.travel.domain.model.TripCurrency
import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest
import kotlinx.datetime.LocalDate

internal val testRequest = TripGenerationRequest(
    destinationCity = "Kyoto",
    destinationCountry = "Japonya",
    startDate = LocalDate(2027, 2, 28),
    endDate = LocalDate(2027, 3, 1),
    travelStyle = TravelStyle.ADVENTURE,
    budgetAmount = 60_000,
    currency = TripCurrency.EUR,
    companions = TravelCompanions.COUPLE,
    transportation = TransportationType.TRAIN,
    accommodationPreference = AccommodationPreference.BOUTIQUE,
    additionalNotes = "Az yürüyelim.",
)

private fun testDay(number: Int, title: String) = ItineraryDay(
    dayNumber = number,
    title = title,
    activities = listOf(
        ItineraryActivity(DayPeriod.MORNING, "Sabah $number"),
        ItineraryActivity(DayPeriod.AFTERNOON, "Öğle $number"),
        ItineraryActivity(DayPeriod.EVENING, "Akşam $number"),
    ),
    photoUrls = emptyList(),
    bookingActionLabel = null,
)

internal val testDraft = TripDraft(
    request = testRequest,
    summary = AiTripSummary("Sakin bir Kyoto planı.", travelTips = listOf("Nakit al.")),
    itinerary = listOf(testDay(1, "28 Şubat 2027"), testDay(2, "1 Mart 2027")),
    budget = BudgetSummary(
        currency = TripCurrency.EUR,
        total = 60_000,
        accommodation = 24_000,
        transportation = 18_000,
        food = 9_000,
        activities = 6_000,
        miscellaneous = 3_000,
        note = "Bütçen yeterli.",
    ),
    packingCategories = listOf(
        PackingCategory("Belgeler", listOf(PackingItem("0-0", "Pasaport", isChecked = false))),
    ),
    remainingPlans = 2,
)
