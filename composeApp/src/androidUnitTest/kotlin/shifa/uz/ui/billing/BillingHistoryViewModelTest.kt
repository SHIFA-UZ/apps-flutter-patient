package shifa.uz.ui.billing

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.wheneverBlocking
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.errorNetworkConnection
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.RecordingTracker
import shifa.uz.data.api.NETWORK_ERROR
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.Page
import shifa.uz.data.model.Payment
import shifa.uz.data.payments.PaymentsRepository

@OptIn(ExperimentalCoroutinesApi::class)
class BillingHistoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mock<PaymentsRepository>()
    private val tracker = RecordingTracker()
    private val classToTest by lazy { BillingHistoryViewModel(repository, tracker) }
    private val state get() = classToTest.state.value

    /** The ViewModel is lazy: create it (its init loads page 0) and let that load finish. */
    private fun TestScope.open() {
        classToTest
        advanceUntilIdle()
    }

    private fun payment(
        ref: String,
        paidOn: String? = "2026-12-01",
    ) = Payment(ref = ref, status = Payment.PAID, amountMinor = 100, currency = "UZS", paidOn = paidOn)

    private val first = listOf(payment("PAY-3"), payment("PAY-2"))
    private val network = Result.failure<Page<Payment>>(ApiException.NetworkError(NETWORK_ERROR))

    private fun stub(
        page: Int,
        filter: String,
        result: Result<Page<Payment>>,
    ) = wheneverBlocking { repository.getPayments(eq(page), eq(filter), any()) } doReturn result

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        stub(0, "ALL", Result.success(Page(first, false)))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the first page loads and is tracked once, a refresh is not`() =
        runTest {
            classToTest
            assertThat(state.isLoading).isTrue()
            advanceUntilIdle()
            classToTest.refresh()
            advanceUntilIdle()

            assertThat(state.payments).isEqualTo(first)
            assertThat(state.hasMore).isTrue()
            assertThat(state.isLoading).isFalse()
            assertThat(tracker.events).containsExactly(AnalyticsEvent.BillingHistoryViewed(2, true))
            verifyBlocking(repository, times(2)) { getPayments(eq(0), eq("ALL"), any()) }
        }

    @Test
    fun `a chip reloads from the first page with its filter and shows the skeleton`() =
        runTest {
            val refund = listOf(payment("PAY-1").copy(status = Payment.REFUNDED))
            stub(0, "REFUNDS", Result.success(Page(refund, true)))
            stub(1, "ALL", Result.success(Page(listOf(payment("PAY-1")), false)))
            open()
            classToTest.loadMore()
            advanceUntilIdle()
            assertThat(state.page).isEqualTo(1)

            classToTest.select(BillingFilter.Refunds)
            assertThat(state.payments).isNull()
            assertThat(state.isLoading).isTrue()
            advanceUntilIdle()

            assertThat(state.filter).isEqualTo(BillingFilter.Refunds)
            assertThat(state.payments).isEqualTo(refund)
            assertThat(state.page).isEqualTo(0)
            assertThat(state.hasMore).isFalse()
            assertThat(tracker.events).contains(AnalyticsEvent.BillingFilterSelected("refunds"))
            classToTest.select(BillingFilter.Refunds) // the current chip: nothing
            advanceUntilIdle()
            verifyBlocking(repository, times(1)) { getPayments(eq(0), eq("REFUNDS"), any()) }
        }

    @Test
    fun `a page on its way for the old chip is dropped`() =
        runTest {
            open()
            val gate = CompletableDeferred<Unit>()
            wheneverBlocking { repository.getPayments(eq(1), eq("ALL"), any()) } doSuspendableAnswer {
                gate.await()
                Result.success(Page(listOf(payment("PAY-1")), true))
            }
            stub(0, "PAYMENTS", Result.success(Page(emptyList(), true)))
            classToTest.loadMore()
            runCurrent()
            classToTest.select(BillingFilter.Payments)
            gate.complete(Unit)
            advanceUntilIdle()

            assertThat(state.payments).isEmpty()
            assertThat(state.isLoadingMore).isFalse()
        }

    @Test
    fun `a chip tapped while the first page still loads loads that chip's page`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            wheneverBlocking { repository.getPayments(eq(0), eq("ALL"), any()) } doSuspendableAnswer {
                gate.await()
                Result.success(Page(first, false))
            }
            val refund = listOf(payment("PAY-1").copy(status = Payment.REFUNDED))
            stub(0, "REFUNDS", Result.success(Page(refund, true)))
            classToTest
            runCurrent()

            classToTest.select(BillingFilter.Refunds)
            advanceUntilIdle()
            gate.complete(Unit) // the old chip's answer comes late and must not land
            advanceUntilIdle()

            verifyBlocking(repository) { getPayments(eq(0), eq("REFUNDS"), any()) }
            assertThat(state.payments).isEqualTo(refund)
            assertThat(state.isLoading).isFalse()
        }

    @Test
    fun `the next page is appended once, without repeating a ref, until the last one`() =
        runTest {
            stub(1, "ALL", Result.success(Page(listOf(payment("PAY-2"), payment("PAY-1")), true)))
            open()

            classToTest.loadMore()
            advanceUntilIdle()
            classToTest.loadMore() // last page reached: nothing
            advanceUntilIdle()

            assertThat(state.payments!!.map { it.ref }).containsExactly("PAY-3", "PAY-2", "PAY-1").inOrder()
            assertThat(state.page).isEqualTo(1)
            assertThat(state.hasMore).isFalse()
            verifyBlocking(repository, times(1)) { getPayments(eq(1), eq("ALL"), any()) }
        }

    @Test
    fun `a failed next page stops the paging and shows the error`() =
        runTest {
            stub(1, "ALL", network)
            open()

            classToTest.loadMore()
            advanceUntilIdle()

            assertThat(state.payments).isEqualTo(first)
            assertThat(state.hasMore).isFalse()
            assertThat(state.isLoadingMore).isFalse()
            assertThat(state.error).isEqualTo(Res.string.errorNetworkConnection)
            assertThat(tracker.events).contains(AnalyticsEvent.BillingHistoryFailed("network"))
        }

    @Test
    fun `a failed refresh keeps the list and stops the paging until a refresh succeeds`() =
        runTest {
            open()
            stub(0, "ALL", network)
            classToTest.refresh()
            advanceUntilIdle()

            assertThat(state.payments).isEqualTo(first)
            assertThat(state.hasMore).isFalse()
            assertThat(state.error).isEqualTo(Res.string.errorNetworkConnection)
            classToTest.loadMore()
            advanceUntilIdle()
            verifyBlocking(repository, times(0)) { getPayments(eq(1), any(), any()) }

            stub(0, "ALL", Result.success(Page(first, false)))
            classToTest.refresh()
            advanceUntilIdle()
            assertThat(state.hasMore).isTrue()
            assertThat(state.error).isNull()
        }

    @Test
    fun `a missing route says not available, with no error and no paging`() =
        runTest {
            stub(0, "ALL", Result.failure(ApiException.NotFound("Not found")))
            open()

            assertThat(state.unavailable).isTrue()
            assertThat(state.payments).isEmpty()
            assertThat(state.error).isNull()
            assertThat(state.hasMore).isFalse()
            assertThat(state.isLoading).isFalse()
            assertThat(tracker.events).containsExactly(AnalyticsEvent.BillingHistoryFailed("not_found"))

            // A later failure replaces the text with the error and Retry.
            stub(0, "ALL", network)
            classToTest.refresh()
            advanceUntilIdle()
            assertThat(state.unavailable).isFalse()
            assertThat(state.payments).isNull()
            assertThat(state.error).isEqualTo(Res.string.errorNetworkConnection)
        }

    @Test
    fun `a failed first load shows the error, and a refresh loads`() =
        runTest {
            stub(0, "ALL", network)
            open()

            assertThat(state.payments).isNull()
            assertThat(state.isLoading).isFalse()
            assertThat(state.error).isEqualTo(Res.string.errorNetworkConnection)

            stub(0, "ALL", Result.success(Page(first, true)))
            classToTest.refresh()
            assertThat(state.error).isNull() // Retry drops the old error while it loads
            assertThat(state.isLoading).isTrue()
            advanceUntilIdle()
            assertThat(state.payments).isEqualTo(first)
            assertThat(state.error).isNull()
        }

    @Test
    fun `a 401 signs out, from the first page and from the next one`() =
        runTest {
            val unauthorized = Result.failure<Page<Payment>>(ApiException.Unauthorized("Unauthorized"))
            stub(0, "ALL", unauthorized)
            classToTest.signedOut.test {
                advanceUntilIdle()
                awaitItem()

                stub(0, "ALL", Result.success(Page(first, false)))
                stub(1, "ALL", unauthorized)
                classToTest.refresh()
                advanceUntilIdle()
                classToTest.loadMore()
                advanceUntilIdle()
                awaitItem()
            }
        }

    @Test
    fun `rows are grouped by the month of the server's date, and a row without one stays in place`() {
        val dec = payment("PAY-3", "2026-12-01")
        val nov = payment("PAY-2", "2026-11-30")
        val none = payment("PAY-1", null)

        assertThat(BillingHistoryUiState(listOf(dec, nov, none)).groups)
            .containsExactly(LocalDate(2026, 12, 1) to listOf(dec), LocalDate(2026, 11, 1) to listOf(nov, none))
            .inOrder()
    }
}
