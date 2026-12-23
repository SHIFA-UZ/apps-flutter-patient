package shifa.uz.ui.notifications

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.datetime.Instant
import shifa.uz.data.model.AppNotification
import shifa.uz.data.model.Appointment
import shifa.uz.data.model.PatientDocument
import shifa.uz.data.model.Payment
import shifa.uz.data.model.RemoteCareTask
import shifa.uz.data.model.TaskProgress
import shifa.uz.ui.billing.samplePayments
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.widgets.Gallery
import shifa.uz.ui.widgets.PreviewTheme

private val now = Instant.parse("2026-09-28T09:00:00Z")

private val reminder = AppNotification(1, "", "", "APPOINTMENT_REMINDER", "2026-09-28T08:58:00Z")
private val document = AppNotification(2, "", "", "NEW_DOCUMENT", "2026-09-28T07:30:00Z")
private val task = AppNotification(3, "", "", "TASK_ASSIGNED", "2026-09-28T06:00:00Z")

private val inbox =
    listOf(
        reminder,
        document,
        task,
        AppNotification(8, "", "", "APPOINTMENT_NO_SHOW", "2026-09-27T16:00:00Z"),
        AppNotification(4, "", "", "APPOINTMENT_CANCELLED", "2026-09-27T12:00:00Z"),
        AppNotification(5, "", "", "CONSULTATION_PAYMENT_REMINDER", "2026-09-27T08:15:00Z"),
        AppNotification(6, "", "", "TASK_COMPLETED", "2026-09-20T10:00:00Z", readAt = "2026-09-20T11:00:00Z"),
        AppNotification(7, "", "", "SIGNATURE_REQUESTED", "2026-09-19T15:40:00Z", doctorName = "Dr. Aziz Karimov"),
    )

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun NotificationsInboxPreview() =
    PreviewTheme { NotificationsContent(NotificationsUiState(inbox), NotificationFilter.All, now) }

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun NotificationsEmptyFilterPreview() =
    PreviewTheme { NotificationsContent(NotificationsUiState(listOf(reminder)), NotificationFilter.Documents, now) }

// A doctor's chat messages, unread and read: the message card with an avatar, never the AI chat's sparkles.
@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun NotificationsMessagesPreview() =
    PreviewTheme {
        NotificationsContent(
            NotificationsUiState(
                listOf(
                    AppNotification(9, "", "", "CHAT_MESSAGE", "2026-09-28T08:40:00Z"),
                    AppNotification(
                        10,
                        "",
                        "",
                        "CHAT_MESSAGE",
                        "2026-09-28T08:10:00Z",
                        readAt = "2026-09-28T08:20:00Z",
                    ),
                    reminder,
                ),
            ),
            NotificationFilter.All,
            now,
        )
    }

@Preview
@Composable
internal fun NotificationAppointmentTrayPreview() =
    Gallery(background = ShifaColors.Bg.Canvas) {
        NotificationTray(
            reminder,
            NotificationLink.ToAppointment(
                Appointment(
                    doctorName = "Aziz Karimov",
                    doctorProfession = "Dentist",
                    doctorClinic = "Sog'lom Hayot Klinikasi",
                    startAt = "2026-09-28T10:00:00Z",
                ),
            ),
            now,
            null,
        )
    }

// Not in Figma: a cancellation with the doctor's reason and note (push data shown as an item).
@Preview
@Composable
internal fun NotificationCancelledTrayPreview() =
    Gallery(background = ShifaColors.Bg.Canvas) {
        NotificationTray(
            AppNotification.fromPush(
                mapOf(
                    "type" to "APPOINTMENT_CANCELLED",
                    "createdAt" to "2026-09-28T08:00:00Z",
                    "cancelReasonCode" to "DOCTOR_UNAVAILABLE",
                    "cancelNote" to "I'm away at a conference that day. Please book another time.",
                ),
            ),
            NotificationLink.ToAppointment(
                Appointment(
                    doctorName = "Aziz Karimov",
                    doctorProfession = "Dentist",
                    doctorClinic = "Sog'lom Hayot Klinikasi",
                    startAt = "2026-09-29T10:00:00Z",
                    status = "CANCELLED",
                ),
            ),
            now,
            null,
        )
    }

@Preview
@Composable
internal fun NotificationDocumentTrayPreview() =
    Gallery(background = ShifaColors.Bg.Canvas) {
        NotificationTray(
            document,
            NotificationLink.ToDocument(
                PatientDocument(
                    "1",
                    "Blood test results",
                    date = "2026-09-28",
                    fileUrl = "https://f/1",
                    creatorLabel = "Doctor",
                    doctorName = "Dr. Aziza Karimova",
                    category = "BLOOD_TEST",
                ),
            ),
            now,
            null,
        )
    }

@Preview
@Composable
internal fun NotificationTaskTrayPreview() =
    Gallery(background = ShifaColors.Bg.Canvas) {
        NotificationTray(
            task,
            NotificationLink.ToTask(
                RemoteCareTask(
                    id = "1",
                    taskName = "Blood pressure",
                    description = "Morning and evening",
                    category = "VITAL",
                    startDate = "2026-09-28",
                    progress = TaskProgress(totalCheckIns = 14, pendingCheckIns = 14),
                ),
            ),
            now,
            null,
        )
    }

// Not in Figma: BE-R7's refund item (the server's text) with its payment's card and "View payment".
@Preview
@Composable
internal fun NotificationRefundTrayPreview() =
    Gallery(background = ShifaColors.Bg.Canvas) {
        NotificationTray(
            AppNotification(
                11,
                "Refund issued",
                "Shifa Demo Clinic refunded 150 000 UZS for Consultation. The clinic returned it to you directly.",
                "PAYMENT_REFUND_ISSUED",
                "2026-09-28T08:00:00Z",
            ),
            NotificationLink.ToPayment("PAY-9007", samplePayments.first { it.status == Payment.REFUNDED }),
            now,
            null,
        )
    }
