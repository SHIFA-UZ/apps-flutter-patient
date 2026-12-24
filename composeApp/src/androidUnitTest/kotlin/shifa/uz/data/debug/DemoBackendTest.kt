package shifa.uz.data.debug

import com.google.common.truth.Truth.assertThat
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import shifa.uz.data.api.ApiConfig
import shifa.uz.data.api.createHttpClient
import shifa.uz.data.bookings.BookingsRepository
import shifa.uz.data.chat.ChatRepository
import shifa.uz.data.copilot.CopilotRepository
import shifa.uz.data.doctors.DoctorsRepository
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.BookingRequest
import shifa.uz.data.model.CheckInRequest
import shifa.uz.data.model.CopilotMessage
import shifa.uz.data.model.SendMessageRequest
import shifa.uz.data.notifications.NotificationsRepository
import shifa.uz.data.payments.PaymentsRepository
import shifa.uz.data.profile.ProfileRepository
import shifa.uz.data.storage.TokenStorage
import shifa.uz.data.tasks.TasksRepository
import kotlin.time.Duration.Companion.seconds

// The real repositories over the demo engine, so the demo data has to parse like production's.
class DemoBackendTest {
    private var now = Instant.parse("2026-10-11T09:00:00Z")
    private val tashkent = TimeZone.of("Asia/Tashkent")
    private val real =
        MockEngine {
            respond(
                """{"id":16,"fullName":"Nigora Omarova"}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
    private val client =
        createHttpClient(
            TokenStorage(MapSettings()).apply { token = "t0k" },
            DemoBackend({ now }, tashkent, passthrough = { HttpClient(real) }).engine(),
        )

    @Test
    fun `the demo answers on the development host too`() =
        runTest {
            val dev =
                createHttpClient(
                    TokenStorage(MapSettings()).apply { token = "t0k" },
                    DemoBackend({ now }, tashkent, passthrough = { HttpClient(real) }).engine(),
                    ApiConfig.DEV_BASE_URL,
                )

            assertThat(NotificationsRepository(dev).unreadCount().getOrThrow()).isEqualTo(9)
            assertThat(real.requestHistory).isEmpty()
        }

    @Test
    fun `the seed has a visit to join now, a pending one and an unpaid one`() =
        runTest {
            val visits = BookingsRepository(client).getAppointments().getOrThrow()

            assertThat(visits.single { it.isNow(now) }.isVideo).isTrue()
            assertThat(visits.map { it.status }).contains("REQUESTED")
            assertThat(visits.map { it.paymentStatus }).contains("PENDING")
        }

    @Test
    fun `a video booking needs an online price, as on production, and a booking takes its slot`() =
        runTest {
            val bookings = BookingsRepository(client)
            val day = (now.toLocalDateTime(tashkent).date)
            val slot = bookings.getSlots("9001", day, null).getOrThrow().first()

            fun request(service: Long) = BookingRequest(9001, slot.startAt, 30, isVideo = true, serviceId = service)

            assertThat(
                bookings.book(request(9203)).exceptionOrNull(),
            ).isInstanceOf(ApiException.ValidationError::class.java)
            val booked = bookings.book(request(9201)).getOrThrow()

            // MOBILE_BOOKING_PAYMENT §1: a free booking is confirmed at once.
            assertThat(booked.status).isEqualTo("CONFIRMED")
            assertThat(booked.paymentStatus).isEqualTo("NOT_REQUIRED")
            assertThat(bookings.getAppointments().getOrThrow().map { it.id }).contains(booked.id)
            assertThat(
                bookings.getSlots("9001", day, null).getOrThrow().map { it.startAt },
            ).doesNotContain(slot.startAt)
        }

    @Test
    fun `a check-in is due now and submitting completes it`() =
        runTest {
            val tasks = TasksRepository(client)
            assertThat(tasks.getMyTasks().getOrThrow().count { it.isOpen }).isEqualTo(3)
            val due =
                tasks.getCheckIns(
                    "9401",
                ).getOrThrow().filter { it.isPending }.minBy { it.scheduledAt(tashkent)!! }
            assertThat(due.scheduledAt(tashkent)!!).isLessThan(now)

            tasks.submitCheckIn("9401", CheckInRequest(due.id, numericValue = 120.0)).getOrThrow()

            assertThat(tasks.getCheckIns("9401").getOrThrow().single { it.id == due.id }.isPending).isFalse()
        }

    @Test
    fun `reading notifications lowers the count`() =
        runTest {
            val notifications = NotificationsRepository(client)
            assertThat(notifications.unreadCount().getOrThrow()).isEqualTo(9)

            notifications.markRead(9601).getOrThrow()
            assertThat(notifications.unreadCount().getOrThrow()).isEqualTo(8)
            notifications.markAllRead().getOrThrow()
            assertThat(notifications.unreadCount().getOrThrow()).isEqualTo(0)
            assertThat(notifications.getNotifications().getOrThrow()).hasSize(11)
            val first = notifications.getNotificationsPage(0, 5).getOrThrow()
            val second = notifications.getNotificationsPage(1, 5).getOrThrow()
            val third = notifications.getNotificationsPage(2, 5).getOrThrow()
            assertThat(first.items).hasSize(5)
            assertThat(first.last).isFalse()
            assertThat(second.items).hasSize(5)
            assertThat(second.last).isFalse()
            assertThat(third.items).hasSize(1)
            assertThat(third.last).isTrue()
        }

    @Test
    fun `a sent message gets a reply a few seconds later`() =
        runTest {
            val chat = ChatRepository(client)
            chat.send(SendMessageRequest(conversationId = 9801, text = "Hi")).getOrThrow()
            assertThat(chat.conversation("9801").getOrThrow().messages.last().isMine).isTrue()

            now += 5.seconds
            val reply = chat.conversation("9801").getOrThrow().messages.last()
            assertThat(reply.isMine).isFalse()
            assertThat(chat.conversations().getOrThrow().single { it.id == "9801" }.unreadCount).isEqualTo(3)
        }

    @Test
    fun `a chat read with after sends only the newer messages`() =
        runTest {
            val chat = ChatRepository(client)
            val all = chat.conversation("9801").getOrThrow().messages
            assertThat(
                chat.conversation("9801", all[all.size - 2].id).getOrThrow().messages,
            ).containsExactly(all.last())
            assertThat(chat.conversation("9801", all.last().id).getOrThrow().messages).isEmpty()
        }

    @Test
    fun `the demo has a missed visit and one cancelled with the doctor's reason`() =
        runTest {
            val visits = BookingsRepository(client).getAppointments().getOrThrow()
            assertThat(visits.single { it.id == "9108" }.isNoShow).isTrue()
            val cancelled = visits.single { it.id == "9106" }
            assertThat(cancelled.cancelReasonCode).isEqualTo("DOCTOR_UNAVAILABLE")
            assertThat(cancelled.cancelNote).isNotEmpty()
            assertThat(visits.single { it.id == "9101" }.joinWindow?.range).isNotNull()
        }

    @Test
    fun `Shifa AI streams a demo reply`() =
        runTest {
            val reply = CopilotRepository(client = client).stream(listOf(CopilotMessage("user", "Hello")), "en") {}

            assertThat(reply.getOrThrow()).startsWith("This is a demo reply.")
        }

    @Test
    fun `GETs it doesn't fake go to the real backend, other writes are refused`() =
        runTest {
            assertThat(DoctorsRepository(client).getDoctor("16").getOrThrow().fullName).isEqualTo("Nigora Omarova")
            assertThat(real.requestHistory.single().headers[HttpHeaders.Authorization]).isEqualTo("Bearer t0k")

            assertThat(ProfileRepository(client).requestDeletion().isFailure).isTrue()
            assertThat(real.requestHistory).hasSize(1)
        }

    @Test
    fun `the demo has payments on fitting visits and filters them`() =
        runTest {
            val payments = PaymentsRepository(client)
            val all = payments.getPayments(0).getOrThrow()
            val visits = BookingsRepository(client).getAppointments().getOrThrow().associateBy { it.id }

            assertThat(
                all.items.map { it.ref },
            ).containsExactly("PAY-9005", "PAY-9004", "PAY-9003", "PAY-9002", "PAY-9001")
                .inOrder()
            assertThat(all.last).isTrue()
            assertThat(payments.getPayments(0, "PAYMENTS").getOrThrow().items).hasSize(3)
            assertThat(payments.getPayments(0, "REFUNDS").getOrThrow().items.map { it.ref })
                .containsExactly("PAY-9005", "PAY-9001")
            assertThat(all.items.map { it.appointmentId.toString() }.all { it in visits }).isTrue()
            val byRef = all.items.associateBy { it.ref }
            val paidVisit = visits.getValue(byRef.getValue("PAY-9005").appointmentId.toString())
            assertThat(paidVisit.start!!).isLessThan(now)
            assertThat(paidVisit.paymentStatus).isEqualTo("PAID")
            assertThat(paidVisit.paymentBadge).isEqualTo("PAID")
            assertThat(
                visits.getValue(byRef.getValue("PAY-9001").appointmentId.toString()).paymentStatus,
            ).isEqualTo("REFUNDED")
            assertThat(byRef.getValue("PAY-9002").refundDue).isTrue()
            assertThat(visits.getValue(byRef.getValue("PAY-9002").appointmentId.toString()).refundRequired).isTrue()
            assertThat(byRef.getValue("PAY-9003").appointmentId).isEqualTo(byRef.getValue("PAY-9004").appointmentId)
            assertThat(visits.getValue(byRef.getValue("PAY-9004").appointmentId.toString()).isPaid).isTrue()
            assertThat(byRef.getValue("PAY-9004").providerName).isEqualTo("Payme")
            assertThat(real.requestHistory).isEmpty()
        }

    @Test
    fun `the demo's detail, refund and receipt answers carry every contract field`() =
        runTest {
            val raw = Json.parseToJsonElement(client.get("patients/me/payments/PAY-9005").bodyAsText()).jsonObject
            assertThat(
                raw.keys,
            ).containsAtLeast("paidAt", "payeeName", "doctorId", "appointmentStartAt", "refunds", "receipt")
            assertThat(
                raw.getValue("receipt").jsonObject.keys,
            ).containsExactly("kind", "fileName", "contentType", "sizeBytes")
            assertThat(raw.getValue("refunds").jsonArray.single().jsonObject.keys).containsExactly(
                "id", "amountMinor", "currency", "route", "status", "refundedAt", "refundedOn", "reasonCode",
                "expectedDaysMin", "expectedDaysMax",
            )
            val row =
                Json.parseToJsonElement(client.get("patients/me/payments").bodyAsText()).jsonObject
                    .getValue("content").jsonArray.first().jsonObject
            assertThat(row.keys).containsExactly(
                "ref", "status", "channel", "amountMinor", "refundedMinor", "currency", "occurredAt", "paidOn",
                "providerCode", "providerName", "clinicMethod", "serviceTitle", "appointmentId", "isVideo",
                "doctorName", "clinicName", "doctorPhotoUrl", "refundDue", "hasReceipt",
            )

            val payments = PaymentsRepository(client)
            val detail = payments.getPayment("PAY-9005").getOrThrow()
            assertThat(detail.hasReceipt).isTrue()
            assertThat(detail.shownRefunds.single().reasonCode).isEqualTo("OVERCHARGE")
            val pdf = payments.getReceipt("PAY-9005").getOrThrow().decodeToString()
            assertThat(pdf).startsWith("%PDF-")
            // A whole PDF: the xref table's offsets point at the objects, and startxref at the table.
            val offsets = Regex("(\\d{10}) 00000 n").findAll(pdf).map { it.groupValues[1].toInt() }.toList()
            assertThat(offsets.mapIndexed { i, at -> pdf.startsWith("${i + 1} 0 obj", at) })
                .containsExactly(true, true, true)
            assertThat(pdf.startsWith("xref", pdf.substringAfter("startxref\n").substringBefore("\n").toInt())).isTrue()
            assertThat(real.requestHistory).isEmpty()
        }

    @Test
    fun `the demo refuses what the backend refuses`() =
        runTest {
            val payments = PaymentsRepository(client)
            listOf("XYZ" to 20, "ALL" to 0, "ALL" to 51).forEach { (filter, size) ->
                assertThat(payments.getPayments(0, filter, size).exceptionOrNull())
                    .isInstanceOf(ApiException.ValidationError::class.java)
            }
            assertThat(
                payments.getPayments(-1).exceptionOrNull(),
            ).isInstanceOf(ApiException.ValidationError::class.java)
            assertThat(
                payments.getReceipt("PAY-9004").exceptionOrNull(),
            ).isInstanceOf(ApiException.NotFound::class.java)
            listOf("patients/me/payments/PAY-1", "patients/me/payments/PAY-1/receipt").forEach {
                val response = client.get(it)
                assertThat(response.status).isEqualTo(HttpStatusCode.NotFound)
                assertThat(response.bodyAsText()).contains("Payment not found")
            }
            listOf("pay-9005", "9005", "%23PAY-9005").forEach {
                assertThat(client.get("patients/me/payments/$it").status).isEqualTo(HttpStatusCode.OK)
            }
            assertThat(real.requestHistory).isEmpty()
        }

    @Test
    fun `the demo's refund notification is BE-R7's`() =
        runTest {
            val item =
                Json.parseToJsonElement(client.get("notifications").bodyAsText()).jsonArray
                    .map { it.jsonObject }
                    .single { it["id"].toString() == "9000000009611" }

            assertThat(item["type"].toString()).isEqualTo("\"PAYMENT_REFUND_ISSUED\"")
            assertThat(item["appointmentId"]).isEqualTo(JsonPrimitive(9107))
            assertThat(item.keys).contains("appointmentStartAt")
            assertThat(item["paymentRef"].toString()).isEqualTo("\"PAY-9001\"")
            assertThat(item["paymentRefundId"].toString()).isEqualTo("9701")
            assertThat((item["refund"] as JsonObject).keys)
                .containsExactly("amountMinor", "currency", "route", "providerName", "payeeName", "reasonCode")
            assertThat(real.requestHistory).isEmpty()
        }
}
