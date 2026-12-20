package com.lifeos.app.features.travel.data.repository

import com.lifeos.app.core.network.ApiException
import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.travel.data.mapper.toDraft
import com.lifeos.app.features.travel.data.mapper.toDto
import com.lifeos.app.features.travel.data.remote.TripGenerationRemoteDataSource
import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest
import com.lifeos.app.features.travel.domain.model.TripPlanLimitReachedException
import com.lifeos.app.features.travel.domain.repository.TripGenerationRepository
import io.ktor.http.HttpStatusCode
import kotlin.coroutines.cancellation.CancellationException

/** The backend-generated plan, or a failure; never placeholder content. */
class TripGenerationRepositoryImpl(
    private val remoteDataSource: TripGenerationRemoteDataSource,
) : TripGenerationRepository {

    override suspend fun generateTrip(request: TripGenerationRequest): Result<TripDraft> = try {
        Result.success(remoteDataSource.generatePlan(request.toDto()).toDraft(request))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e.toGenerationFailure())
    }

    /** A `429` is either the user's daily plan limit (it has a `code`) or the AI provider's quota. */
    private fun Exception.toGenerationFailure(): Exception = when {
        this !is ApiException || statusCode != HttpStatusCode.TooManyRequests.value -> this
        code == PLAN_LIMIT_REACHED_CODE -> TripPlanLimitReachedException(this)
        else -> AiQuotaExceededException(this)
    }

    private companion object {
        const val PLAN_LIMIT_REACHED_CODE = "TRIP_PLAN_DAILY_LIMIT_REACHED"
    }
}
