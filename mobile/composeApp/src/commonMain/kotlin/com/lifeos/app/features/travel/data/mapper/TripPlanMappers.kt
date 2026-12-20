package com.lifeos.app.features.travel.data.mapper

import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.features.travel.data.TripCoverImages
import com.lifeos.app.features.travel.data.dto.CreateTripRequestDto
import com.lifeos.app.features.travel.data.dto.TripAiPlanDto
import com.lifeos.app.features.travel.data.dto.TripBudgetPlanDto
import com.lifeos.app.features.travel.data.dto.TripItineraryEntryDto
import com.lifeos.app.features.travel.data.dto.TripPackingCategoryDto
import com.lifeos.app.features.travel.data.dto.TripPlanDayDto
import com.lifeos.app.features.travel.data.dto.TripPlanRequestDto
import com.lifeos.app.features.travel.data.dto.TripPlanResponseDto
import com.lifeos.app.features.travel.domain.model.AiTripSummary
import com.lifeos.app.features.travel.domain.model.BudgetSummary
import com.lifeos.app.features.travel.domain.model.DayPeriod
import com.lifeos.app.features.travel.domain.model.ItineraryActivity
import com.lifeos.app.features.travel.domain.model.ItineraryDay
import com.lifeos.app.features.travel.domain.model.PackingCategory
import com.lifeos.app.features.travel.domain.model.PackingItem
import com.lifeos.app.features.travel.domain.model.TripCurrency
import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** The form's enum names are the backend's values, so they are sent as they are. */
fun TripGenerationRequest.toDto(): TripPlanRequestDto = TripPlanRequestDto(
    destination = destinationCity,
    country = destinationCountry,
    startDate = startDate.toString(),
    endDate = endDate.toString(),
    category = travelStyle.name,
    budgetAmount = budgetAmount,
    currency = currency.name,
    companions = companions.name,
    transportation = transportation.name,
    accommodation = accommodationPreference.name,
    notes = additionalNotes,
)

fun TripPlanResponseDto.toDraft(request: TripGenerationRequest): TripDraft = TripDraft(
    request = request,
    summary = AiTripSummary(highlightMessage = result.summary, travelTips = result.tips),
    itinerary = result.days.map { it.toDomain() },
    budget = requireNotNull(result.budget.toDomainOrNull()) { "Unknown currency ${result.budget.currency}." },
    packingCategories = result.packing.toPackingCategories(),
    remainingPlans = remainingPlans,
)

private fun TripPlanDayDto.toDomain(): ItineraryDay = ItineraryDay(
    dayNumber = day,
    title = AppDateFormatter.toFullLabel(LocalDate.parse(date)),
    activities = listOf(
        ItineraryActivity(DayPeriod.MORNING, morning),
        ItineraryActivity(DayPeriod.AFTERNOON, afternoon),
        ItineraryActivity(DayPeriod.EVENING, evening),
    ),
    photoUrls = emptyList(),
    bookingActionLabel = null,
)

/** `null` for a currency this version doesn't know, rather than an amount with the wrong symbol. */
internal fun TripBudgetPlanDto.toDomainOrNull(): BudgetSummary? {
    val knownCurrency = TripCurrency.entries.find { it.name == currency } ?: return null
    return BudgetSummary(
        currency = knownCurrency,
        total = total,
        accommodation = accommodation,
        transportation = transportation,
        food = food,
        activities = activities,
        miscellaneous = miscellaneous,
        note = note,
    )
}

/** Ids are positions: the list never changes after the plan is written. */
internal fun List<TripPackingCategoryDto>.toPackingCategories(): List<PackingCategory> =
    mapIndexed { categoryIndex, category ->
        PackingCategory(
            name = category.category,
            items = category.items.mapIndexed { itemIndex, label ->
                PackingItem(id = "$categoryIndex-$itemIndex", label = label, isChecked = false)
            },
        )
    }

/** The draft as `POST /travel/trips` expects it: the trip, its plan and its whole program in one request. */
fun TripDraft.toCreateDto(): CreateTripRequestDto = CreateTripRequestDto(
    title = "${request.destinationCity} Seyahati",
    destination = request.destinationCity,
    country = request.destinationCountry,
    startDate = request.startDate.toString(),
    endDate = request.endDate.toString(),
    category = request.travelStyle.name,
    coverImageUrl = TripCoverImages.forCity(request.destinationCity),
    aiPlan = TripAiPlanDto(
        summary = summary.highlightMessage,
        tips = summary.travelTips,
        budget = TripBudgetPlanDto(
            currency = budget.currency.name,
            total = budget.total,
            accommodation = budget.accommodation,
            transportation = budget.transportation,
            food = budget.food,
            activities = budget.activities,
            miscellaneous = budget.miscellaneous,
            note = budget.note,
        ),
        packing = packingCategories.map { category ->
            TripPackingCategoryDto(category = category.name, items = category.items.map { it.label })
        },
    ),
    itinerary = itinerary.flatMap { day ->
        val date = request.startDate.plus(day.dayNumber - 1, DateTimeUnit.DAY).toString()
        day.activities.map { TripItineraryEntryDto(date = date, period = it.period.name, text = it.description) }
    },
)
