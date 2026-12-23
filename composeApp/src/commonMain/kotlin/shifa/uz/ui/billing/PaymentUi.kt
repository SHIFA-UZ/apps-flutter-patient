package shifa.uz.ui.billing

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.ic_calendar_12
import shifa.composeapp.generated.resources.monthsShort
import shifa.composeapp.generated.resources.payment
import shifa.composeapp.generated.resources.paymentAmountRefunded
import shifa.composeapp.generated.resources.paymentMethodCardAtClinic
import shifa.composeapp.generated.resources.paymentMethodCash
import shifa.composeapp.generated.resources.paymentMethodClinic
import shifa.composeapp.generated.resources.paymentMethodOnline
import shifa.composeapp.generated.resources.paymentMethodTransfer
import shifa.composeapp.generated.resources.paymentRowFailed
import shifa.composeapp.generated.resources.paymentStatusFailed
import shifa.composeapp.generated.resources.paymentStatusPaid
import shifa.composeapp.generated.resources.paymentStatusPartlyRefunded
import shifa.composeapp.generated.resources.paymentStatusRefundPending
import shifa.composeapp.generated.resources.paymentStatusRefunded
import shifa.composeapp.generated.resources.refundByClinic
import shifa.composeapp.generated.resources.refundReasonOvercharge
import shifa.composeapp.generated.resources.refundReasonServiceNotProvided
import shifa.composeapp.generated.resources.refundReasonVisitCancelled
import shifa.composeapp.generated.resources.unknownDoctor
import shifa.uz.data.model.Payment
import shifa.uz.data.model.providerDisplayName
import shifa.uz.ui.widgets.ShifaAppointmentStatus
import shifa.uz.ui.widgets.ShifaPastAppointmentCard

// The one place that turns a Payment into what is shown: the Billing History list, the refund tray and Payment Details.

/** [badge] = the card's icon; [label] = its screen-reader name and the status text. */
internal class PaymentStatusUi(
    val badge: ShifaAppointmentStatus,
    val label: StringResource,
)

/** A refund the clinic still owes comes first. An unknown status is neutral: a clock, "Payment", no status line. */
internal fun Payment.statusUi(): PaymentStatusUi =
    if (refundDue) {
        PaymentStatusUi(ShifaAppointmentStatus.Warning, Res.string.refundByClinic)
    } else {
        when (status) {
            Payment.PAID -> PaymentStatusUi(ShifaAppointmentStatus.Successful, Res.string.paymentStatusPaid)
            Payment.REFUND_PENDING ->
                PaymentStatusUi(
                    ShifaAppointmentStatus.Warning,
                    Res.string.paymentStatusRefundPending,
                )
            Payment.REFUNDED -> PaymentStatusUi(ShifaAppointmentStatus.Successful, Res.string.paymentStatusRefunded)
            Payment.PARTIALLY_REFUNDED ->
                PaymentStatusUi(ShifaAppointmentStatus.Successful, Res.string.paymentStatusPartlyRefunded)
            Payment.FAILED -> PaymentStatusUi(ShifaAppointmentStatus.Error, Res.string.paymentStatusFailed)
            else -> PaymentStatusUi(ShifaAppointmentStatus.Warning, Res.string.payment)
        }
    }

/** The clinic's method, translated; else the backend's provider name, else one made from the code. */
@Composable
internal fun Payment.methodLabel(): String =
    if (isClinic || clinicMethod != null) {
        stringResource(
            when (clinicMethod) {
                "CASH" -> Res.string.paymentMethodCash
                "CARD_EXTERNAL" -> Res.string.paymentMethodCardAtClinic
                "TRANSFER" -> Res.string.paymentMethodTransfer
                else -> Res.string.paymentMethodClinic
            },
        )
    } else {
        providerDisplayName(providerName, providerCode) ?: stringResource(Res.string.paymentMethodOnline)
    }

/** The card's last line: what happened to the money after it was paid. Null when there is nothing to add. */
@Composable
internal fun Payment.statusLine(): String? =
    when {
        refundDue -> stringResource(Res.string.refundByClinic)
        status == Payment.REFUND_PENDING ->
            stringResource(Res.string.paymentStatusRefundPending) + (refunded?.let { " · $it" } ?: "")
        status == Payment.REFUNDED || status == Payment.PARTIALLY_REFUNDED ->
            refunded?.let { stringResource(Res.string.paymentAmountRefunded, it) }
                ?: stringResource(statusUi().label)
        status == Payment.FAILED -> stringResource(Res.string.paymentRowFailed)
        else -> null
    }

/** The three reasons a patient is shown; any other code has no text. */
internal fun refundReason(code: String?): StringResource? =
    when (code) {
        "VISIT_CANCELLED" -> Res.string.refundReasonVisitCancelled
        "SERVICE_NOT_PROVIDED" -> Res.string.refundReasonServiceNotProvided
        "OVERCHARGE" -> Res.string.refundReasonOvercharge
        else -> null
    }

/**
 * A payment as a past-appointment card: who, what, the amount on its own wrapping line, "{method} · d MMM" from the
 * server's date (no time of day), and the status line. A failed attempt shows no amount.
 */
@Composable
internal fun PaymentCard(
    payment: Payment,
    onClick: (() -> Unit)? = null,
    shadow: Boolean = false,
) {
    val ui = payment.statusUi()
    val monthsShort = stringArrayResource(Res.array.monthsShort)
    val date = payment.day?.let { "${it.dayOfMonth} ${monthsShort[it.monthNumber - 1]}" }
    ShifaPastAppointmentCard(
        doctorName = payment.doctorName ?: payment.clinicName ?: stringResource(Res.string.unknownDoctor),
        subtitle = payment.serviceTitle?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.payment),
        time = listOfNotNull(payment.methodLabel(), date).joinToString(" · "),
        avatarUrl = payment.doctorPhotoUrl,
        status = ui.badge,
        // Not named where the status line already says it, or a screen reader reads it twice.
        statusLabel =
            stringResource(ui.label).takeUnless {
                payment.refundDue || payment.status == Payment.FAILED || payment.status == Payment.REFUND_PENDING
            },
        amount = payment.amount.takeIf { payment.status != Payment.FAILED },
        statusText = payment.statusLine(),
        video = payment.isVideo == true,
        timeIcon = Res.drawable.ic_calendar_12, // the payment's day, not a visit's time
        shadow = shadow,
        onClick = onClick,
    )
}
