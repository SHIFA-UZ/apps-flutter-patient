# Refund notification (`PAYMENT_REFUND_ISSUED`)

Finance plan PAT-4, backend BE-R7. The inbox item and the push of a clinic refund open the refunded payment. Shared
pieces (`ToPayment`, `PaymentCard`, the strings, the demo item 9000000009611) are in billing.md.

## Rules

1. Only the type `PAYMENT_REFUND_ISSUED` is routed to a payment. Every other type keeps its route, with or without a
   payment reference (a payment reminder still gets no button).
2. A payment reference must be `PAY-` and 1 to 18 digits (`Payment.REF`). `AppNotification.payment` reads `paymentRef` (also
   `payment_ref`, or under `data`), trims it and drops a leading `#`; any other value is absent.
3. A push tap never shows or follows anything taken from the push: not its title, message or `paymentRef`. A push can
   belong to the patient signed in before, and Android's exported activity accepts forged extras. Only its
   `notificationId` is used, as a pointer.
4. For a refund push the app first reads the first inbox page with the signed-in patient's token and looks for the item
   with that id and type. Found: the tray shows that item and the payment looked up from the item's own reference.
   Not found, no id, or the inbox call fails: the inbox opens, nothing from the push is shown, no payment is asked.

## Inbox

`NotificationLinks`: a refund item with a valid reference asks `GET patients/me/payments/{ref}` on every tap (the card
is fresh) and links `ToPayment(ref, payment)`. "View payment" shows at once (`ToPayment(ref)`, it needs only the
ref); the card follows when the payment arrives. One lookup at a time: a tap drops the lookup of the tap before, so
an older answer never replaces a newer card (every type). The tray shows the server's title and message (the type is not in
`NOTIFICATION_TEXTS`), the payment as `PaymentCard`, and "View payment". A lookup that fails still links, with no card;
Payment Details then shows its own error. A refund item without a valid reference falls through to today's rules (its
appointment, else no button), as on installed builds. The item keeps the folder icon and the Payments chip. The
item's `paymentRefundId` and `refund` object are not read.

## Push

`PushViewModel.refund(id)`, with the push's `notificationId` only (not its `id`): the tap is still marked read (N3) as
for every type, then the inbox item is loaded and
linked by the same `NotificationLinks` rule; `open` emits `ToPayment(ref, payment, notification = the inbox item)`, or
null for the inbox. MainScreen shows `NotificationTraySheet` (now internal) for it over the current tab; the sheet
scrolls when its content is taller than the screen (a large font). The id is a `Long` (the backend's 64-bit ids;
the demo's refund item is 9000000009611). `PushOpened` tracks
`payment` or `inbox`. Only the first page (the 20 newest) is searched; an older item opens the inbox, where it is
listed.

## Sign-out

A 401 from the payment lookup (inbox tray and push) or from the push's inbox call signs out: `NotificationsViewModel`
and `PushViewModel` send `signedOut` (`PushViewModel.signedOut` is new; MainScreen collects it with the tabs' 401s).

## Debug screen

Fake push "Refund issued" copies the newest refund item of the inbox, as BE-R7 sends it: `type`, `title`, the item's
message, `paymentRef`, `notificationId` and `id`, `appointmentId`, `createdAt`, `appointmentStartAt` (the visit's
start). This is the only fake push with a `notificationId`, because the app finds its item by it; the tap marks that
item read. With no refund item the push has no id and the tap opens the inbox. Ruled exception: the debug inbox
lookup swallows a 401 (debug builds only, no sign-out wiring).

## Tests and goldens

`NotificationsViewModelTest`, `PushViewModelTest`, `DebugViewModelTest`; `NotificationTray_refund.png`.
