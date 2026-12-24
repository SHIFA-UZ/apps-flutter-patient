package shifa.uz.ui.billing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.errorNetworkConnection
import shifa.composeapp.generated.resources.receiptSaved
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

// Cash, refunded twice at the clinic: each refund with its date and its own reason, and the receipt. Tall enough
// for the whole page.
@Preview(widthDp = 393, heightDp = 1100)
@Composable
internal fun PaymentDetailsRefundedClinicPreview() =
    Details(
        loaded(
            samplePayments[2].let {
                it.copy(
                    clinicMethod = "CASH",
                    receipt = PaymentReceipt(Payment.RECEIPT_FILE),
                    refundedMinor = 4_050_000,
                    refunds =
                        it.refunds +
                            PaymentRefund(
                                1_050_000,
                                "UZS",
                                Payment.ROUTE_CLINIC,
                                Payment.REFUND_DONE,
                                "2026-12-06",
                                "SERVICE_NOT_PROVIDED",
                            ),
                )
            },
        ),
    )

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

// After Download: "Receipt saved" with Open and close; it stays until used or closed.
@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsReceiptSavedPreview() =
    Details(
        loaded(samplePayments[1]).copy(notice = Res.string.receiptSaved, savedReceipt = "receipt-PAY-9009.pdf"),
    )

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

// "123 456 789 012 UZS" at twice the font size: the method card's amount stays whole (it wraps when it must; the
// narrow-screen wrap is PaymentCard_largeFont).
@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun PaymentDetailsLongAmountPreview() =
    PreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
            PaymentDetailsScreenContent(PaymentDetailsUiState(samplePayments.last(), isLoading = false))
        }
    }
