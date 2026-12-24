package shifa.uz.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.errorSomethingWentWrong
import shifa.composeapp.generated.resources.receiptSaved
import shifa.composeapp.generated.resources.receiptUnsupported
import shifa.uz.data.analytics.Analytics
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.AnalyticsTracker
import shifa.uz.data.analytics.amountBucket
import shifa.uz.data.analytics.analyticsReason
import shifa.uz.data.api.toUserMessage
import shifa.uz.data.bookings.BookingsRepository
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.Payment
import shifa.uz.data.model.documentExtension
import shifa.uz.data.payments.PaymentsRepository
import shifa.uz.utils.safeFileName

/**
 * One payment, its visit and its receipt. A new ViewModel per opening, so a payment opened from a notification is
 * always fresh. A 401 signs out from all three calls: they all go to the API host.
 */
class PaymentDetailsViewModel(
    private val ref: String,
    private val source: String, // "billing_history" or "notification"
    private val payments: PaymentsRepository = PaymentsRepository(),
    private val bookings: BookingsRepository = BookingsRepository(),
    private val analytics: AnalyticsTracker = Analytics,
    savedReceipt: String? = null, // kept by the shell over a recreated activity: Download still opens it
) : ViewModel() {
    private val _state = MutableStateFlow(PaymentDetailsUiState(savedReceipt = savedReceipt))
    val state: StateFlow<PaymentDetailsUiState> = _state.asStateFlow()

    private val _signedOut = Channel<Unit>(Channel.BUFFERED)
    val signedOut: Flow<Unit> = _signedOut.receiveAsFlow()

    private var loading: Job? = null

    init {
        load()
    }

    private fun update(transform: PaymentDetailsUiState.() -> PaymentDetailsUiState) {
        _state.value = _state.value.transform()
    }

    /** Also Retry. */
    fun load() {
        if (loading?.isActive == true) return
        update { copy(isLoading = true, notFound = false, error = null) }
        loading =
            viewModelScope.launch {
                val payment =
                    payments.getPayment(ref).getOrElse {
                        analytics.track(AnalyticsEvent.PaymentDetailsFailed(it.analyticsReason()))
                        if (it is ApiException.Unauthorized) _signedOut.send(Unit)
                        val notFound = it is ApiException.NotFound
                        return@launch update {
                            copy(
                                isLoading = false,
                                notFound = notFound,
                                error = it.toUserMessage().takeUnless { notFound },
                            )
                        }
                    }
                update { copy(payment = payment, isLoading = false) }
                trackViewed(payment)
                // The bookings repository takes String ids. Any failure but a 401 just leaves the section out.
                val id = payment.appointmentId ?: return@launch
                bookings.getAppointment(id.toString()).fold(
                    onSuccess = { update { copy(appointment = it) } },
                    onFailure = { if (it is ApiException.Unauthorized) _signedOut.send(Unit) },
                )
            }
    }

    private fun trackViewed(payment: Payment) =
        analytics.track(
            AnalyticsEvent.PaymentDetailsViewed(
                status =
                    when (payment.status) {
                        Payment.PARTIALLY_REFUNDED -> "partly_refunded"
                        Payment.PAID, Payment.REFUND_PENDING, Payment.REFUNDED, Payment.FAILED ->
                            payment.status.lowercase()
                        else -> "other"
                    },
                channel = payment.channel?.takeIf { it == Payment.APP || it == Payment.CLINIC }?.lowercase() ?: "other",
                provider = payment.providerCode?.lowercase(),
                amountBucket = amountBucket(payment.amountMinor, payment.currency),
                currency = payment.currency,
                hasRefund = payment.shownRefunds.isNotEmpty(),
                hasReceipt = payment.hasReceipt,
                source = source,
            ),
        )

    /**
     * Downloads the receipt and saves it as "receipt-PAY-n.<ext>". Only the bytes' signature decides: PDF, JPEG or
     * PNG; the declared type and file name are never read. Once saved, it opens that file instead ([openReceipt]).
     */
    fun receipt(
        save: (fileName: String, bytes: ByteArray) -> Result<String>,
        open: (saved: String) -> Result<Unit>,
    ) {
        val s = _state.value
        val payment = s.payment ?: return
        if (!payment.hasReceipt || s.isGettingReceipt) return
        if (s.savedReceipt != null) return openReceipt(open)
        update { copy(isGettingReceipt = true, error = null, notice = null) }
        viewModelScope.launch {
            val bytes =
                payments.getReceipt(payment.ref).getOrElse {
                    if (it is ApiException.Unauthorized) _signedOut.send(Unit)
                    return@launch receiptFailed(it.toUserMessage(), it.analyticsReason())
                }
            val extension =
                documentExtension(bytes, null, null)?.takeIf { it != "webp" }
                    ?: return@launch receiptFailed(Res.string.receiptUnsupported, "unsupported")
            // ponytail: writes on the caller's thread, as the document viewer; the bytes are already in memory.
            val saved =
                save(safeFileName("receipt-${payment.ref}") + ".$extension", bytes).getOrElse {
                    return@launch receiptFailed(Res.string.errorSomethingWentWrong, "save")
                }
            analytics.track(AnalyticsEvent.PaymentReceiptSaved(if (extension == "pdf") "pdf" else "image"))
            update { copy(isGettingReceipt = false, notice = Res.string.receiptSaved, savedReceipt = saved) }
        }
    }

    /** The banner's Open, and a second Download. No app for the file: the save failure's text. */
    fun openReceipt(open: (saved: String) -> Result<Unit>) {
        val saved = _state.value.savedReceipt ?: return
        val failed = open(saved).isFailure
        update { copy(notice = null, error = Res.string.errorSomethingWentWrong.takeIf { failed }) }
    }

    private fun receiptFailed(
        error: StringResource,
        reason: String,
    ) {
        analytics.track(AnalyticsEvent.PaymentReceiptFailed(reason))
        update { copy(isGettingReceipt = false, error = error) }
    }

    fun clearNotice() = update { copy(notice = null) }
}
