package com.lifeos.app.features.travel.domain.usecase

import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest
import com.lifeos.app.features.travel.domain.repository.TripGenerationRepository

class GenerateTripUseCase(private val tripGenerationRepository: TripGenerationRepository) {
    suspend operator fun invoke(request: TripGenerationRequest): Result<TripDraft> =
        tripGenerationRepository.generateTrip(request)
}
