package com.lifeos.app.features.weeklyreport.di

import com.lifeos.app.features.weeklyreport.data.remote.WeeklyReportRemoteDataSource
import com.lifeos.app.features.weeklyreport.data.repository.WeeklyReportRepositoryImpl
import com.lifeos.app.features.weeklyreport.domain.repository.WeeklyReportRepository
import com.lifeos.app.features.weeklyreport.domain.usecase.GetWeeklyCommentUseCase
import com.lifeos.app.features.weeklyreport.domain.usecase.GetWeeklyReportUseCase
import com.lifeos.app.features.weeklyreport.presentation.WeeklyReportViewModel
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val weeklyReportModule: Module = module {
    single { WeeklyReportRemoteDataSource(httpClient = get<HttpClient>()) }
    single<WeeklyReportRepository> { WeeklyReportRepositoryImpl(remoteDataSource = get()) }
    factory { GetWeeklyReportUseCase(repository = get()) }
    factory { GetWeeklyCommentUseCase(repository = get()) }
    viewModel { WeeklyReportViewModel(getWeeklyReport = get(), getWeeklyComment = get()) }
}
