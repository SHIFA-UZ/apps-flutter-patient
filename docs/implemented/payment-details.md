# Payment Details (finance PAT-3)

One payment of the patient: `ui/billing/PaymentDetailsScreen.kt`, `PaymentDetailsViewModel.kt`,
`PaymentDetailsUiState.kt`. Opened from Billing History and from the refund notification (`source` =
`billing_history` / `notification`); the wiring is in billing.md, as are the shared pieces.

## Loading

- A new ViewModel per opening; `init` asks `GET patients/me/payments/{ref}` (nothing cached).
- Loading: a centred spinner. 404: "This payment could not be found." Any other failure: the error text and Retry.
- Then, when the payment has an `appointmentId`, `GET patients/me/appointments/{id}` (the Long as text). A failure
  other than 401 leaves "From Appointment" out.
- A 401 signs out from all three calls (payment, appointment, receipt): they all go to the API host.

## Page

1. The doctor card (doctor, else clinic; not tappable).
2. Section "Payment": the method card (`methodLabel()`, the amount wrapping on as many lines as it needs; logo by
   provider code, the card icon for an app payment without a logo, the dot for a clinic payment) and one banner.
3. Section "Payment Details", label/value pairs (each one screen-reader stop): Service (`serviceTitle`, when not
   blank), Payment ID (`#PAY-n`, not for a failed attempt), "Paid on" for paid, refund pending, refunded and partly
   refunded ("Date" for any other status), one pair per shown refund ("{amount} · dd.MM.yyyy", the refund's own amount and currency;
   "Refund on its way" for the reserved `IN_TRANSIT`), the reason of the newest refund when it is one of the three codes.
4. "From Appointment": the normal past-appointment card, eased in (`AnimatedVisibility`, as the document viewer). It keeps the visit's own start time in the practice zone;
   the dates-only rule covers payment and refund dates.
5. "Download receipt" in the action tray, only for a receipt of kind `FILE`. A notice or an error scrolls the page to
   its top, where the banner is.

The header card shows the clinic under the doctor; without a doctor the clinic is the name and nothing is under it.

Dates only: `paidOn` and `refundedOn` as sent. No instant and no time of day of a payment or a refund is read.

## Banner (`Payment.banner(method)`, first match wins; "newest" = the last shown refund)

1. `FAILED` → "Payment failed", error.
2. `refundDue` → "Refund will be processed by the clinic.", warning (also on a partly refunded payment).
3. `REFUND_PENDING` or newest refund `IN_TRANSIT` (both reserved) → "Refund on its way to your {method} card." for an
   app payment, else "Refund on its way"; warning.
4. Newest refund route `CLINIC` → "The clinic returned this refund to you directly.", success.
5. Newest refund route `CARD` (reserved) → "Refunded to your {method} card.", success.
6. Any other shown refund, or `REFUNDED` / `PARTIALLY_REFUNDED` without one → "Refunded", success.
7. `PAID` → "Payment Completed", success (as Appointment Details).
8. Otherwise none.

## Receipt

`GET patients/me/payments/{ref}/receipt`. Only the bytes' signature decides: PDF, JPEG or PNG (WebP and anything else
are refused with "This receipt is not a PDF or an image, so it cannot be saved."). The declared type and file name
are never read. Saved as `receipt-PAY-n.<ext>` through the file saver (Downloads on Android, the app's Documents
folder on iOS). "Receipt saved" only when the saver succeeds; a failed save says "Something went wrong"; a failed
download says the call's own error (offline says offline). A second tap
while the receipt loads does nothing.

## Analytics

Screen `payment_details` (`source`); `payment_details_viewed` (status, channel, provider code, amount bucket,
currency, has_refund, has_receipt, source; never the ref or the amount) / `payment_details_failed`;
`payment_receipt_saved` / `payment_receipt_failed` (`unsupported`, `save` or the API reason);
`payment_appointment_opened`; `retry_tapped(payment_details)`.

## Tests

`PaymentDetailsViewModelTest`; goldens `PaymentDetails_paid`, `_refundedClinic`, `_refundOnItsWay`, `_refundDue`,
`_failed`, `_unknown`, `_notFound`, `_error`, `_longAmount` (a 12-digit amount at twice the font size).
