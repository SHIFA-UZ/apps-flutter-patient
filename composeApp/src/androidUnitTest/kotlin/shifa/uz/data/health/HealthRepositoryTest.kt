package shifa.uz.data.health

import com.google.common.truth.Truth.assertThat
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Test
import shifa.uz.data.api.createHttpClient
import shifa.uz.data.model.HealthSample
import shifa.uz.data.storage.TokenStorage

class HealthRepositoryTest {
    private val engine =
        MockEngine {
            respond(
                """{"received":1,"inserted":1,"updated":0}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
    private val tokens = TokenStorage(MapSettings()).apply { token = "t0k" }
    private val classToTest = HealthRepository(createHttpClient(tokens, engine))

    @Test
    fun `the upload is a JSON array on the wearable samples path with the patient token`() =
        runTest {
            val sample =
                HealthSample(
                    type = "HEART_RATE",
                    value = 72.0,
                    unit = "bpm",
                    startTime = "2026-11-24T01:00:00Z",
                    endTime = "2026-11-24T01:00:00Z",
                    source = "apple_health",
                )

            val result = classToTest.upload(listOf(sample)).getOrThrow()

            val request = engine.requestHistory.single()
            assertThat(request.method).isEqualTo(HttpMethod.Post)
            assertThat(request.url.encodedPath).isEqualTo("/api/patients/me/wearable-samples")
            assertThat(request.headers[HttpHeaders.Authorization]).isEqualTo("Bearer t0k")
            val body = (request.body as TextContent).text
            assertThat(Json.decodeFromString<List<HealthSample>>(body)).containsExactly(sample)
            assertThat(result.received).isEqualTo(1)
            assertThat(result.inserted).isEqualTo(1)
            assertThat(result.updated).isEqualTo(0)
        }
}
