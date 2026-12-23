package shifa.uz.ui.billing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.errorNetworkConnection
import shifa.uz.data.model.Payment
import shifa.uz.data.model.PaymentReceipt
import shifa.uz.data.model.PaymentRefund
import shifa.uz.ui.bookings.previewAppointment
import shifa.uz.ui.widgets.PreviewTheme

private val visit =
    previewAppointment.copy(
        id = "9105",
        doctorName = "Aziza Karimova",
        doctorClinic = "Shifa Demo Clinic",
        startAt = "2026-08-15T05:00:00Z",
        status = "COMPLETED",
    )

@Composable
private fun Details(state: PaymentDetailsUiState) = PreviewTheme { PaymentDetailsScreenContent(state) }

private fun loaded(payment: Payment) = PaymentDetailsUiState(payment, isLoading = false, appointment = visit)

// Click, no receipt, the visit's card.
@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsPaidPreview() = Details(loaded(samplePayments[0]))

// Cash, partly refunded at the clinic: its date, the reason, and the receipt. Tall enough for the whole page.
@Preview(widthDp = 393, heightDp = 1000)
@Composable
internal fun PaymentDetailsRefundedClinicPreview() =
    Details(loaded(samplePayments[2].copy(clinicMethod = "CASH", receipt = PaymentReceipt(Payment.RECEIPT_FILE))))

// Reserved: the card route, on its way.
@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsRefundOnItsWayPreview() =
    Details(
        loaded(
            samplePayments[4].copy(
                refundedMinor = 15_000_000,
                refunds =
                    listOf(
                        PaymentRefund(15_000_000, "UZS", Payment.ROUTE_CARD, Payment.REFUND_IN_TRANSIT, "2026-11-22"),
                    ),
            ),
        ),
    )

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsRefundDuePreview() = Details(loaded(samplePayments[0].copy(refundDue = true)))

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsFailedPreview() = Details(loaded(samplePayments[5]))

// An unknown status and a provider without a logo: no banner, the card icon.
@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsUnknownPreview() = Details(loaded(samplePayments[6]))

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsNotFoundPreview() = Details(PaymentDetailsUiState(isLoading = false, notFound = true))

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsErrorPreview() =
    Details(PaymentDetailsUiState(isLoading = false, error = Res.string.errorNetworkConnection))

// 123456789012.00 UZS at twice the font size: the method card's amount wraps and stays whole.
@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsLongAmountPreview() =
    PreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
            PaymentDetailsScreenContent(PaymentDetailsUiState(samplePayments.last(), isLoading = false))
        }
    }
