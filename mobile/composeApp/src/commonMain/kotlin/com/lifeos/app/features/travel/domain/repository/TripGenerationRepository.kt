package com.lifeos.app.features.travel.domain.repository

import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest

/**
 * Generates a trip plan without saving it. Separate from [TravelRepository]:
 * producing a new draft from a form is a different capability from reading
 * and saving trips.
 *
 * Fails with [com.lifeos.app.features.travel.domain.model.TripPlanLimitReachedException]
 * when the user's daily plans are used up, and with
 * [com.lifeos.app.features.ai.domain.model.AiQuotaExceededException] when the
 * AI service itself is out of quota. There is no fallback content.
 */
interface TripGenerationRepository {
    suspend fun generateTrip(request: TripGenerationRequest): Result<TripDraft>
}
