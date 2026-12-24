package shifa.uz.ui.debug

import androidx.compose.runtime.Stable
import shifa.uz.data.model.AppNotification

/** A push like the backend's, of [type], linked to the entity in [link] when there is one (13 §6.2), plus [extra]. */
data class FakePush(
    val label: String,
    val type: String,
    val message: String,
    val link: Pair<String, String?>? = null,
    val extra: Map<String, String> = emptyMap(),
) {
    // No notificationId (the tap would mark a server notification read, N3), except on the refund push: the app finds
    // its inbox item by it, and the tap marks that item read.
    val data get() =
        buildMap {
            put("type", type)
            put("title", label)
            put("message", message)
            link?.second?.let { put(link.first, it) }
            putAll(extra)
        }
}

/** The ids are the current backend's first ones (the demo's when demo data is on), null until loaded or if none. */
@Stable
data class DebugUiState(
    val demo: Boolean = false,
    val development: Boolean = false, // the development backend instead of production
    val appointmentId: String? = null,
    val taskId: String? = null,
    val documentId: String? = null,
    val chatId: String? = null,
    val notice: String? = null,
    val noticeIsError: Boolean = false,
    val analyticsEvents: List<String> = emptyList(), // newest first (docs/posthog/development.md §5)
    val analyticsId: String? = null, // `patient_<id>`: what to add to PostHog's internal-users filter (setup.md §1.4)
    val refund: AppNotification? = null, // the newest refund item of the inbox, for BE-R7's push
    val refundVisitStart: String? = null,
) {
    val pushes get() =
        listOf(
            FakePush(
                "Appointment confirmed",
                "APPOINTMENT_CONFIRMED",
                "Your visit is confirmed.",
                "appointmentId" to appointmentId,
            ),
            FakePush(
                "Appointment reminder",
                "APPOINTMENT_REMINDER",
                "Your visit starts soon.",
                "appointmentId" to appointmentId,
            ),
            FakePush(
                "Missed appointment",
                "APPOINTMENT_NO_SHOW",
                "The doctor marked your visit as missed.",
                "appointmentId" to appointmentId,
            ),
            FakePush(
                "Payment due in 24 h",
                "CONSULTATION_PAYMENT_DUE_24H",
                "Pay to keep your slot.",
                "appointmentId" to appointmentId,
            ),
            FakePush("Task check-in due", "TASK_REMINDER", "Time for your check-in.", "taskId" to taskId),
            FakePush("New document", "NEW_DOCUMENT", "A doctor shared a document.", "documentId" to documentId),
            FakePush("New chat message", "NEW_MESSAGE", "You have a new message.", "chatId" to chatId),
            FakePush(
                "Visit summary ready",
                "AI_VISIT_SUMMARY_READY",
                "Your after-visit summary is now available.",
                "appointmentId" to appointmentId,
            ),
            FakePush("Treatment plan updated", "TREATMENT_PLAN_UPDATED", "Your treatment plan changed."),
            FakePush(
                "Refund issued",
                AppNotification.REFUND_ISSUED,
                refund?.message ?: "No refund notification in this inbox. The tap opens the inbox.",
                "paymentRef" to refund?.payment,
                extra =
                    refund?.let {
                        listOfNotNull(
                            "notificationId" to "${it.id}",
                            "id" to "${it.id}",
                            it.appointment?.let { a -> "appointmentId" to a },
                            "createdAt" to "${it.createdAt}",
                            refundVisitStart?.let { s -> "appointmentStartAt" to s },
                        ).toMap()
                    }.orEmpty(),
            ),
        )
}
