package shifa.uz.data.health

import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import shifa.uz.data.api.ApiConfig
import shifa.uz.data.api.FAILED_TO_SYNC_HEALTH
import shifa.uz.data.api.apiCall
import shifa.uz.data.api.httpClient
import shifa.uz.data.model.HealthSample
import shifa.uz.data.model.WearableSampleSyncResult

/**
 * `POST patients/me/wearable-samples` (backend PR 105). The `/api/` prefix is the base URL. The body is a JSON array.
 * Auth is the shared patient Bearer token.
 */
class HealthRepository(
    private val client: HttpClient = httpClient,
) {
    suspend fun upload(samples: List<HealthSample>): Result<WearableSampleSyncResult> =
        apiCall(FAILED_TO_SYNC_HEALTH) {
            client.post(ApiConfig.Endpoints.WEARABLE_SAMPLES) {
                contentType(ContentType.Application.Json)
                setBody(samples)
            }
        }
}
