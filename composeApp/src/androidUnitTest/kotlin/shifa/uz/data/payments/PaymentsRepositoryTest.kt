// JSON fixtures stay on one line, like the backend sends them.
@file:Suppress("ktlint:standard:max-line-length")

package shifa.uz.data.payments

import com.google.common.truth.Truth.assertThat
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import shifa.uz.data.api.createHttpClient
import shifa.uz.data.model.ApiException
import shifa.uz.data.storage.TokenStorage

// Bodies are BE-R6's answers as the backend writes them (PatientPaymentDtos.kt), every key included.
class PaymentsRepositoryTest {
    private var body = "[]"
    private var status = HttpStatusCode.OK
    private val engine =
        MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }
    private val tokens = TokenStorage(MapSettings()).apply { token = "t0k" }
    private val classToTest = PaymentsRepository(createHttpClient(tokens, engine))

    private val request get() = engine.requestHistory.single()

    private fun row(
        ref: String = "PAY-12",
        amount: String = "15000000",
        currency: String = "\"UZS\"",
        extra: String = "",
    ) =
        """{"ref":"$ref","status":"PAID","channel":"APP","amountMinor":$amount,"refundedMinor":0,"currency":$currency,"occurredAt":"2026-12-01T05:00:00Z","paidOn":"2026-12-01","providerCode":"CLICK","providerName":"Click","clinicMethod":null,"serviceTitle":"Consultation","appointmentId":9105,"isVideo":false,"doctorName":"Aziza Karimova","clinicName":"Shifa Demo Clinic","doctorPhotoUrl":null,"refundDue":false,"hasReceipt":false$extra}"""

    @Test
    fun `the list sends page, size and filter and reads a Spring page`() =
        runTest {
            body = """{"content":[${row()}],"last":false,"number":1,"size":20,"totalElements":41,"totalPages":3}"""

            val page = classToTest.getPayments(1, "REFUNDS").getOrThrow()

            assertThat(request.url.encodedPath).isEqualTo("/api/patients/me/payments")
            assertThat(request.url.parameters["page"]).isEqualTo("1")
            assertThat(request.url.parameters["size"]).isEqualTo("20")
            assertThat(request.url.parameters["filter"]).isEqualTo("REFUNDS")
            assertThat(page.items.map { it.ref }).containsExactly("PAY-12")
            assertThat(page.items.single().amount).isEqualTo("150\u00A0000 UZS")
            assertThat(page.last).isFalse()
        }

    @Test
    fun `a bare array is one last page, and rows that do not decode or have no PAY-n ref are skipped`() =
        runTest {
            body = "[${row(
                ref = "",
            )},${row(
                ref = "12",
            )},${row(ref = "pay-12")},${row(ref = "PAY-12/receipt")},{\"ref\":{}},${row(ref = "PAY-7")}]"

            val page = classToTest.getPayments(0).getOrThrow()

            assertThat(page.items.map { it.ref }).containsExactly("PAY-7")
            assertThat(page.last).isTrue()
        }

    @Test
    fun `a row without an integer amount or a three-letter currency is dropped, never shown as zero`() =
        runTest {
            val noAmount = row(ref = "PAY-1").replace("\"amountMinor\":15000000,", "")
            val noCurrency = row(ref = "PAY-6").replace("\"currency\":\"UZS\",", "")
            val bad =
                listOf(
                    noAmount,
                    row(ref = "PAY-2", amount = "null"),
                    row(ref = "PAY-3", amount = "\"abc\""),
                    row(ref = "PAY-4", amount = "12.5"),
                    row(ref = "PAY-5", amount = "-1"),
                    noCurrency,
                    row(ref = "PAY-7", currency = "\"\""),
                    row(ref = "PAY-8", currency = "\"UZ\""),
                    row(ref = "PAY-9", currency = "\"so'm\""),
                    row(ref = "PAY-10", currency = "\"12$\""),
                )
            body = """{"content":[${(bad + row(ref = "PAY-11")).joinToString(",")}],"last":true}"""

            assertThat(classToTest.getPayments(0).getOrThrow().items.map { it.ref }).containsExactly("PAY-11")
        }

    @Test
    fun `the row reads the backend's own types`() =
        runTest {
            body = "[${row(
                ref = "PAY-1",
            )},${row(
                ref = "PAY-2",
            ).replace(
                "\"isVideo\":false",
                "\"isVideo\":null",
            )},${row(
                ref = "PAY-3",
            ).replace(
                "\"isVideo\":false,",
                "",
            )},${row(ref = "PAY-4").replace("\"isVideo\":false", "\"isVideo\":true")}]"

            val items = classToTest.getPayments(0).getOrThrow().items

            assertThat(items.first().appointmentId).isEqualTo(9105L)
            assertThat(items.map { it.isVideo }).containsExactly(false, null, null, true).inOrder()
        }

    @Test
    fun `unknown keys and unknown code values are kept or ignored, not fatal`() =
        runTest {
            body = "[${row().replace("\"status\":\"PAID\"", "\"status\":\"DISPUTED\",\"newField\":{}")}]"

            assertThat(classToTest.getPayments(0).getOrThrow().items.single().status).isEqualTo("DISPUTED")
        }

    @Test
    fun `a missing route is NotFound, not an empty list`() =
        runTest {
            status = HttpStatusCode.NotFound
            body = """{"message":"No static resource api/patients/me/payments.","status":404}"""

            assertThat(classToTest.getPayments(0).exceptionOrNull()).isInstanceOf(ApiException.NotFound::class.java)
        }

    // A clinic cash payment, partly refunded, with the desk's receipt: BE-R6's detail with every key.
    private fun clinicDetail(refunds: String) =
        listOf(
            "\"status\":\"PAID\",\"channel\":\"APP\"" to "\"status\":\"PARTIALLY_REFUNDED\",\"channel\":\"CLINIC\"",
            "\"refundedMinor\":0" to "\"refundedMinor\":3000000",
            "\"providerCode\":\"CLICK\",\"providerName\":\"Click\",\"clinicMethod\":null" to
                "\"providerCode\":null,\"providerName\":null,\"clinicMethod\":\"CASH\"",
            "\"doctorPhotoUrl\":null" to "\"doctorPhotoUrl\":\"https://cdn/a.jpg\"",
            "\"hasReceipt\":false" to "\"hasReceipt\":true",
        ).fold(
            row(
                extra = ""","paidAt":"2026-12-01T05:00:00Z","payeeName":"Shifa Demo Clinic","doctorId":9001,"appointmentStartAt":"2026-12-01T06:00:00Z","refunds":[$refunds],"receipt":{"kind":"FILE","fileName":"r.pdf","contentType":"application/pdf","sizeBytes":120}""",
            ),
        ) { json, (old, new) -> json.replace(old, new) }

    private val refund =
        """{"id":9701,"amountMinor":3000000,"currency":"UZS","route":"CLINIC","status":"REFUNDED","refundedAt":"2026-12-02T07:00:00Z","refundedOn":"2026-12-02","reasonCode":"OVERCHARGE","expectedDaysMin":null,"expectedDaysMax":null}"""

    @Test
    fun `one payment is read by its ref, without the hash`() =
        runTest {
            body = clinicDetail(refund)

            val payment = classToTest.getPayment("#PAY-12").getOrThrow()

            assertThat(request.url.encodedPath).isEqualTo("/api/patients/me/payments/PAY-12")
            assertThat(payment.isClinic).isTrue()
            assertThat(payment.clinicMethod).isEqualTo("CASH")
            assertThat(payment.doctorPhotoUrl).isEqualTo("https://cdn/a.jpg")
            assertThat(payment.refunds.single().status).isEqualTo("REFUNDED")
            assertThat(payment.refunds.single().refundedOn).isEqualTo("2026-12-02")
            assertThat(payment.refunds.single().reasonCode).isEqualTo("OVERCHARGE")
            assertThat(payment.receipt?.kind).isEqualTo("FILE")
            assertThat(payment.hasReceipt).isTrue()
        }

    @Test
    fun `a refund item that does not decode is dropped, and the payment still loads`() =
        runTest {
            body =
                clinicDetail(
                    listOf(
                        refund.replace("3000000", "12.5"),
                        refund.replace("3000000", "\"abc\""),
                        refund.replace("\"status\":\"REFUNDED\"", "\"status\":{}"),
                        refund,
                    ).joinToString(","),
                )

            val payment = classToTest.getPayment("PAY-12").getOrThrow()

            assertThat(payment.refunds).hasSize(1)
            assertThat(payment.shownRefunds.single().amount).isEqualTo("30\u00A0000 UZS")
        }

    @Test
    fun `an answer for another payment is a failure`() =
        runTest {
            body = clinicDetail(refund)

            assertThat(classToTest.getPayment("PAY-13").exceptionOrNull())
                .isInstanceOf(ApiException.ServerError::class.java)
        }

    @Test
    fun `a ref that is not PAY and digits is not found, and nothing is requested`() =
        runTest {
            listOf("", "12", "PAY-", "PAY-1/../../appointments/5", "PAY-1?x=1").forEach {
                assertThat(classToTest.getPayment(it).exceptionOrNull()).isInstanceOf(ApiException.NotFound::class.java)
                assertThat(classToTest.getReceipt(it).exceptionOrNull()).isInstanceOf(ApiException.NotFound::class.java)
            }
            assertThat(engine.requestHistory).isEmpty()
        }

    @Test
    fun `a payment detail without an amount or a currency is a failure`() =
        runTest {
            body = row(amount = "null")
            assertThat(
                classToTest.getPayment("PAY-12").exceptionOrNull(),
            ).isInstanceOf(ApiException.ServerError::class.java)
            body = row(currency = "null")
            assertThat(
                classToTest.getPayment("PAY-12").exceptionOrNull(),
            ).isInstanceOf(ApiException.ServerError::class.java)
        }

    @Test
    fun `the receipt comes from the payment's own route, and an empty file is a failure`() =
        runTest {
            body = "%PDF-1.4"

            assertThat(classToTest.getReceipt("PAY-12").getOrThrow().decodeToString()).isEqualTo("%PDF-1.4")
            assertThat(request.url.encodedPath).isEqualTo("/api/patients/me/payments/PAY-12/receipt")

            body = ""
            assertThat(
                classToTest.getReceipt("PAY-12").exceptionOrNull(),
            ).isInstanceOf(ApiException.ServerError::class.java)
        }
}
