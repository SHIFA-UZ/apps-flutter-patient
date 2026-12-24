package shifa.uz.data.api

import com.google.common.truth.Truth.assertThat
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.After
import org.junit.Before
import org.junit.Test
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.RecordingTracker
import shifa.uz.data.storage.TokenStorage

class ApiHelperTest {
    private val tracker = RecordingTracker()
    private val previous = apiAnalytics

    @Before
    fun setUp() {
        apiAnalytics = tracker
    }

    @After
    fun tearDown() {
        apiAnalytics = previous
    }

    @Test
    fun `a failed call is tracked by its endpoint template, status and kind, never its message`() =
        runTest {
            val engine =
                MockEngine {
                    respond(
                        """{"message":"Appointment 123 of Aziz not found","code":"NOT_FOUND"}""",
                        HttpStatusCode.NotFound,
                        headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val client = createHttpClient(TokenStorage(MapSettings()), engine)

            apiCall<Unit>("x") { client.get("patients/me/appointments/123") }

            assertThat(tracker.events)
                .containsExactly(
                    AnalyticsEvent.ApiError("patients/me/appointments/{id}", "GET", 404, "NotFound", "NOT_FOUND"),
                )
            assertThat(tracker.events.single().properties.values.map { it.toString() }).doesNotContain("Aziz")
        }

    @Test
    fun `only the API's own words survive in an endpoint`() {
        assertThat(endpointTemplate("/api/patients/me/appointments/123/review"))
            .isEqualTo("patients/me/appointments/{id}/review")
        assertThat(endpointTemplate("/api/public/doctors/3fa85f64-5717-4562-b3fc-2c963f66afa6"))
            .isEqualTo("public/doctors/{id}")
        assertThat(endpointTemplate("/api/notifications/page")).isEqualTo("notifications/page")
        assertThat(endpointTemplate("/api/files/Aziz.pdf")).isEqualTo("{id}/{id}")
        assertThat(endpointTemplate("/api/patients/me/payments/PAY-12/receipt"))
            .isEqualTo("patients/me/payments/{id}/receipt")
    }

    @Test
    fun `a payment route's log line has the template, the status and the cause's class, nothing else`() {
        assertThat(failureLine(404, "GET", "/api/patients/me/payments/PAY-12", "Payment PAY-12 not found"))
            .isEqualTo("FAILED 404 GET patients/me/payments/{id}")
        val line =
            failureLine(
                200,
                "GET",
                "/api/patients/me/payments/PAY-12",
                "unreadable body: PAY-12 15000000",
                SerializationException("Unexpected JSON near PAY-12 and 15000000"),
            )
        assertThat(line).endsWith(": SerializationException")
        assertThat(line).doesNotContain("PAY-12")
        assertThat(line).doesNotContain("15000000")
    }

    @Test
    fun `another route's log line is unchanged`() {
        assertThat(failureLine(404, "GET", "/api/patients/me/appointments/5", "gone"))
            .isEqualTo("FAILED 404 GET /api/patients/me/appointments/5: gone")
    }

    @Test
    fun `the three payment messages are the quiet ones, and their no-response line has no exception text`() {
        assertThat(QUIET_FAILURES)
            .containsExactly(FAILED_TO_LOAD_PAYMENTS, FAILED_TO_LOAD_PAYMENT, FAILED_TO_LOAD_RECEIPT)
        val timeout = IllegalStateException("Request timeout has expired [url=https://api/patients/me/payments/PAY-12]")
        QUIET_FAILURES.forEach {
            assertThat(noResponseLine(it, timeout)).isEqualTo("FAILED $it, no response: IllegalStateException")
        }
        assertThat(noResponseLine("x", timeout)).contains("PAY-12")
    }

    @Test
    fun `a file host is external, with no path and no code`() =
        runTest {
            val engine =
                MockEngine {
                    respond(
                        """{"message":"gone","code":"Aziz Karimov"}""",
                        HttpStatusCode.Forbidden,
                        headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val client = createHttpClient(TokenStorage(MapSettings()), engine)

            apiCall<Unit>("x") { client.get("https://files.example.com/patients/Aziz.pdf") }

            assertThat(
                tracker.events,
            ).containsExactly(AnalyticsEvent.ApiError("external", "GET", 403, "Forbidden", null))
        }
}
