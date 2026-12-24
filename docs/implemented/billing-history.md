# Billing History

Profile → Billing History (finance plan PAT-2): the patient's appointment payments, newest first, as the server orders
them. Built on billing.md's model, repository and `PaymentCard`. Opened from the Profile row; a row opens Payment
Details (wiring in billing.md). Tried in previews and tests only.

Files: `ui/billing/BillingHistoryUiState.kt`, `BillingHistoryViewModel.kt`, `BillingHistoryScreen.kt`; previews
`androidMain/.../ui/billing/BillingPreviews.kt`; tests `BillingHistoryViewModelTest`, `BillingScreenshotTest`
(`BillingHistory_loaded|loading|empty|unavailable|error|pageFailed.png`).

## What it does

- Chips All / Payments / Refunds are the server's `filter` (`ALL`, `PAYMENTS`, `REFUNDS`). The app never filters, sorts
  or adds up rows. A chip drops the list, shows the skeleton and loads page 0; a page still on its way for the old chip
  is dropped. A chip tapped during the first load still loads (the loading flag is reset with the cancel). The new
  chip's list starts at its top.
- Paging is the inbox's: `getPayments(page, filter)` → `Page(items, last)`; the next page loads when the list's end is
  on screen; a ref already shown is skipped.
- Rows are grouped under "{month} {year}" of the server's `paidOn`, the month in its standalone form
  (`monthsStandalone`: "Декабрь 2026", "Dekabr 2026", not the date form "декабря") (`LocalDate` only, no time zone). A row without a
  date stays under the group of the row above it. Each row is `PaymentCard`; a tap gives its ref to `onPayment`.
- Analytics: screen `billing_history`; `billing_history_viewed` once per opening; `billing_history_failed(reason)`;
  `billing_filter_selected`; `retry_tapped(billing_history)` from the Retry button only.

## States

| State | Shown |
|---|---|
| First load | Six card skeletons |
| Reload (pull to refresh) | The list stays |
| First load fails | Error banner and Retry |
| Reload or next page fails | The list stays, error banner, paging stops until a refresh succeeds; Retry at the list's end |
| Retry, pull to refresh | The old error goes while it loads |
| Empty | All: "No payments yet"; Payments: "No payments without a refund" (a payment with a refund is under Refunds); Refunds: "No refunds". Not while a retry loads |
| 404 (route missing) | "Billing history is not available yet…", no banner, no Retry; pull to refresh still works |
| 401 | `signedOut` → `onSignedOut` |
| Next page loading | A small spinner under the list |

The 404 rule: a backend before the finance release answers 404 for `patients/me/payments`, so the entry stays and the
page says so instead of showing an error.
