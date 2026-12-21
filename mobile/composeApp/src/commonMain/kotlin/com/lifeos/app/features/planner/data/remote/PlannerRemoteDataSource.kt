package com.lifeos.app.features.planner.data.remote

import com.lifeos.app.core.network.ApiConfig
import com.lifeos.app.core.network.ApiErrorResponse
import com.lifeos.app.core.network.ApiException
import com.lifeos.app.core.network.dataOrThrow
import com.lifeos.app.features.planner.data.dto.CreateTaskRequestDto
import com.lifeos.app.features.planner.data.dto.PaginatedTasksDto
import com.lifeos.app.features.planner.data.dto.PlannerDashboardDto
import com.lifeos.app.features.planner.data.dto.TaskDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject

/**
 * Calls the real `/api/v1/planner` endpoints, per docs/15-api-design.md.
 * Every route on `PlannerController` requires a bearer token
 * (`JwtAuthGuard` at the controller level), so — unlike
 * [com.lifeos.app.features.auth.data.remote.AuthRemoteDataSource], which
 * deliberately avoids it — this class uses the shared *authenticated*
 * `HttpClient` (`core/di/NetworkModule.kt`'s unqualified binding, with the
 * `Auth` plugin already installed): there is no circular dependency here,
 * since Planner never supplies `AuthTokenProvider`.
 */
class PlannerRemoteDataSource(private val httpClient: HttpClient) {

    /**
     * [date] is the caller's local "today" (`YYYY-MM-DD` via [LocalDate.toString]):
     * the backend splits overdue/today/upcoming around it, so the dashboard
     * matches the day the device is actually in rather than the profile
     * timezone's or the server's.
     */
    suspend fun getDashboard(date: LocalDate): PlannerDashboardDto =
        httpClient.get(endpoint("planner/dashboard")) {
            parameter("date", date.toString())
        }.dataOrThrow()

    /**
     * One page of `GET /planner/tasks`, sorted by due date unless [sort] says
     * otherwise. Both date bounds
     * are inclusive `YYYY-MM-DD` values; a `null` argument is simply not
     * sent (Ktor's [parameter] skips nulls). Paging through every page is
     * the repository's job — this returns exactly one response.
     */
    suspend fun getTasks(
        dueAfter: LocalDate?,
        dueBefore: LocalDate?,
        cursor: String?,
        limit: Int,
        search: String? = null,
        completed: Boolean? = null,
        category: String? = null,
        priority: String? = null,
        sort: String = "dueDate",
    ): Result<PaginatedTasksDto> = try {
        val response = httpClient.get(endpoint("planner/tasks")) {
            parameter("dueAfter", dueAfter?.toString())
            parameter("dueBefore", dueBefore?.toString())
            parameter("cursor", cursor)
            parameter("limit", limit)
            parameter("search", search)
            parameter("completed", completed)
            parameter("category", category)
            parameter("priority", priority)
            parameter("sort", sort)
        }
        response.throwIfError()
        Result.success(response.body<PaginatedTasksDto>())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun getTask(taskId: String): TaskDto =
        httpClient.get(endpoint("planner/tasks/$taskId")).dataOrThrow()

    suspend fun createTask(request: CreateTaskRequestDto): TaskDto {
        val response = httpClient.post(endpoint("planner/tasks")) {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        return response.dataOrThrow()
    }

    /** [body] holds only the changed fields — see `TaskChanges.toPatchBody`. */
    suspend fun updateTask(taskId: String, body: JsonObject): TaskDto {
        val response = httpClient.patch(endpoint("planner/tasks/$taskId")) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        return response.dataOrThrow()
    }

    suspend fun deleteTask(taskId: String) {
        httpClient.delete(endpoint("planner/tasks/$taskId")).throwIfError()
    }

    suspend fun markComplete(taskId: String): TaskDto =
        httpClient.patch(endpoint("planner/tasks/$taskId/complete")).dataOrThrow()

    suspend fun markIncomplete(taskId: String): TaskDto =
        httpClient.patch(endpoint("planner/tasks/$taskId/incomplete")).dataOrThrow()

    /**
     * `DELETE /planner/tasks/:id` replies `204 No Content` — no JSON body,
     * so [com.lifeos.app.core.network.dataOrThrow] (which always tries to
     * decode a `{data: ...}` envelope on success) doesn't fit; nor does it
     * fit [getTasks], whose `meta` block `dataOrThrow` would drop. Duplicates
     * its few-line error branch locally rather than changing the shared
     * helper, per this iteration's "stay inside the Planner data layer"
     * scope.
     */
    private suspend fun HttpResponse.throwIfError() {
        if (status.isSuccess()) return
        val error = runCatching { body<ApiErrorResponse>() }.getOrNull()
        throw ApiException(
            statusCode = status.value,
            errorCode = error?.error ?: status.description,
            message = error?.message ?: "Request failed with status ${status.value}",
        )
    }

    private fun endpoint(path: String): String = "${ApiConfig.BASE_URL}/$path"
}
