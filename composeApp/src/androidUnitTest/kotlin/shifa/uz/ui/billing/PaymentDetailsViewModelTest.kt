package shifa.uz.ui.billing

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.errorNetworkConnection
import shifa.composeapp.generated.resources.errorSomethingWentWrong
import shifa.composeapp.generated.resources.paymentCompleted
import shifa.composeapp.generated.resources.paymentRowFailed
import shifa.composeapp.generated.resources.paymentStatusRefundPending
import shifa.composeapp.generated.resources.paymentStatusRefunded
import shifa.composeapp.generated.resources.receiptSaved
import shifa.composeapp.generated.resources.receiptUnsupported
import shifa.composeapp.generated.resources.refundBannerCard
import shifa.composeapp.generated.resources.refundBannerClinic
import shifa.composeapp.generated.resources.refundBannerOnItsWay
import shifa.composeapp.generated.resources.refundByClinic
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.RecordingTracker
import shifa.uz.data.api.NETWORK_ERROR
import shifa.uz.data.api.toUserMessage
import shifa.uz.data.bookings.BookingsRepository
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.Appointment
import shifa.uz.data.model.Payment
import shifa.uz.data.model.PaymentReceipt
import shifa.uz.data.model.PaymentRefund
import shifa.uz.data.payments.PaymentsRepository
import shifa.uz.ui.widgets.ShifaBannerType

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentDetailsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val payments = mock<PaymentsRepository>()
    private val bookings = mock<BookingsRepository>()
    private val tracker = RecordingTracker()
    private val visit = Appointment(id = "9105", doctorName = "Aziza Karimova")
    private val paid =
        Payment(
            ref = "PAY-7",
            status = Payment.PAID,
            channel = Payment.CLINIC,
            amountMinor = 15_000_000,
            currency = "UZS",
            paidOn = "2026-12-12",
            clinicMethod = "CASH",
            appointmentId = 9105L,
            receipt = PaymentReceipt(Payment.RECEIPT_FILE),
        )
    private val pdf = "%PDF-1.4".encodeToByteArray()
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private lateinit var classToTest: PaymentDetailsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        wheneverBlocking { payments.getPayment("PAY-7") } doReturn Result.success(paid)
        wheneverBlocking { bookings.getAppointment("9105") } doReturn Result.success(visit)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun create() {
        classToTest = PaymentDetailsViewModel("PAY-7", "billing_history", payments, bookings, tracker)
    }

    private val state get() = classToTest.state.value

    private fun TestScope.loaded(payment: Payment = paid) {
        wheneverBlocking { payments.getPayment("PAY-7") } doReturn Result.success(payment)
        create()
        advanceUntilIdle()
    }

    private val opened = mutableListOf<String>()
    private var openResult = Result.success(Unit)

    private fun openFile(saved: String) = openResult.also { opened += saved }

    private fun TestScope.receiptOf(
        bytes: ByteArray,
        save: (String, ByteArray) -> Result<String>,
    ) {
        wheneverBlocking { payments.getReceipt("PAY-7") } doReturn Result.success(bytes)
        classToTest.receipt(save, ::openFile)
        advanceUntilIdle()
    }

    private fun refund(
        status: String? = Payment.REFUND_DONE,
        route: String? = Payment.ROUTE_CLINIC,
        currency: String? = "UZS",
        day: String? = "2026-12-14",
    ) = PaymentRefund(3_000_000, currency, route, status, day)

    @Test
    fun `the payment loads by its ref, then its appointment`() =
        runTest {
            create()
            assertThat(state.isLoading).isTrue()
            advanceUntilIdle()

            assertThat(state.isLoading).isFalse()
            assertThat(state.payment).isEqualTo(paid)
            assertThat(state.appointment).isEqualTo(visit)
            assertThat(state.error).isNull()
        }

    @Test
    fun `a deleted appointment or no appointment id leaves the section out`() =
        runTest {
            wheneverBlocking { bookings.getAppointment("9105") } doReturn
                Result.failure(ApiException.NotFound("Appointment not found"))
            loaded()
            assertThat(state.payment).isEqualTo(paid)
            assertThat(state.appointment).isNull()
            assertThat(state.error).isNull()

            loaded(paid.copy(appointmentId = null))
            assertThat(state.appointment).isNull()
            verifyBlocking(bookings, times(1)) { getAppointment(any()) }
        }

    @Test
    fun `the appointment is asked by the payment's numeric id as text`() =
        runTest {
            loaded()

            verifyBlocking(bookings) { getAppointment("9105") }
        }

    @Test
    fun `an unknown ref says not found, another failure shows the error and Retry loads`() =
        runTest {
            wheneverBlocking { payments.getPayment("PAY-7") } doReturn
                Result.failure(ApiException.NotFound("Payment not found"))
            create()
            advanceUntilIdle()
            assertThat(state.notFound).isTrue()
            assertThat(state.error).isNull()

            wheneverBlocking { payments.getPayment("PAY-7") } doReturn
                Result.failure(ApiException.NetworkError(NETWORK_ERROR))
            classToTest.load()
            advanceUntilIdle()
            assertThat(state.notFound).isFalse()
            assertThat(state.error).isEqualTo(Res.string.errorNetworkConnection)

            wheneverBlocking { payments.getPayment("PAY-7") } doReturn Result.success(paid)
            classToTest.load()
            advanceUntilIdle()
            assertThat(state.payment).isEqualTo(paid)
            assertThat(state.error).isNull()
            assertThat(tracker.events.filterIsInstance<AnalyticsEvent.PaymentDetailsFailed>())
                .containsExactly(
                    AnalyticsEvent.PaymentDetailsFailed("not_found"),
                    AnalyticsEvent.PaymentDetailsFailed("network"),
                )
        }

    @Test
    fun `a 401 signs out, from the payment, from its appointment and from the receipt`() =
        runTest {
            val unauthorized = Result.failure<Nothing>(ApiException.Unauthorized("Unauthorized"))
            wheneverBlocking { payments.getPayment("PAY-7") } doReturn unauthorized
            create()
            classToTest.signedOut.test {
                advanceUntilIdle()
                awaitItem()
            }

            wheneverBlocking { payments.getPayment("PAY-7") } doReturn Result.success(paid)
            wheneverBlocking { bookings.getAppointment("9105") } doReturn unauthorized
            create()
            classToTest.signedOut.test {
                advanceUntilIdle()
                awaitItem()
            }

            wheneverBlocking { bookings.getAppointment("9105") } doReturn Result.success(visit)
            create()
            advanceUntilIdle()
            wheneverBlocking { payments.getReceipt("PAY-7") } doReturn unauthorized
            classToTest.signedOut.test {
                classToTest.receipt({ name, _ -> Result.success(name) }, ::openFile)
                advanceUntilIdle()
                awaitItem()
            }
            assertThat(state.error).isEqualTo(ApiException.Unauthorized("Unauthorized").toUserMessage())
        }

    @Test
    fun `viewed is tracked once, with a bucket and no reference`() =
        runTest {
            create()
            classToTest.load() // a second tap while the first load runs
            advanceUntilIdle()

            val viewed = tracker.events.filterIsInstance<AnalyticsEvent.PaymentDetailsViewed>().single()
            assertThat(viewed).isEqualTo(
                AnalyticsEvent.PaymentDetailsViewed(
                    "paid",
                    "clinic",
                    null,
                    "150k-500k",
                    "UZS",
                    false,
                    true,
                    "billing_history",
                ),
            )
            assertThat(viewed.properties).containsKey("amount_bucket")
            assertThat(viewed.properties.values).containsNoneOf("PAY-7", "#PAY-7", 15_000_000L, "150\u00A0000 UZS")
        }

    @Test
    fun `a PDF, a JPEG and a PNG receipt are saved under the payment's name, with the notice`() =
        runTest {
            val names = mutableListOf<String>()

            listOf(pdf, jpeg, png).forEach { bytes ->
                loaded() // a new opening: one save each
                receiptOf(bytes) { name, saved ->
                    assertThat(saved).isEqualTo(bytes)
                    Result.success(name).also { names += name }
                }
                assertThat(state.notice).isEqualTo(Res.string.receiptSaved)
                assertThat(state.error).isNull()
                assertThat(state.savedReceipt).isEqualTo(names.last())
            }

            assertThat(names).containsExactly("receipt-PAY-7.pdf", "receipt-PAY-7.jpg", "receipt-PAY-7.png").inOrder()
            assertThat(tracker.events.filterIsInstance<AnalyticsEvent.PaymentReceiptSaved>()).containsExactly(
                AnalyticsEvent.PaymentReceiptSaved("pdf"),
                AnalyticsEvent.PaymentReceiptSaved("image"),
                AnalyticsEvent.PaymentReceiptSaved("image"),
            )
        }

    // The model keeps only the receipt's kind, so a declared "application/pdf" / "receipt.pdf" cannot reach the check.
    @Test
    fun `HTML, WebP and unknown bytes are not saved, whatever the declared type says`() =
        runTest {
            loaded()
            val webp = "RIFF\u0000\u0000\u0000\u0000WEBP".encodeToByteArray()
            var saves = 0

            listOf("<html></html>".encodeToByteArray(), webp, byteArrayOf(1, 2, 3)).forEach {
                receiptOf(it) { name, _ -> Result.success(name).also { saves++ } }
                assertThat(state.error).isEqualTo(Res.string.receiptUnsupported)
                assertThat(state.notice).isNull()
            }

            assertThat(saves).isEqualTo(0)
            assertThat(tracker.events.filterIsInstance<AnalyticsEvent.PaymentReceiptFailed>())
                .containsExactly(*Array(3) { AnalyticsEvent.PaymentReceiptFailed("unsupported") })
        }

    @Test
    fun `a receipt of another kind, or none, fetches nothing`() =
        runTest {
            listOf(PaymentReceipt("PROVIDER_LINK"), null).forEach {
                loaded(paid.copy(receipt = it))
                classToTest.receipt({ name, _ -> Result.success(name) }, ::openFile)
                advanceUntilIdle()
            }

            verifyBlocking(payments, never()) { getReceipt(any()) }
        }

    @Test
    fun `a receipt that fails to load or to save shows its error`() =
        runTest {
            loaded()
            wheneverBlocking { payments.getReceipt("PAY-7") } doReturn
                Result.failure(ApiException.NetworkError(NETWORK_ERROR))
            classToTest.receipt({ name, _ -> Result.success(name) }, ::openFile)
            advanceUntilIdle()
            assertThat(state.error).isEqualTo(Res.string.errorNetworkConnection) // offline says offline
            assertThat(state.isGettingReceipt).isFalse()

            receiptOf(pdf) { _, _ -> Result.failure(IllegalStateException()) }
            assertThat(state.error).isEqualTo(Res.string.errorSomethingWentWrong)
            assertThat(tracker.events.filterIsInstance<AnalyticsEvent.PaymentReceiptFailed>()).containsExactly(
                AnalyticsEvent.PaymentReceiptFailed("network"),
                AnalyticsEvent.PaymentReceiptFailed("save"),
            )
        }

    @Test
    fun `a second tap while the receipt loads does nothing`() =
        runTest {
            loaded()
            wheneverBlocking { payments.getReceipt("PAY-7") } doReturn Result.success(pdf)

            classToTest.receipt({ name, _ -> Result.success(name) }, ::openFile)
            assertThat(state.isGettingReceipt).isTrue()
            classToTest.receipt({ name, _ -> Result.success(name) }, ::openFile)
            advanceUntilIdle()

            verifyBlocking(payments, times(1)) { getReceipt("PAY-7") }
            assertThat(state.isGettingReceipt).isFalse()
        }

    @Test
    fun `the banner follows the status, refund due and the refund route`() {
        val app = paid.copy(channel = Payment.APP, clinicMethod = null, providerCode = "CLICK")

        fun Payment.shown() = banner("Click")?.let { Triple(it.text, it.args, it.type) }

        // 1
        assertThat(paid.copy(status = Payment.FAILED, refundDue = true).shown())
            .isEqualTo(Triple(Res.string.paymentRowFailed, emptyList<String>(), ShifaBannerType.Error))
        // 2, also over a refund already returned
        assertThat(paid.copy(status = Payment.PARTIALLY_REFUNDED, refundDue = true, refunds = listOf(refund())).shown())
            .isEqualTo(Triple(Res.string.refundByClinic, emptyList<String>(), ShifaBannerType.Warning))
        // 3
        assertThat(app.copy(status = Payment.REFUND_PENDING).shown())
            .isEqualTo(Triple(Res.string.refundBannerOnItsWay, listOf("Click"), ShifaBannerType.Warning))
        assertThat(paid.copy(refunds = listOf(refund(status = Payment.REFUND_IN_TRANSIT))).shown())
            .isEqualTo(Triple(Res.string.paymentStatusRefundPending, emptyList<String>(), ShifaBannerType.Warning))
        // 4: the newest refund decides
        assertThat(app.copy(refunds = listOf(refund(route = Payment.ROUTE_CARD), refund())).shown())
            .isEqualTo(Triple(Res.string.refundBannerClinic, emptyList<String>(), ShifaBannerType.Success))
        // 5
        assertThat(app.copy(refunds = listOf(refund(route = Payment.ROUTE_CARD))).shown())
            .isEqualTo(Triple(Res.string.refundBannerCard, listOf("Click"), ShifaBannerType.Success))
        // 6
        val refunded = Triple(Res.string.paymentStatusRefunded, emptyList<String>(), ShifaBannerType.Success)
        assertThat(paid.copy(refunds = listOf(refund(route = "WALLET"))).shown()).isEqualTo(refunded)
        assertThat(paid.copy(status = Payment.REFUNDED).shown()).isEqualTo(refunded)
        assertThat(paid.copy(status = Payment.PARTIALLY_REFUNDED).shown()).isEqualTo(refunded)
        // 7
        assertThat(paid.shown())
            .isEqualTo(Triple(Res.string.paymentCompleted, emptyList<String>(), ShifaBannerType.Success))
        // 8
        assertThat(paid.copy(status = "DISPUTED").shown()).isNull()
    }

    @Test
    fun `a refund shows its amount and the server's date, and only the amount without one`() {
        assertThat(refund().text()).isEqualTo("30\u00A0000 UZS · 14.12.2026")
        assertThat(refund(day = null).text()).isEqualTo("30\u00A0000 UZS")
        assertThat(refund(day = "2026-12-14T10:00:00Z").text()).isEqualTo("30\u00A0000 UZS")
    }

    @Test
    fun `a requested, failed or unknown refund is never shown`() {
        val payment = paid.copy(refunds = listOf(refund("REQUESTED"), refund("FAILED"), refund("LOST"), refund(null)))

        assertThat(payment.shownRefunds).isEmpty()
        assertThat(payment.banner("Cash")?.text).isEqualTo(Res.string.paymentCompleted) // no refund banner
    }

    @Test
    fun `a refund without its own amount or currency is not shown, and the banner ignores it`() {
        val payment =
            paid.copy(
                status = Payment.PARTIALLY_REFUNDED,
                refunds = listOf(refund(currency = null), refund().copy(amountMinor = null)),
            )

        assertThat(payment.shownRefunds).isEmpty()
        assertThat(payment.banner("Cash")?.text).isEqualTo(Res.string.paymentStatusRefunded)
    }

    @Test
    fun `a saved receipt opens from the banner and from a second Download, never saved twice`() =
        runTest {
            loaded()
            var saves = 0
            receiptOf(pdf) { _, _ -> Result.success("content://media/external/downloads/7").also { saves++ } }

            classToTest.openReceipt(::openFile)
            assertThat(state.notice).isNull() // used: the banner goes
            classToTest.receipt({ _, _ -> Result.success("second").also { saves++ } }, ::openFile)
            advanceUntilIdle()

            assertThat(saves).isEqualTo(1)
            verifyBlocking(payments, times(1)) { getReceipt("PAY-7") }
            assertThat(opened).containsExactly(*Array(2) { "content://media/external/downloads/7" })
            assertThat(state.error).isNull()
        }

    @Test
    fun `a receipt saved before a recreated activity opens, it is not saved again`() =
        runTest {
            wheneverBlocking { payments.getPayment("PAY-7") } doReturn Result.success(paid)
            classToTest =
                PaymentDetailsViewModel("PAY-7", "billing_history", payments, bookings, tracker, savedReceipt = "kept")
            advanceUntilIdle()

            classToTest.receipt({ _, _ -> error("saved twice") }, ::openFile)

            assertThat(opened).containsExactly("kept")
            verifyBlocking(payments, never()) { getReceipt(any()) }
        }

    @Test
    fun `no app for the saved receipt shows the failure text`() =
        runTest {
            loaded()
            receiptOf(pdf) { name, _ -> Result.success(name) }
            openResult = Result.failure(IllegalStateException("no activity"))

            classToTest.openReceipt(::openFile)

            assertThat(state.error).isEqualTo(Res.string.errorSomethingWentWrong)
            assertThat(state.notice).isNull()
        }

    @Test
    fun `a save that fails says so and never says saved`() =
        runTest {
            loaded()

            receiptOf(pdf) { _, _ -> Result.failure(IllegalStateException("no stream")) }

            assertThat(state.notice).isNull()
            assertThat(state.error).isEqualTo(Res.string.errorSomethingWentWrong)
            assertThat(tracker.events.last()).isEqualTo(AnalyticsEvent.PaymentReceiptFailed("save"))
        }
}
