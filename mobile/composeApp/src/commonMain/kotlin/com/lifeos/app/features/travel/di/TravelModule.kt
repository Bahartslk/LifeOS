package com.lifeos.app.features.travel.di

import com.lifeos.app.features.travel.data.remote.TravelRemoteDataSource
import com.lifeos.app.features.travel.data.remote.TripGenerationRemoteDataSource
import com.lifeos.app.features.travel.data.repository.TravelRepositoryImpl
import com.lifeos.app.features.travel.data.repository.TripGenerationRepositoryImpl
import com.lifeos.app.features.travel.domain.repository.TravelRepository
import com.lifeos.app.features.travel.domain.repository.TripGenerationRepository
import com.lifeos.app.features.planner.domain.usecase.GetTaskDetailUseCase
import com.lifeos.app.features.travel.domain.usecase.DeleteTripUseCase
import com.lifeos.app.features.travel.domain.usecase.GenerateTripUseCase
import com.lifeos.app.features.travel.domain.usecase.GetTravelListUseCase
import com.lifeos.app.features.travel.domain.usecase.GetTripDetailUseCase
import com.lifeos.app.features.travel.domain.usecase.SaveTripUseCase
import com.lifeos.app.features.travel.domain.usecase.UpdateTripUseCase
import com.lifeos.app.features.travel.presentation.CreateTripViewModel
import com.lifeos.app.features.travel.presentation.EditTripViewModel
import com.lifeos.app.features.travel.presentation.TravelDetailViewModel
import com.lifeos.app.features.travel.presentation.TravelViewModel
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Travel's Koin module — covers both Travel List and Travel Detail, per
 * this task's "extend the existing Travel module" scope, following the
 * same shape as `features/auth/di/AuthModule.kt` and
 * `features/home/di/HomeModule.kt`.
 *
 * [TravelDetailViewModel] takes its `tripId` as a Koin runtime parameter
 * (supplied via `parametersOf(tripId)` at the `koinViewModel()` call site
 * in `TravelDetailScreen.kt`) — the same way a `NavHost` hands a route
 * argument to whichever screen owns it, just resolved through DI instead
 * of a constructor call. It also resolves [GetTaskDetailUseCase] —
 * already registered by `features/planner/di/PlannerModule.kt`, which
 * Koin's single shared container makes resolvable here with no extra
 * wiring (this sprint's Travel-consumes-Planner integration, the same
 * pattern `features/home/di/HomeModule.kt` already established; no new
 * Planner use case needed).
 *
 * [TripGenerationRepository] (the AI planner) is bound separately from
 * [TravelRepository]; both call the real backend.
 */
val travelModule: Module = module {
    single { TravelRemoteDataSource(httpClient = get<HttpClient>()) }
    single<TravelRepository> { TravelRepositoryImpl(remoteDataSource = get()) }
    single { TripGenerationRemoteDataSource(httpClient = get<HttpClient>()) }
    single<TripGenerationRepository> { TripGenerationRepositoryImpl(remoteDataSource = get()) }
    factory { GetTravelListUseCase(travelRepository = get()) }
    factory { GetTripDetailUseCase(travelRepository = get()) }
    factory { SaveTripUseCase(travelRepository = get()) }
    factory { UpdateTripUseCase(travelRepository = get()) }
    factory { DeleteTripUseCase(travelRepository = get()) }
    factory { GenerateTripUseCase(tripGenerationRepository = get()) }
    viewModel { TravelViewModel(getTravelList = get()) }
    viewModel { (tripId: String) ->
        TravelDetailViewModel(tripId = tripId, getTripDetail = get(), getTaskDetail = get(), deleteTrip = get())
    }
    viewModel { (tripId: String) -> EditTripViewModel(tripId = tripId, getTripDetail = get(), updateTrip = get()) }
    viewModel { CreateTripViewModel(generateTrip = get(), saveTrip = get()) }
}
