package com.lifeos.app.features.planner.di

import com.lifeos.app.features.planner.data.remote.PlannerRemoteDataSource
import com.lifeos.app.features.planner.data.repository.PlannerRepositoryImpl
import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.repository.PlannerRepository
import com.lifeos.app.features.planner.domain.usecase.CompleteTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.CreateTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.UpdateTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.DeleteTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.GetCalendarMonthUseCase
import com.lifeos.app.features.planner.domain.usecase.GetPlannerDashboardUseCase
import com.lifeos.app.features.planner.domain.usecase.GetTaskDetailUseCase
import com.lifeos.app.features.planner.domain.usecase.GetTasksForDayUseCase
import com.lifeos.app.features.planner.domain.usecase.SearchTasksUseCase
import com.lifeos.app.features.planner.domain.usecase.ToggleTaskCompletionUseCase
import com.lifeos.app.features.planner.presentation.CalendarViewModel
import com.lifeos.app.features.planner.presentation.CreateTaskViewModel
import com.lifeos.app.features.planner.presentation.PlannerViewModel
import com.lifeos.app.features.planner.presentation.TaskDetailViewModel
import com.lifeos.app.features.planner.presentation.TaskSearchViewModel
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Planner's Koin module, following the same shape as `features/home/di/HomeModule.kt`
 * and `features/travel/di/TravelModule.kt`. [PlannerRepositoryImpl] is backed
 * only by the real backend ([PlannerRemoteDataSource]) — Planner Calendar
 * included; `FakePlannerDataSource` is no longer bound here and survives
 * only as `@Preview` data. Also hosts Task Detail's, Create Task's, and
 * Planner Calendar's dependencies (each extending `features/planner/`
 * rather than a new module).
 */
val plannerModule: Module = module {
    single { PlannerRemoteDataSource(httpClient = get<HttpClient>()) }
    single<PlannerRepository> { PlannerRepositoryImpl(remoteDataSource = get()) }
    factory { GetPlannerDashboardUseCase(plannerRepository = get()) }
    factory { ToggleTaskCompletionUseCase(plannerRepository = get()) }
    factory { CompleteTaskUseCase(plannerRepository = get()) }
    factory { GetTaskDetailUseCase(plannerRepository = get()) }
    factory { DeleteTaskUseCase(plannerRepository = get()) }
    factory { CreateTaskUseCase(plannerRepository = get()) }
    factory { UpdateTaskUseCase(plannerRepository = get()) }
    factory { GetCalendarMonthUseCase(plannerRepository = get()) }
    factory { GetTasksForDayUseCase(plannerRepository = get()) }
    factory { SearchTasksUseCase(plannerRepository = get()) }
    viewModel { TaskSearchViewModel(searchTasks = get()) }
    viewModel { PlannerViewModel(getPlannerDashboard = get(), toggleTaskCompletion = get()) }
    viewModel { (taskId: String) ->
        TaskDetailViewModel(
            taskId = taskId,
            getTaskDetail = get(),
            toggleTaskCompletion = get(),
            deleteTask = get(),
        )
    }
    // No parameter: Create Task. A task id: Edit Task. A TaskDraft: Create Task, already filled.
    viewModel { params ->
        CreateTaskViewModel(
            createTask = get(),
            updateTask = get(),
            getTaskDetail = get(),
            taskId = params.getOrNull<String>(),
            draft = params.getOrNull<TaskDraft>(),
        )
    }
    viewModel { CalendarViewModel(getCalendarMonth = get(), getTasksForDay = get()) }
}
