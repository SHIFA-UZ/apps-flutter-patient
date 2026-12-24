package shifa.uz.ui.bookings

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.Instant
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.wheneverBlocking
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.paymentExpiredSlotReleased
import shifa.composeapp.generated.resources.paymentRefundSlotTaken
import shifa.composeapp.generated.resources.paymentStillPendingConfirmBooking
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.PaymentReports
import shifa.uz.data.analytics.RecordingTracker
import shifa.uz.data.api.toUserMessage
import shifa.uz.data.bookings.BookingsRepository
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.Appointment
import shifa.uz.data.model.PaymentCheckout
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val bookings = mock<BookingsRepository>()
    private val tracker = RecordingTracker()
    private val now = Instant.parse("2026-09-28T09:00:00Z")
    private val held =
        Appointment(
            id = "50",
            status = Appointment.PENDING_PAYMENT,
            paymentStatus = "PENDING",
            holdExpiresAt = "2026-09-28T09:15:00Z",
            payment = PaymentCheckout("880", "CLICK", "https://pay/880"),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        PaymentReports.clearForTests()
        wheneverBlocking { bookings.getAppointment("50") } doReturn Result.success(held.copy(payment = null))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the provider's success redirect is tracked as a redirect, not as a button tap`() =
        runTest {
            wheneverBlocking { bookings.getAppointment("50") } doReturn
                Result.success(held.copy(status = "CONFIRMED", paymentStatus = Appointment.PAID, payment = null))
            val classToTest = PaymentViewModel(held, bookings, tracker) { now }
            classToTest.done.test {
                classToTest.onRedirect("success")
                awaitItem()
            }

            assertThat(classToTest.state.value.providerSaidPaid).isTrue() // Back no longer cancels the booking
            assertThat(tracker.events.map { it.name })
                .containsExactly("payment_redirect_seen", "payment_completed")
                .inOrder()
            assertThat(tracker.events.filterIsInstance<AnalyticsEvent.PaymentCompleted>().single().via)
                .isEqualTo("redirect")
        }

    @Test
    fun `a check that cannot reach the backend shows that error, not still pending`() =
        runTest {
            wheneverBlocking { bookings.getAppointment("50") } doReturn Result.failure(ApiException.NetworkError(""))
            val classToTest = PaymentViewModel(held, bookings, tracker) { now }
            classToTest.check()
            runCurrent()

            assertThat(classToTest.state.value.notice).isEqualTo(ApiException.NetworkError("").toUserMessage())
            assertThat(tracker.events.map { it.name }).doesNotContain("payment_still_pending_shown")

            // PAID ends the page's polling, or runTest would wait on it forever.
            wheneverBlocking { bookings.getAppointment("50") } doReturn
                Result.success(held.copy(status = "CONFIRMED", paymentStatus = Appointment.PAID, payment = null))
            advanceTimeBy(3_100)
        }

    @Test
    fun `the page tracks a check, the poll that confirms, and a dead booking`() =
        runTest {
            val classToTest = PaymentViewModel(held, bookings, tracker) { now }
            classToTest.check()
            runCurrent()
            wheneverBlocking { bookings.getAppointment("50") } doReturn
                Result.success(held.copy(status = "CONFIRMED", paymentStatus = Appointment.PAID, payment = null))
            classToTest.done.test {
                advanceTimeBy(3_100)
                awaitItem()
            }

            assertThat(tracker.events.take(2))
                .containsExactly(
                    AnalyticsEvent.PaymentCheckTapped("pending", secondsOpen = 0),
                    AnalyticsEvent.PaymentStillPendingShown,
                ).inOrder()
            val paid = tracker.events.filterIsInstance<AnalyticsEvent.PaymentCompleted>().single()
            assertThat(paid.via).isEqualTo("poll")
            assertThat(paid.provider).isEqualTo("click")
            assertThat(paid.userProperties).containsEntry("has_paid", true)

            tracker.events.clear()
            wheneverBlocking { bookings.getAppointment("50") } doReturn
                Result.success(held.copy(status = Appointment.EXPIRED, paymentStatus = "FAILED"))
            val expired = PaymentViewModel(held, bookings, tracker) { now }
            expired.done.test {
                advanceTimeBy(3_100)
                awaitItem()
            }
            assertThat(tracker.events).containsExactly(AnalyticsEvent.PaymentFailed("expired", "click", 0))
        }

    @Test
    fun `a booking refunded before the next poll ends the polling and is handed on`() =
        runTest {
            val refunded = held.copy(status = "CONFIRMED", paymentStatus = Appointment.REFUNDED, payment = null)
            wheneverBlocking { bookings.getAppointment("50") } doReturn Result.success(refunded)
            val classToTest = PaymentViewModel(held, bookings, tracker) { now }
            classToTest.done.test {
                advanceTimeBy(3_100)
                assertThat(awaitItem().isRefunded).isTrue()
            }
            advanceTimeBy(10_000)

            verifyBlocking(bookings, times(1)) { getAppointment("50") }
            assertThat(tracker.events.filterIsInstance<AnalyticsEvent.PaymentCompleted>()).isEmpty()
            assertThat(tracker.events.filterIsInstance<AnalyticsEvent.PaymentFailed>()).isEmpty()
            assertThat(classToTest.state.value.failure).isNull()
        }

    @Test
    fun `a refunded booking closes the page whatever its status, and shows no failure`() {
        listOf("CONFIRMED", Appointment.EXPIRED, Appointment.PAYMENT_FAILED).forEach {
            val refunded = held.copy(status = it, paymentStatus = Appointment.REFUNDED)
            assertThat(refunded.closesCheckout).isTrue()
            assertThat(PaymentUiState(refunded, now).failure).isNull()
        }
        assertThat(held.copy(status = Appointment.EXPIRED, paymentStatus = "FAILED").closesCheckout).isFalse()
        assertThat(held.copy(status = Appointment.EXPIRED, paymentStatus = Appointment.PAID).closesCheckout).isFalse()
        assertThat(held.copy(status = "CONFIRMED", paymentStatus = Appointment.PAID).closesCheckout).isTrue()
    }

    @Test
    fun `once refunded, a late pending answer of an overlapping check is ignored`() =
        runTest {
            val late = CompletableDeferred<Result<Appointment>>()
            val refunded = held.copy(status = "CONFIRMED", paymentStatus = Appointment.REFUNDED, payment = null)
            wheneverBlocking { bookings.getAppointment("50") }
                .doSuspendableAnswer { late.await() }
                .thenReturn(Result.success(refunded))
            val classToTest = PaymentViewModel(held, bookings, tracker) { now }
            classToTest.check() // its answer is on its way
            runCurrent()
            classToTest.done.test {
                advanceTimeBy(3_100) // the poll sees the refund
                awaitItem()
            }
            late.complete(Result.success(held.copy(payment = null)))
            runCurrent()

            assertThat(classToTest.state.value.appointment.isRefunded).isTrue()
            assertThat(classToTest.state.value.notice).isNull()
            assertThat(tracker.events).contains(AnalyticsEvent.PaymentCheckTapped("refunded", secondsOpen = 0))
        }

    @Test
    fun `a poll already waiting sends nothing once a check found the booking final`() =
        runTest {
            wheneverBlocking { bookings.getAppointment("50") } doReturn
                Result.success(held.copy(status = "CONFIRMED", paymentStatus = Appointment.PAID, payment = null))
            val classToTest = PaymentViewModel(held, bookings, tracker) { now }
            classToTest.check()
            runCurrent()
            advanceTimeBy(10_000)

            verifyBlocking(bookings, times(1)) { getAppointment("50") }
        }

    @Test
    fun `it polls until the backend says PAID, keeping the checkout and the countdown`() =
        runTest {
            val classToTest = PaymentViewModel(held, bookings, tracker) { now }
            assertThat(classToTest.state.value.holdLeft).isEqualTo(15.minutes)

            classToTest.check()
            runCurrent()
            assertThat(classToTest.state.value.notice).isEqualTo(Res.string.paymentStillPendingConfirmBooking)
            assertThat(classToTest.state.value.checkoutUrl).isEqualTo("https://pay/880")

            wheneverBlocking { bookings.getAppointment("50") } doReturn
                Result.success(held.copy(status = "CONFIRMED", paymentStatus = Appointment.PAID, payment = null))
            classToTest.done.test {
                advanceTimeBy(3_100)
                assertThat(awaitItem().isPaid).isTrue()
            }
        }

    @Test
    fun `an expired hold says the slot is gone, and a late payment says it's refunded`() =
        runTest {
            wheneverBlocking { bookings.getAppointment("50") } doReturn
                Result.success(held.copy(status = Appointment.EXPIRED, paymentStatus = "FAILED"))
            val classToTest = PaymentViewModel(held, bookings, tracker) { now }
            classToTest.done.test {
                advanceTimeBy(3_100)
                awaitItem()
            }
            assertThat(classToTest.state.value.failure).isEqualTo(Res.string.paymentExpiredSlotReleased)

            val late =
                PaymentUiState(
                    held.copy(status = Appointment.EXPIRED, paymentStatus = "PAID", refundRequired = true),
                    now,
                )
            assertThat(late.failure).isEqualTo(Res.string.paymentRefundSlotTaken)
        }
}
