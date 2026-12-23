package shifa.uz.ui.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import shifa.uz.data.model.Payment
import shifa.uz.data.model.PaymentReceipt
import shifa.uz.data.model.PaymentRefund
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaSpacing
import shifa.uz.ui.widgets.PreviewTheme

private fun payment(
    ref: String,
    status: String,
    amountMinor: Long = 15_000_000,
    paidOn: String = "2026-12-12",
    service: String = "Consultation",
    providerCode: String? = "CLICK",
    providerName: String? = "Click",
    clinicMethod: String? = null,
    refundedMinor: Long = 0,
    video: Boolean = false,
) = Payment(
    ref = ref,
    status = status,
    channel = if (clinicMethod != null) Payment.CLINIC else Payment.APP,
    amountMinor = amountMinor,
    currency = "UZS",
    refundedMinor = refundedMinor,
    paidOn = paidOn,
    providerCode = providerCode.takeIf { clinicMethod == null },
    providerName = providerName.takeIf { clinicMethod == null },
    clinicMethod = clinicMethod,
    serviceTitle = service,
    isVideo = video,
    appointmentId = 9105,
    doctorName = "Aziza Karimova",
    clinicName = "Shifa Demo Clinic",
)

/** Every state a row can show, reserved and unknown ones too. Billing History and Payment Details previews reuse it. */
internal val samplePayments =
    listOf(
        payment("PAY-9010", Payment.PAID),
        payment("PAY-9009", Payment.PAID, clinicMethod = "CASH", providerCode = null, providerName = null)
            .copy(receipt = PaymentReceipt("FILE")),
        payment(
            "PAY-9008",
            Payment.PARTIALLY_REFUNDED,
            clinicMethod = "CARD_EXTERNAL",
            refundedMinor = 3_000_000,
            paidOn = "2026-12-03",
        ).copy(
            refunds =
                listOf(
                    PaymentRefund(
                        3_000_000,
                        "UZS",
                        Payment.ROUTE_CLINIC,
                        Payment.REFUND_DONE,
                        "2026-12-04",
                        "OVERCHARGE",
                    ),
                ),
        ),
        payment("PAY-9007", Payment.REFUNDED, refundedMinor = 15_000_000, paidOn = "2026-11-28"),
        payment(
            "PAY-9006",
            Payment.REFUND_PENDING,
            providerCode = "STRIPE",
            providerName = "Stripe",
            paidOn = "2026-11-20",
        ),
        payment("PAY-9005", Payment.FAILED, providerCode = "STRIPE", providerName = "Stripe", paidOn = "2026-11-19"),
        payment("PAY-9004", "DISPUTED", providerCode = "PAYME", providerName = "Payme", paidOn = "2026-11-15"),
        payment("PAY-9003", Payment.PAID, video = true, paidOn = "2026-11-10"),
        payment(
            "PAY-9002",
            Payment.PAID,
            amountMinor = 12_345_678_901_200,
            service = "Comprehensive dental treatment with a follow-up visit and X-rays",
            paidOn = "2026-11-02",
        ),
    )

@Composable
private fun Cards(payments: List<Payment>) =
    Column(
        Modifier.fillMaxWidth().background(ShifaColors.Bg.Canvas).padding(ShifaSpacing.Inset.Md),
        verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
    ) {
        payments.forEach { PaymentCard(it) }
    }

// Every row state, then a refund the clinic still owes.
@Preview(widthDp = 402, heightDp = 1400)
@Composable
internal fun PaymentCardPreview() =
    PreviewTheme { Cards(samplePayments + samplePayments[0].copy(ref = "PAY-9001", refundDue = true)) }

// The long amount and a partly refunded row at twice the font size: every amount wraps and stays whole.
@Preview(widthDp = 320, heightDp = 900)
@Composable
internal fun PaymentCardLargeFontPreview() =
    PreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
            Cards(listOf(samplePayments.last(), samplePayments[2]))
        }
    }
