package shifa.uz.ui.billing

import androidx.compose.runtime.Stable
import org.jetbrains.compose.resources.StringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.paymentCompleted
import shifa.composeapp.generated.resources.paymentRowFailed
import shifa.composeapp.generated.resources.paymentStatusRefundPending
import shifa.composeapp.generated.resources.paymentStatusRefunded
import shifa.composeapp.generated.resources.refundBannerCard
import shifa.composeapp.generated.resources.refundBannerClinic
import shifa.composeapp.generated.resources.refundBannerOnItsWay
import shifa.composeapp.generated.resources.refundByClinic
import shifa.uz.data.model.Appointment
import shifa.uz.data.model.Payment
import shifa.uz.data.model.PaymentRefund
import shifa.uz.ui.widgets.ShifaBannerType
import shifa.uz.utils.formatDate

@Stable
data class PaymentDetailsUiState(
    val payment: Payment? = null,
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    /** Without [payment] the page shows it with Retry; with it, a banner (the receipt failed). */
    val error: StringResource? = null,
    /** "Receipt saved", with Open; it stays until closed or used. */
    val notice: StringResource? = null,
    /** The payment's visit; null leaves "From Appointment" out. */
    val appointment: Appointment? = null,
    val isGettingReceipt: Boolean = false,
    /** What this opening saved ([shifa.uz.utils.FileSaver.saveFile]); Download opens it instead of a second copy. */
    val savedReceipt: String? = null,
)

/** The refund banner: text key, its arguments and type. */
internal class PaymentBanner(
    val text: StringResource,
    val args: List<String>,
    val type: ShifaBannerType,
)

/**
 * One banner at a time, first match wins. A refund still owed ([Payment.refundDue]) beats one already returned: the
 * returned one stays visible in the pairs. [method] is the method's label, for the card texts.
 */
internal fun Payment.banner(method: String): PaymentBanner? {
    val newest = shownRefunds.lastOrNull()
    return when {
        status == Payment.FAILED -> PaymentBanner(Res.string.paymentRowFailed, emptyList(), ShifaBannerType.Error)
        refundDue -> PaymentBanner(Res.string.refundByClinic, emptyList(), ShifaBannerType.Warning)
        status == Payment.REFUND_PENDING || newest?.status == Payment.REFUND_IN_TRANSIT ->
            if (channel == Payment.APP) {
                PaymentBanner(Res.string.refundBannerOnItsWay, listOf(method), ShifaBannerType.Warning)
            } else {
                PaymentBanner(Res.string.paymentStatusRefundPending, emptyList(), ShifaBannerType.Warning)
            }
        newest?.route == Payment.ROUTE_CLINIC ->
            PaymentBanner(Res.string.refundBannerClinic, emptyList(), ShifaBannerType.Success)
        newest?.route == Payment.ROUTE_CARD ->
            PaymentBanner(Res.string.refundBannerCard, listOf(method), ShifaBannerType.Success)
        newest != null || status == Payment.REFUNDED || status == Payment.PARTIALLY_REFUNDED ->
            PaymentBanner(Res.string.paymentStatusRefunded, emptyList(), ShifaBannerType.Success)
        status == Payment.PAID -> PaymentBanner(Res.string.paymentCompleted, emptyList(), ShifaBannerType.Success)
        else -> null
    }
}

/** A refund's pair value: its own amount, and the server's day when it has one. Never a time of day. */
internal fun PaymentRefund.text() = amount + (day?.let { " · ${formatDate(it)}" } ?: "")
