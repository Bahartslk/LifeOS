package com.lifeos.app.features.travel

import com.lifeos.app.features.travel.data.datasource.FakeTravelDataSource
import com.lifeos.app.features.travel.domain.model.TravelListData
import com.lifeos.app.features.travel.domain.model.TripDetail
import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.UpdateTripRequest
import com.lifeos.app.features.travel.domain.repository.TravelRepository

/** One trip, with settable answers; records what the ViewModels ask for. */
internal class RecordingTravelRepository(
    var detail: Result<TripDetail> = Result.success(FakeTravelDataSource().getTripDetail()),
) : TravelRepository {

    var updateResult: Result<Unit> = Result.success(Unit)
    var deleteResult: Result<Unit> = Result.success(Unit)
    var loadCount = 0
    val updates = mutableListOf<Pair<String, UpdateTripRequest>>()
    val deletedIds = mutableListOf<String>()

    override suspend fun getTripDetail(tripId: String): Result<TripDetail> {
        loadCount++
        return detail
    }

    override suspend fun updateTrip(tripId: String, request: UpdateTripRequest): Result<Unit> {
        updates += tripId to request
        return updateResult
    }

    override suspend fun deleteTrip(tripId: String): Result<Unit> {
        deletedIds += tripId
        return deleteResult
    }

    override suspend fun getTravelList(): Result<TravelListData> = error("unused")
    override suspend fun saveTrip(draft: TripDraft): Result<String> = error("unused")
}
