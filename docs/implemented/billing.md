# Billing: payments, refunds and receipts (foundation)

The shared pieces of Billing History, Payment Details and the refund notification (finance plan PAT-1). The backend
routes are finance BE-R6 (`GET patients/me/payments`, `…/{ref}`, `…/{ref}/receipt`) and BE-R7
(`PAYMENT_REFUND_ISSUED`). Only appointment-linked payments are listed (D19): online and clinic-confirmed, failed
attempts too.

## Model (`data/model/PaymentModels.kt`)

- `Payment` is a list row and the detail (`refunds`, `receipt` only on the detail). Statuses and codes are strings,
  so a value this build does not know still decodes. `appointmentId: Long?` and `isVideo: Boolean?` keep the wire types.
- Money rule: `amountMinor` and `currency` are nullable (with `coerceInputValues` a `0` default would show a missing
  amount as 0). `isMoney` = an integer ≥ 0 and three ASCII letters. A row without money is dropped; a detail without
  money is a load failure. A refund is shown only with its own amount above 0 and its own currency
  (`PaymentRefund.hasMoney`) and only when `REFUNDED` (or the reserved `IN_TRANSIT`): `shownRefunds`. The payment's
  currency is never used for a refund. Texts through `moneyText`, the server's own format (owner decision 2026-12-24): the whole part grouped in threes with
  a no-break space, the decimals only when not zero ("150 000 UZS", "10.50 USD", "0.49 UZS"); nothing is added up in
  the app.
- Reference rule: `Payment.REF` = `PAY-` and 1 to 18 digits (the backend's `parsePaymentRef` reads no more). A row with another ref is dropped; the repository asks for nothing
  else (a ref goes into the path). `shownId` = `#PAY-n`, none for a `FAILED` attempt.
- Date rule: `paidOn` and `refundedOn` are the server's `YYYY-MM-DD` (the clinic's day), read with `LocalDate.parse`
  only (`localDate`). No instant (`occurredAt`, `paidAt`, `refundedAt`) and no time zone is read; no time of day is
  shown for a payment or a refund.
- `receipt.kind == "FILE"` is the only receipt with a download (`hasReceipt`); only a clinic payment has one.
- `refundDue`: the visit's refund flag is set and this payment still holds money (the server decides).

## Repository (`data/payments/PaymentsRepository.kt`)

`getPayments(page, filter = "ALL", size = 20)` → `Page<Payment>` (`content` and `last`, a bare array is one last
page); `getPayment(ref)` (the answer must carry that same ref and money; a refund item that does not decode is dropped,
the rest of the payment still loads); `getReceipt(ref)` → bytes (empty is a failure). A missing route is `ApiException.NotFound`,
never an empty list (a backend before the release answers 404): Billing History says "not available yet", Payment
Details says "This payment could not be found", and the receipt download shows its download error.

## Shared UI (`ui/billing/PaymentUi.kt`)

`statusUi()` (badge and label; a refund the clinic still owes, `refundDue`, comes first: warning badge and "Refund
will be processed by the clinic"; an unknown status is neutral), `methodLabel()` (clinic method translated, else the
backend's `providerName`, else a name from the code, else "Online payment"), `statusLine()` (`refundDue` first, the
same text), `refundReason(code)` (three codes) and `PaymentCard`: the past-appointment card with the amount on its own
wrapping line, "{method} · d MMM" from `paidOn` behind the calendar icon (`timeIcon`; a visit's time keeps the clock)
and the status line. On a payment row (an amount or a status line) the name, service and method lines wrap instead
of being cut; every other user of the card keeps one line each. The badge is not named for a screen reader where the
status line already says it (failed, refund on its way, refund owed). Goldens `PaymentCard_all.png`, `PaymentCard_largeFont.png` (long amount, font ×2,
320 dp wide). `providerLogo(code)` and the `ic_credit_card_24` icon are in the design system.

## Other changes

- Checkout: `Appointment.isRefunded` (`paymentStatus = REFUNDED`). A booking refunded before the payment page's next
  poll ends the polling, closes the page (`closesCheckout`, whatever its status: also `EXPIRED` or `PAYMENT_FAILED`
  after a late payment) and is never cancelled by a close (see bookings.md). Once the booking is final no further B4
  is asked and a late answer (a poll and Complete Payment can overlap) is ignored. The Confirm Payment tray
  prints the backend's `providerName`.
- Logs: a failed call on `patients/me/payments…` logs the path template, the status and the exception's class only
  (`failureLine`, `QUIET_FAILURES`); every other route logs as before. `receipt` is an endpoint word.
- Android file saver: when the output stream cannot be opened, the write fails, or publishing the entry updates no
  row, the Downloads entry is removed and the save fails (it used to report success). Neither saver prints a stack trace (it can hold
  the file's path, a receipt's `PAY-n`). Documents use the same saver.
- `NotificationLink.ToPayment(ref, payment, notification)` (`routedTo` = `payment`); `Empty(title, body)` in
  `NotificationsScreen` is internal for reuse.
- Analytics: screens `billing_history`, `payment_details`; events of docs/posthog/events.md §5.1.
- Strings: 36 keys and the `monthsStandalone` array in en, de, ru, uz for the three screens (`downloadReceipt`,
  `billingEmptyPayments`, `billingEmptyPaymentsBody` and the array added in the review round).

## Demo data (`data/debug/DemoBackend.kt`)

Five payments on the past visits, numbered by time, every BE-R6 field present (nulls included): `PAY-9005` (cash,
partly refunded, overcharge, receipt PDF), `PAY-9004` (Payme, a provider without a logo, video), `PAY-9003` (failed
attempt for the same visit), `PAY-9002` (paid, visit cancelled by the doctor, `refundDue`), `PAY-9001` (refunded in
full, visit `REFUNDED`). The list answers 400 for a bad `filter`, `page` or `size` like the backend; detail and
receipt read `PAY-12`, `pay-12`, `#PAY-12` and `12`; an unknown ref is "Payment not found". The receipt is a small
PDF (with its xref table) served as bytes (`Reply.bytes`). Inbox item 9000000009611 (an id past Int) is BE-R7's refund notification for `PAY-9001`. The paid visits
carry `paymentBadge = PAID` and a service title; `payments/methods` sends `providerName`.

Screens: billing-history.md, payment-details.md, refund-notification.md.

## Wiring (`MainScreen`, `ProfileScreen`)

- Profile → Settings → Billing History (`profile_row_tapped(billing_history)`) is a page inside Profile; Back returns
  to Profile.
- Payment Details is an overlay in `MainScreen`, over the pages and under the document viewer, opened with a new
  `PaymentTarget(ref, source)` each time (not a data class), so it always loads again. "From Appointment" closes
  Payment Details and the page, then opens the visit; Back lands on the tab.
- The inbox tray's "View payment" closes the inbox and opens Payment Details (`source = notification`). A refund push
  closes what is open and shows the inbox item's tray over the tab (`refundTray`); "View payment" then opens Payment
  Details. A push whose item is not found opens the inbox. `PushViewModel.signedOut` logs out like the tabs' 401s.

## Not built

- A link from an appointment to its payment (Appointment Details is unchanged).
- Treatment plan and installment payments (D19: appointment payments only).
- Card-route refund texts beyond the three reserved ones (seen only in previews and screenshots).
- Any time of day for a payment or a refund.
- Receipt links (`PROVIDER_LINK`): only an uploaded `FILE` downloads.
- Reading the inbox item's `refund` object or `paymentRefundId`.

Tried in unit tests, previews and screenshots only; the demo-mode walk on a device (Android and iOS) is the owner's.
