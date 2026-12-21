package com.lifeos.app.features.planner.presentation

import com.lifeos.app.features.planner.domain.model.CreateTaskRequest
import com.lifeos.app.features.planner.domain.model.PlannerCalendarMonth
import com.lifeos.app.features.planner.domain.model.PlannerDashboard
import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskChanges
import com.lifeos.app.features.planner.domain.model.TaskDetail
import com.lifeos.app.features.planner.domain.model.TaskSearchFilter
import com.lifeos.app.features.planner.domain.model.TaskSource
import com.lifeos.app.features.planner.domain.model.TaskStatus
import com.lifeos.app.features.planner.domain.repository.PlannerRepository
import com.lifeos.app.features.planner.domain.usecase.CreateTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.DeleteTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.GetTaskDetailUseCase
import com.lifeos.app.features.planner.domain.usecase.ToggleTaskCompletionUseCase
import com.lifeos.app.features.planner.domain.usecase.UpdateTaskUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/**
 * The Create/Edit Task form's and Task Detail's repository in tests: records
 * creates and updates, and serves [task] as the task detail. Set
 * [nextDetail] to make the next detail load wait or fail, [updateFailure] or
 * [createFailure] to make updates or creates fail, and [createGate] to hold a
 * create until it completes.
 */
class RecordingPlannerRepository(var task: Task? = null) : PlannerRepository {
    val requests = mutableListOf<CreateTaskRequest>()
    val updates = mutableListOf<Pair<String, TaskChanges>>()
    var detailLoads = 0
        private set

    /** When set, the next detail load waits for (and returns) this instead of [task]. */
    var nextDetail: CompletableDeferred<Result<TaskDetail>>? = null
    var updateFailure: Throwable? = null
    var createFailure: Throwable? = null
    var createGate: CompletableDeferred<Unit>? = null
    val completions = mutableListOf<String>()
    /** Holds an update or a completion until it completes. */
    var updateGate: CompletableDeferred<Unit>? = null

    override suspend fun createTask(request: CreateTaskRequest): Result<Task> {
        requests += request
        createGate?.await()
        createFailure?.let { return Result.failure(it) }
        return Result.success(
            Task(
                id = "task-${requests.size}",
                title = request.title,
                description = request.description,
                dueDate = request.dueDate,
                priority = request.priority,
                category = request.category,
                status = TaskStatus.TODO,
                source = TaskSource.PLANNER,
                createdAt = LocalDate(2026, 11, 1),
                type = request.type,
                durationMinutes = request.durationMinutes,
                location = request.location,
                reminderMinutesBefore = request.reminderMinutesBefore,
            ),
        )
    }

    override suspend fun updateTask(taskId: String, changes: TaskChanges): Result<Task> {
        updates += taskId to changes
        updateGate?.await()
        updateFailure?.let { return Result.failure(it) }
        val current = task ?: error("no task to update")
        return Result.success(current.copy(title = changes.title ?: current.title)).onSuccess { task = it }
    }

    override suspend fun getTaskDetail(taskId: String): Result<TaskDetail> {
        detailLoads++
        nextDetail?.let { pending ->
            nextDetail = null
            return pending.await()
        }
        val current = task ?: return Result.failure(IllegalStateException("no task"))
        return Result.success(detailOf(current))
    }

    /** Fails with [updateFailure] too. */
    override suspend fun completeTask(taskId: String): Result<Unit> {
        completions += taskId
        updateGate?.await()
        return updateFailure?.let { Result.failure(it) } ?: Result.success(Unit)
    }

    override suspend fun getDashboard(): Result<PlannerDashboard> = error("unused")
    override suspend fun toggleTaskCompletion(taskId: String): Result<Unit> = error("unused")
    override suspend fun deleteTask(taskId: String): Result<Unit> = error("unused")
    override suspend fun getCalendarMonth(year: Int, month: Int): Result<PlannerCalendarMonth> = error("unused")
    override suspend fun searchTasks(filter: TaskSearchFilter): Result<List<Task>> = error("unused")
    override suspend fun getTasksForDay(date: LocalDate): Result<List<Task>> = error("unused")
}

fun detailOf(task: Task) = TaskDetail(task = task)

/** The Create Task form; with a [taskId], the Edit Task form for that task. */
/**
 * [clock] defaults to 1 January 2025, before every date these tests use, so
 * no reminder counts as past unless a test sets the clock on purpose
 * (see CreateTaskViewModelPastReminderTest).
 */
fun createTaskViewModel(
    repository: PlannerRepository,
    taskId: String? = null,
    clock: Clock = fixedClock("2025-01-01T00:00:00Z"),
    timeZone: TimeZone = TimeZone.UTC,
) = CreateTaskViewModel(
    createTask = CreateTaskUseCase(repository),
    updateTask = UpdateTaskUseCase(repository),
    getTaskDetail = GetTaskDetailUseCase(repository),
    taskId = taskId,
    clock = clock,
    timeZone = { timeZone },
)

fun fixedClock(isoInstant: String): Clock = object : Clock {
    override fun now(): Instant = Instant.parse(isoInstant)
}

fun taskDetailViewModel(repository: PlannerRepository, taskId: String) = TaskDetailViewModel(
    taskId = taskId,
    getTaskDetail = GetTaskDetailUseCase(repository),
    toggleTaskCompletion = ToggleTaskCompletionUseCase(repository),
    deleteTask = DeleteTaskUseCase(repository),
)
