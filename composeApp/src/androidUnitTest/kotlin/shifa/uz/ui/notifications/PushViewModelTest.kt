package shifa.uz.ui.notifications

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.wheneverBlocking
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.RecordingTracker
import shifa.uz.data.bookings.BookingsRepository
import shifa.uz.data.documents.DocumentsRepository
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.AppNotification
import shifa.uz.data.model.Appointment
import shifa.uz.data.model.Page
import shifa.uz.data.model.PatientDocument
import shifa.uz.data.model.Payment
import shifa.uz.data.model.RemoteCareTask
import shifa.uz.data.notifications.NotificationsRepository
import shifa.uz.data.payments.PaymentsRepository
import shifa.uz.data.tasks.TasksRepository

@OptIn(ExperimentalCoroutinesApi::class)
class PushViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val notifications = mock<NotificationsRepository>()
    private val bookings = mock<BookingsRepository>()
    private val documents = mock<DocumentsRepository>()
    private val tasks = mock<TasksRepository>()
    private val payments = mock<PaymentsRepository>()
    private val token = MutableStateFlow<String?>(null)
    private val opened = MutableStateFlow<Map<String, String>?>(null)
    private val arrived = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    private val appointment = Appointment(id = "a1")
    private val file = PatientDocument("d1", fileUrl = "https://f/1")
    private val care = RemoteCareTask(id = "t1", startDate = "2026-09-20")
    private val paid = Payment("PAY-7", Payment.REFUNDED, amountMinor = 100, currency = "UZS")
    private val item =
        AppNotification(
            9_000_000_000_007, // past Int: the backend's ids are 64-bit
            "Refund issued",
            "Clinic refunded 1.00 UZS.",
            "PAYMENT_REFUND_ISSUED",
            "2026-09-28T08:00:00Z",
            paymentRef = "PAY-7",
        )
    private val forged =
        mapOf(
            "type" to "PAYMENT_REFUND_ISSUED",
            "notificationId" to "9000000000007",
            "title" to "FORGED",
            "message" to "FORGED",
            "paymentRef" to "PAY-999",
        )
    private val tracker = RecordingTracker()
    private lateinit var classToTest: PushViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        wheneverBlocking { notifications.registerPushToken(any()) } doReturn Result.success(Unit)
        wheneverBlocking { notifications.markRead(any()) } doReturn Result.success(Unit)
        wheneverBlocking { bookings.getAppointments() } doReturn Result.success(listOf(appointment))
        wheneverBlocking { documents.getDocuments() } doReturn Result.success(listOf(file))
        wheneverBlocking { tasks.getMyTasks() } doReturn Result.success(listOf(care))
        wheneverBlocking { notifications.getNotificationsPage(any(), any()) } doReturn
            Result.success(Page(listOf(item), true))
        wheneverBlocking { payments.getPayment(any()) } doReturn Result.success(paid)
        classToTest =
            PushViewModel(notifications, bookings, documents, tasks, payments, token, opened, arrived, tracker)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the token, a foreground push and a tapped push are tracked`() =
        runTest {
            token.value = "t"
            advanceUntilIdle()
            arrived.tryEmit("NEW_MESSAGE")
            advanceUntilIdle()
            opened.value = mapOf("type" to "NEW_DOCUMENT", "documentId" to "d1")
            advanceUntilIdle()

            assertThat(tracker.events)
                .containsExactly(
                    AnalyticsEvent.PushTokenRegistered,
                    AnalyticsEvent.PushReceived("NEW_MESSAGE"),
                    AnalyticsEvent.PushOpened("NEW_DOCUMENT", "document"),
                ).inOrder()
        }

    @Test
    fun `P7 sends the token, and again when it refreshes`() =
        runTest {
            advanceUntilIdle()
            verifyBlocking(notifications, never()) { registerPushToken(any()) }

            token.value = "a"
            advanceUntilIdle()
            token.value = "b"
            advanceUntilIdle()

            verifyBlocking(notifications) { registerPushToken("a") }
            verifyBlocking(notifications) { registerPushToken("b") }
        }

    @Test
    fun `a tapped push is marked read and opens what it links, entityId included`() =
        runTest {
            classToTest.open.test {
                opened.value = mapOf("id" to "5", "type" to "APPOINTMENT_REMINDER", "appointmentId" to "a1")
                assertThat(awaitItem()).isEqualTo(NotificationLink.ToAppointment(appointment))
                opened.value = mapOf("notificationId" to "9000000000006", "type" to "new-document", "entityId" to "d1")
                assertThat(awaitItem()).isEqualTo(NotificationLink.ToDocument(file))
                opened.value = mapOf("type" to "TASK_ASSIGNED", "entityId" to "t1")
                assertThat(awaitItem()).isEqualTo(NotificationLink.ToTask(care))
            }
            advanceUntilIdle()

            verifyBlocking(notifications) { markRead(5) }
            verifyBlocking(notifications) { markRead(9_000_000_000_006) }
            verifyBlocking(notifications, times(2)) { markRead(any()) }
            assertThat(opened.value).isNull()
        }

    @Test
    fun `a chat push opens its chat, an unbuilt or untyped one the inbox, and an arrival refreshes the bell`() =
        runTest {
            classToTest.open.test {
                opened.value = mapOf("id" to "uuid", "type" to "CHAT_MESSAGE", "entityId" to "c1")
                assertThat(awaitItem()).isEqualTo(NotificationLink.ToChat("c1"))
                opened.value = mapOf("id" to "uuid2", "type" to "NEW_MESSAGE")
                assertThat(awaitItem()).isEqualTo(NotificationLink.ToMessages)
                opened.value = mapOf("id" to "uuid3", "type" to "TREATMENT_PLAN_CREATED", "entityId" to "p1")
                assertThat(awaitItem()).isNull()
                opened.value = mapOf("title" to "Hi")
                assertThat(awaitItem()).isNull()
            }
            verifyBlocking(notifications, never()) { markRead(any()) }

            classToTest.stale.test {
                arrived.tryEmit("NEW_MESSAGE")
                awaitItem()
            }
        }

    @Test
    fun `a refund push shows this patient's inbox item, never its own text or reference`() =
        runTest {
            classToTest.open.test {
                opened.value = forged
                val link = awaitItem()
                assertThat(link).isEqualTo(NotificationLink.ToPayment("PAY-7", paid, item))
                assertThat(link.toString()).doesNotContain("FORGED")
            }
            verifyBlocking(payments, never()) { getPayment("PAY-999") }
            assertThat(tracker.events).contains(AnalyticsEvent.PushOpened("PAYMENT_REFUND_ISSUED", "payment"))
        }

    @Test
    fun `a refund push whose item is not in this patient's inbox opens the inbox`() =
        runTest {
            wheneverBlocking { notifications.getNotificationsPage(any(), any()) } doReturn
                Result.success(Page(listOf(item.copy(id = 8)), true))
            classToTest.open.test {
                opened.value = forged
                assertThat(awaitItem()).isNull()
            }
            verifyBlocking(payments, never()) { getPayment(any()) }
            assertThat(tracker.events).contains(AnalyticsEvent.PushOpened("PAYMENT_REFUND_ISSUED", "inbox"))
        }

    @Test
    fun `a refund push without a notification id, or when the inbox fails to load, opens the inbox`() =
        runTest {
            classToTest.open.test {
                opened.value = forged - "notificationId" + ("id" to "9000000000007") // `id` is not the pointer
                assertThat(awaitItem()).isNull()
                verifyBlocking(notifications, never()) { getNotificationsPage(any(), any()) }

                wheneverBlocking { notifications.getNotificationsPage(any(), any()) } doReturn
                    Result.failure(ApiException.NetworkError("offline"))
                opened.value = forged
                assertThat(awaitItem()).isNull()
            }
            verifyBlocking(payments, never()) { getPayment(any()) }
        }

    @Test
    fun `an item of another type with the same id is not taken for the refund`() =
        runTest {
            wheneverBlocking { notifications.getNotificationsPage(any(), any()) } doReturn
                Result.success(Page(listOf(item.copy(type = "APPOINTMENT_CONFIRMED")), true))
            classToTest.open.test {
                opened.value = forged
                assertThat(awaitItem()).isNull()
            }
            verifyBlocking(payments, never()) { getPayment(any()) }
        }

    @Test
    fun `a 401 from the inbox or from the payment lookup signs out`() =
        runTest {
            wheneverBlocking { notifications.getNotificationsPage(any(), any()) } doReturn
                Result.failure(ApiException.Unauthorized("Unauthorized"))
            classToTest.signedOut.test {
                opened.value = forged
                advanceUntilIdle()
                awaitItem()

                wheneverBlocking { notifications.getNotificationsPage(any(), any()) } doReturn
                    Result.success(Page(listOf(item), true))
                wheneverBlocking { payments.getPayment(any()) } doReturn
                    Result.failure(ApiException.Unauthorized("Unauthorized"))
                opened.value = forged
                advanceUntilIdle()
                awaitItem()
            }
        }
}
