package shifa.uz.ui.debug

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.Instant
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.wheneverBlocking
import shifa.uz.data.bookings.BookingsRepository
import shifa.uz.data.chat.ChatRepository
import shifa.uz.data.debug.Backend
import shifa.uz.data.documents.DocumentsRepository
import shifa.uz.data.model.AppNotification
import shifa.uz.data.model.Appointment
import shifa.uz.data.model.Page
import shifa.uz.data.model.PatientDocument
import shifa.uz.data.model.PatientProfile
import shifa.uz.data.model.RemoteCareTask
import shifa.uz.data.notifications.NotificationsRepository
import shifa.uz.data.profile.ProfileRepository
import shifa.uz.data.tasks.TasksRepository

@OptIn(ExperimentalCoroutinesApi::class)
class DebugViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val bookings = mock<BookingsRepository>()
    private val tasks = mock<TasksRepository>()
    private val documents = mock<DocumentsRepository>()
    private val chat = mock<ChatRepository>()
    private val now = Instant.parse("2026-10-11T09:00:00Z")
    private var demo: Boolean? = null
    private var resets = 0
    private var backend: Backend? = null
    private var signOuts = 0
    private val signedOut = CompletableDeferred<Unit>()
    private val profile = mock<ProfileRepository>()
    private val notifications = mock<NotificationsRepository>()
    private val refundItem =
        AppNotification.fromPush(
            mapOf(
                "type" to "PAYMENT_REFUND_ISSUED",
                "notificationId" to "7",
                "title" to "Refund issued",
                "message" to "m",
                "paymentRef" to "PAY-7",
                "appointmentId" to "next",
                "createdAt" to "2026-10-10T09:00:00Z",
            ),
        )

    private val classToTest by lazy {
        DebugViewModel(
            bookings,
            tasks,
            documents,
            chat,
            profile,
            notifications,
            MutableStateFlow(true),
            setDemo = { demo = it },
            resetDemo = { resets++ },
            backend = MutableStateFlow(Backend.Production),
            setBackend = { backend = it },
            signOut = {
                signedOut.await()
                signOuts++
            },
            clock = { now },
            recentEvents = MutableStateFlow(listOf("analytics_opted_in")),
        )
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        wheneverBlocking { bookings.getAppointments() } doReturn
            Result.success(
                listOf(
                    Appointment("past", startAt = "2026-10-01T09:00:00Z", status = "COMPLETED"),
                    Appointment("later", startAt = "2026-10-20T09:00:00Z"),
                    Appointment("next", startAt = "2026-10-12T09:00:00Z", status = "REQUESTED"),
                    Appointment("cancelled", startAt = "2026-10-11T12:00:00Z", status = "CANCELLED"),
                ),
            )
        wheneverBlocking { tasks.getMyTasks() } doReturn
            Result.success(
                listOf(
                    RemoteCareTask("done", startDate = "2026-10-01", status = "COMPLETED"),
                    RemoteCareTask("open", startDate = "2026-10-01"),
                ),
            )
        wheneverBlocking { documents.getDocuments() } doReturn Result.success(listOf(PatientDocument("d1")))
        wheneverBlocking { chat.conversations() } doReturn Result.failure(Exception())
        wheneverBlocking { notifications.getNotificationsPage(any(), any()) } doReturn
            Result.success(
                Page(
                    listOf(
                        AppNotification.fromPush(mapOf("type" to "NEW_DOCUMENT", "notificationId" to "9")),
                        refundItem,
                        AppNotification.fromPush(
                            mapOf("type" to "PAYMENT_REFUND_ISSUED", "notificationId" to "6", "paymentRef" to "PAY-6"),
                        ),
                    ),
                    last = true,
                ),
            )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `switching the backend signs out first, then points the app at development`() =
        runTest {
            classToTest.state.test {
                awaitItem()
                advanceUntilIdle()
                assertThat(expectMostRecentItem().development).isFalse()
            }

            classToTest.onDevelopmentChange(true)
            advanceUntilIdle()
            // Not switched while the sign-out (P7 "" on the old backend) is still running.
            assertThat(backend).isNull()

            signedOut.complete(Unit)
            advanceUntilIdle()
            assertThat(signOuts).isEqualTo(1)
            assertThat(backend).isEqualTo(Backend.Development)
        }

    @Test
    fun `fake pushes link the next open visit, an open task and the first document, without a notification id`() =
        runTest {
            classToTest.state.test {
                awaitItem()
                advanceUntilIdle()
                val state = expectMostRecentItem()

                assertThat(state.demo).isTrue()
                assertThat(state.appointmentId).isEqualTo("next")
                assertThat(state.taskId).isEqualTo("open")
                assertThat(state.documentId).isEqualTo("d1")
                assertThat(state.chatId).isNull()
                val chatPush = state.pushes.single { it.type == "NEW_MESSAGE" }.data
                assertThat(chatPush).doesNotContainKey("chatId")
                assertThat(state.pushes.first().data).containsExactly(
                    "type",
                    "APPOINTMENT_CONFIRMED",
                    "title",
                    "Appointment confirmed",
                    "message",
                    "Your visit is confirmed.",
                    "appointmentId",
                    "next",
                )
            }
        }

    @Test
    fun `the switch sets demo mode, reset reseeds, and a blocked push says why`() =
        runTest {
            classToTest.onDemoChange(false)
            assertThat(demo).isFalse()

            classToTest.resetDemoData()
            advanceUntilIdle()
            assertThat(resets).isEqualTo(1)
            assertThat(classToTest.state.value.noticeIsError).isFalse()

            classToTest.onPushed(false)
            assertThat(classToTest.state.value.noticeIsError).isTrue()
        }

    @Test
    fun `the analytics id and the session's events show`() =
        runTest {
            wheneverBlocking { profile.getProfile() } doReturn Result.success(PatientProfile(id = " 42 "))
            classToTest
            advanceUntilIdle()

            assertThat(classToTest.state.value.analyticsId).isEqualTo("patient_42")
            assertThat(classToTest.state.value.analyticsEvents).containsExactly("analytics_opted_in")
        }

    @Test
    fun `the refund push copies the newest refund item of the inbox`() =
        runTest {
            classToTest
            advanceUntilIdle()

            val state = classToTest.state.value
            assertThat(state.refund?.id).isEqualTo(7L)
            assertThat(state.pushes.single { it.type == "PAYMENT_REFUND_ISSUED" }.data).containsExactly(
                "type",
                "PAYMENT_REFUND_ISSUED",
                "title",
                "Refund issued",
                "message",
                "m",
                "paymentRef",
                "PAY-7",
                "notificationId",
                "7",
                "id",
                "7",
                "appointmentId",
                "next",
                "createdAt",
                "2026-10-10T09:00:00Z",
                "appointmentStartAt",
                "2026-10-12T09:00:00Z",
            )
        }

    @Test
    fun `with no refund in the inbox the refund push has no notification id`() =
        runTest {
            wheneverBlocking { notifications.getNotificationsPage(any(), any()) } doReturn
                Result.success(Page(emptyList(), last = true))
            classToTest
            advanceUntilIdle()

            val push = classToTest.state.value.pushes.single { it.type == "PAYMENT_REFUND_ISSUED" }
            assertThat(push.data).doesNotContainKey("notificationId")
        }
}
