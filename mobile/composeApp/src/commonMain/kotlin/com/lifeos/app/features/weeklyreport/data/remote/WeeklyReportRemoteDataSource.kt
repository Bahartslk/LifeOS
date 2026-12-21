package com.lifeos.app.features.weeklyreport.data.remote

import com.lifeos.app.core.network.ApiConfig
import com.lifeos.app.core.network.dataOrThrow
import com.lifeos.app.features.weeklyreport.data.dto.WeeklyCommentDto
import com.lifeos.app.features.weeklyreport.data.dto.WeeklyReportDto
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.post

class WeeklyReportRemoteDataSource(private val httpClient: HttpClient) {

    suspend fun getReport(): WeeklyReportDto = httpClient.get("${ApiConfig.BASE_URL}/reports/weekly").dataOrThrow()

    /** Waits longer than a normal request, like the chat: the backend may try several models. */
    suspend fun getComment(): WeeklyCommentDto = httpClient.post("${ApiConfig.BASE_URL}/reports/weekly/comment") {
        timeout { requestTimeoutMillis = AI_REQUEST_TIMEOUT_MILLIS }
    }.dataOrThrow()

    private companion object {
        const val AI_REQUEST_TIMEOUT_MILLIS: Long = 60_000
    }
}
