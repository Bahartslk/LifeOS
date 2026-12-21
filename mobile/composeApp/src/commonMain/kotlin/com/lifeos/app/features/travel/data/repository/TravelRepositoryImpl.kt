package com.lifeos.app.features.travel.data.repository

import com.lifeos.app.core.date.AppToday
import com.lifeos.app.core.network.ApiException
import com.lifeos.app.features.travel.data.mapper.toCreateDto
import com.lifeos.app.features.travel.data.mapper.toDomain
import com.lifeos.app.features.travel.data.mapper.toTravelListData
import com.lifeos.app.features.travel.data.mapper.toTripDetail
import com.lifeos.app.features.travel.data.remote.TravelRemoteDataSource
import com.lifeos.app.features.travel.domain.model.TravelListData
import com.lifeos.app.features.travel.domain.model.TripDetail
import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.TripNotFoundException
import com.lifeos.app.features.travel.domain.model.UpdateTripRequest
import com.lifeos.app.features.travel.domain.repository.TravelRepository
import io.ktor.http.HttpStatusCode
import kotlinx.datetime.LocalDate

/**
 * Real implementation of [TravelRepository], backed by the real
 * `/api/v1/travel` endpoints via [TravelRemoteDataSource] — replaces the
 * former `FakeTravelRepository` per that class's own "Replacing this with
 * the real backend" plan. [TravelRepository]'s signature (aside from this
 * iteration's two approved changes — [saveTrip] returning the persisted
 * id, and the new [updateTrip]/[deleteTrip]), and every use case/ViewModel
 * that depends on it, are exactly as they were.
 *
 * Generating a plan is [TripGenerationRepositoryImpl]'s job; this class
 * saves the [TripDraft] the user accepted, program included.
 */
class TravelRepositoryImpl(
    private val remoteDataSource: TravelRemoteDataSource,
    /** The device's local date; a parameter only so tests can pin it. */
    private val today: () -> LocalDate = { AppToday.date },
) : TravelRepository {

    override suspend fun getTravelList(): Result<TravelListData> = try {
        val dashboard = remoteDataSource.getDashboard()
        val cancelledTrips = remoteDataSource.getCancelledTrips()
        Result.success(dashboard.toTravelListData(cancelledTrips, today()))
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun getTripDetail(tripId: String): Result<TripDetail> = try {
        val trip = remoteDataSource.getTrip(tripId)
        val itinerary = remoteDataSource.getItinerary(tripId)
        Result.success(trip.toTripDetail(itinerary, today()))
    } catch (e: ApiException) {
        Result.failure(e.toDomainOrSelf(tripId))
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun saveTrip(draft: TripDraft): Result<String> = try {
        Result.success(remoteDataSource.createTrip(draft.toCreateDto()).id)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateTrip(tripId: String, request: UpdateTripRequest): Result<Unit> = try {
        remoteDataSource.updateTrip(tripId, request)
        Result.success(Unit)
    } catch (e: ApiException) {
        Result.failure(e.toDomainOrSelf(tripId))
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun deleteTrip(tripId: String): Result<Unit> = try {
        remoteDataSource.deleteTrip(tripId)
        Result.success(Unit)
    } catch (e: ApiException) {
        Result.failure(e.toDomainOrSelf(tripId))
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** A 404 from any per-trip endpoint means "not this caller's trip" — surfaced as [TripNotFoundException]. */
    private fun ApiException.toDomainOrSelf(tripId: String): Exception =
        if (statusCode == HttpStatusCode.NotFound.value) TripNotFoundException(tripId) else this
}
