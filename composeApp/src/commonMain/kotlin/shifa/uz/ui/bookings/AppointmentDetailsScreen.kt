package shifa.uz.ui.bookings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.additionalInformation
import shifa.composeapp.generated.resources.appointmentCancelledTitle
import shifa.composeapp.generated.resources.appointmentDetails
import shifa.composeapp.generated.resources.appointmentLessThan24Hours
import shifa.composeapp.generated.resources.appointmentNoShowMessage
import shifa.composeapp.generated.resources.appointmentNoShowTitle
import shifa.composeapp.generated.resources.areYouSureCancel
import shifa.composeapp.generated.resources.cancelAppointment
import shifa.composeapp.generated.resources.cancelReasonDoctorUnavailable
import shifa.composeapp.generated.resources.cancelReasonPatientRequest
import shifa.composeapp.generated.resources.cancelReasonRescheduled
import shifa.composeapp.generated.resources.checkUp
import shifa.composeapp.generated.resources.comment
import shifa.composeapp.generated.resources.completePayment
import shifa.composeapp.generated.resources.consultationInPerson
import shifa.composeapp.generated.resources.contactDoctorDirectly
import shifa.composeapp.generated.resources.dateAndTime
import shifa.composeapp.generated.resources.howDidYouFindYourExperience
import shifa.composeapp.generated.resources.ic_check_16
import shifa.composeapp.generated.resources.ic_chevron_down_16
import shifa.composeapp.generated.resources.ic_chevron_up_16
import shifa.composeapp.generated.resources.ic_edit_20
import shifa.composeapp.generated.resources.ic_info_16
import shifa.composeapp.generated.resources.leaveAComment
import shifa.composeapp.generated.resources.leaveReview
import shifa.composeapp.generated.resources.location
import shifa.composeapp.generated.resources.months
import shifa.composeapp.generated.resources.no
import shifa.composeapp.generated.resources.notificationMessageCancelled
import shifa.composeapp.generated.resources.paymentCompleted
import shifa.composeapp.generated.resources.paymentInClinic
import shifa.composeapp.generated.resources.paymentPendingTitle
import shifa.composeapp.generated.resources.rateYourVisit
import shifa.composeapp.generated.resources.rateYourVisitNoClinic
import shifa.composeapp.generated.resources.refundByClinic
import shifa.composeapp.generated.resources.reschedule
import shifa.composeapp.generated.resources.service
import shifa.composeapp.generated.resources.submit
import shifa.composeapp.generated.resources.videoConsultation
import shifa.composeapp.generated.resources.weekdays
import shifa.composeapp.generated.resources.yes
import shifa.composeapp.generated.resources.yourReview
import shifa.uz.data.analytics.Analytics
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.AnalyticsScreen
import shifa.uz.data.analytics.appointmentState
import shifa.uz.data.analytics.paymentBadge
import shifa.uz.data.model.Appointment
import shifa.uz.data.model.Doctor
import shifa.uz.ui.doctors.DoctorHeaderCard
import shifa.uz.ui.navigation.ScopedViewModels
import shifa.uz.ui.register.MessagePopUp
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaDimens
import shifa.uz.ui.theme.ShifaRadius
import shifa.uz.ui.theme.ShifaSize
import shifa.uz.ui.theme.ShifaSpacing
import shifa.uz.ui.theme.ShifaTextStyles
import shifa.uz.ui.widgets.Banners
import shifa.uz.ui.widgets.LocalCardOnSurface
import shifa.uz.ui.widgets.ShifaActionButton
import shifa.uz.ui.widgets.ShifaBanner
import shifa.uz.ui.widgets.ShifaBannerType
import shifa.uz.ui.widgets.ShifaInputField
import shifa.uz.ui.widgets.ShifaNotification
import shifa.uz.ui.widgets.ShifaNotificationType
import shifa.uz.ui.widgets.ShifaPageElement
import shifa.uz.ui.widgets.ShifaPageElementType
import shifa.uz.ui.widgets.ShifaPrimaryButton
import shifa.uz.ui.widgets.ShifaRating
import shifa.uz.ui.widgets.ShifaSecondaryButton
import shifa.uz.ui.widgets.ShifaSection
import shifa.uz.ui.widgets.ShifaSubHeader
import shifa.uz.ui.widgets.ShifaTray
import shifa.uz.ui.widgets.ShifaUpcomingAppointmentCard
import shifa.uz.ui.widgets.TrackScreen
import shifa.uz.utils.formatDate
import shifa.uz.utils.formatTime
import shifa.uz.utils.formatVisit
import shifa.uz.utils.getCurrentInstant
import shifa.uz.utils.parseInstant

/**
 * 06 §4.3 (BOOK-02/06), Figma 1921:25419 / 1662:17723 (upcoming), 1661:17567 (past), 1887:19946 (review).
 * ponytail: no Service, Attach Document, past Documents / Tasks (B2 / B4 have none of them, backend-improvements
 * §13) or View Summary (no design for the summary page yet).
 */
@Composable
fun AppointmentDetailsScreen(
    appointment: Appointment,
    onBack: () -> Unit,
    onDoctor: (Doctor) -> Unit,
    onReschedule: (Appointment) -> Unit,
    onCancelled: () -> Unit,
    onSignedOut: () -> Unit,
    onPaid: () -> Unit = {},
    viewModel: AppointmentDetailsViewModel = viewModel { AppointmentDetailsViewModel(appointment) },
) {
    val state by viewModel.state.collectAsState()
    TrackScreen(
        AnalyticsScreen.AppointmentDetails,
        "state" to appointmentState(state.appointment, state.isUpcoming),
        "is_video" to state.appointment.isVideo,
        "payment_badge" to state.appointment.paymentBadge(),
    )
    val cancelled by rememberUpdatedState(onCancelled)
    val signedOut by rememberUpdatedState(onSignedOut)
    LaunchedEffect(viewModel) { viewModel.cancelled.collect { cancelled() } }
    LaunchedEffect(viewModel) { viewModel.signedOut.collect { signedOut() } }
    val uri = LocalUriHandler.current
    AppointmentDetailsContent(
        state,
        onBack = onBack,
        onDoctor = onDoctor,
        onContact = {
            state.contactUri?.let {
                Analytics.track(
                    AnalyticsEvent.AppointmentContactTapped(if (it.startsWith("tel:")) "phone" else "email"),
                )
                runCatching { uri.openUri(it) }
            }
        },
        onToggleDetails = viewModel::toggleDetails,
        onReschedule = { onReschedule(state.appointment) },
        onCancel = viewModel::askCancel,
        onReview = viewModel::openReview,
        onPay = viewModel::pay,
    )
    state.paying?.let { paying ->
        ScopedViewModels {
            PaymentScreen(
                paying,
                onBack = { viewModel.onPaymentClosed() },
                onDone = {
                    viewModel.onPaymentClosed(it)
                    onPaid() // paid or dead, the lists behind are stale
                },
                onSignedOut = onSignedOut,
                confirmLeave = false, // Back only closes the page; the booking stays as it is
            )
        }
    }
    if (state.confirmCancel) {
        Dialog(viewModel::dismissCancel) {
            MessagePopUp(
                stringResource(Res.string.cancelAppointment),
                stringResource(Res.string.areYouSureCancel),
                viewModel::dismissCancel,
            ) {
                ShifaPrimaryButton(
                    stringResource(Res.string.yes),
                    viewModel::cancel,
                    Modifier.fillMaxWidth(),
                    destructive = true,
                    loading = state.isCancelling,
                )
                ShifaSecondaryButton(
                    stringResource(Res.string.no),
                    viewModel::dismissCancel,
                    Modifier.fillMaxWidth(),
                    enabled = !state.isCancelling,
                )
            }
        }
    }
    if (state.reviewOpen) ReviewSheet(viewModel)
}

@Composable
internal fun AppointmentDetailsContent(
    state: AppointmentDetailsUiState,
    onBack: () -> Unit = {},
    onDoctor: (Doctor) -> Unit = {},
    onContact: () -> Unit = {},
    onToggleDetails: () -> Unit = {},
    onReschedule: () -> Unit = {},
    onCancel: () -> Unit = {},
    onReview: () -> Unit = {},
    onPay: () -> Unit = {},
) {
    val appointment = state.appointment
    val doctor = state.shownDoctor
    Column(Modifier.fillMaxSize().background(ShifaColors.Bg.Surface).statusBarsPadding()) {
        ShifaPageElement(ShifaPageElementType.Header) {
            ShifaSubHeader(stringResource(Res.string.appointmentDetails), onBack = onBack)
        }
        ShifaPageElement(ShifaPageElementType.FlexHeader) {
            DoctorHeaderCard(
                doctor,
                state.now,
                onClick = { onDoctor(doctor) }.takeIf { doctor.id.isNotBlank() },
                showAvailability = false,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ShifaColors.Bg.Canvas)
                .verticalScroll(rememberScrollState())
                .padding(ShifaSpacing.Inset.Md),
            verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Sm),
        ) {
            Banners(state.error, state.notice)
            if (state.isUpcoming) {
                if (state.showWarning) {
                    // Figma has no Contact button: the warning dials or mails the doctor.
                    ShifaNotification(
                        stringResource(Res.string.appointmentLessThan24Hours),
                        stringResource(Res.string.contactDoctorDirectly),
                        ShifaNotificationType.Feedback,
                        Modifier.fillMaxWidth(),
                        onClick = onContact.takeIf { state.contactUri != null },
                    )
                }
                ServiceSection(appointment)
                detailRows(appointment, doctor).forEach { InfoSection(it.title, it.text, it.style) }
                PracticeTimeNote(appointment.zone, appointment.start ?: getCurrentInstant())
            } else {
                EndedNotice(appointment)
                AppointmentSummaryCard(appointment, doctor, state.detailsOpen, onToggleDetails)
                state.review?.let { review ->
                    ShifaSection(stringResource(Res.string.yourReview)) {
                        ShifaRating(review.rating, Modifier.fillMaxWidth())
                        review.comment?.let {
                            Text(
                                it,
                                Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = ShifaColors.Text.Primary,
                            )
                        }
                    }
                }
            }
        }
        if (state.isUpcoming) {
            ShifaPageElement(ShifaPageElementType.ActionTray, Modifier.navigationBarsPadding()) {
                if (state.canPay) {
                    ShifaPrimaryButton(
                        stringResource(Res.string.completePayment),
                        onPay,
                        Modifier.fillMaxWidth(),
                        loading = state.isStartingPayment,
                    )
                }
                ShifaPrimaryButton(
                    stringResource(Res.string.reschedule),
                    onReschedule,
                    Modifier.fillMaxWidth(),
                    enabled = state.canReschedule,
                )
                ShifaSecondaryButton(
                    stringResource(Res.string.cancelAppointment),
                    onCancel,
                    Modifier.fillMaxWidth(),
                    enabled = state.canCancel,
                    destructive = true,
                )
            }
        } else if (state.canReview) {
            ShifaPageElement(ShifaPageElementType.ActionTray, Modifier.navigationBarsPadding()) {
                ShifaSecondaryButton(
                    stringResource(Res.string.leaveReview),
                    onReview,
                    Modifier.fillMaxWidth(),
                    icon = Res.drawable.ic_edit_20,
                )
            }
        }
    }
}

/** Not in Figma: a cancelled visit says so with the doctor's reason and note, a missed one (NO_SHOW) too. */
@Composable
private fun EndedNotice(appointment: Appointment) {
    val (title, fallback) =
        when {
            appointment.isCancelled -> Res.string.appointmentCancelledTitle to Res.string.notificationMessageCancelled
            appointment.isNoShow -> Res.string.appointmentNoShowTitle to Res.string.appointmentNoShowMessage
            else -> return
        }
    val why = if (appointment.isCancelled) cancelText(appointment.cancelReasonCode, appointment.cancelNote) else null
    ShifaNotification(
        stringResource(title),
        why ?: stringResource(fallback),
        ShifaNotificationType.Feedback,
        Modifier.fillMaxWidth(),
        maxLines = Int.MAX_VALUE, // the doctor's note in full
    )
}

/** The doctor's reason as a short phrase (OTHER has none), then their note; null when there's neither. */
@Composable
internal fun cancelText(
    code: String?,
    note: String?,
): String? =
    listOfNotNull(cancelReason(code)?.let { stringResource(it) }, note?.trim()?.ifEmpty { null })
        .joinToString("\n")
        .ifEmpty { null }

/** `cancelReasonCode` to its phrase; OTHER and unknown codes have none. */
internal fun cancelReason(code: String?): StringResource? =
    when (code?.uppercase()) {
        "DOCTOR_UNAVAILABLE" -> Res.string.cancelReasonDoctorUnavailable
        "PATIENT_REQUEST" -> Res.string.cancelReasonPatientRequest
        "RESCHEDULED" -> Res.string.cancelReasonRescheduled
        else -> null
    }

/**
 * Figma 1825:17774 / 1825:17960: the booked service, then how it's paid: Payment Completed, Payment in clinic with the
 * amount, pending, or a refund the clinic owes. Hidden when there's neither a service nor a payment to show.
 */
@Composable
private fun ServiceSection(appointment: Appointment) {
    val title = appointment.serviceTitle?.trim()?.ifEmpty { null }
    val payment: Pair<String, ShifaBannerType>? =
        when {
            appointment.refundRequired -> stringResource(Res.string.refundByClinic) to ShifaBannerType.Warning
            appointment.isPaid -> stringResource(Res.string.paymentCompleted) to ShifaBannerType.Success
            appointment.isPayInClinic ->
                listOfNotNull(stringResource(Res.string.paymentInClinic), appointment.price).joinToString(" · ") to
                    ShifaBannerType.Success
            appointment.isAwaitingPayment || appointment.paymentStatus == "PENDING" ->
                stringResource(Res.string.paymentPendingTitle) to ShifaBannerType.Warning
            else -> null
        }
    if (title == null && payment == null) return
    ShifaSection(stringResource(Res.string.service)) {
        title?.let { InfoField(it) }
        payment?.let { (text, type) ->
            ShifaBanner(
                text,
                if (type == ShifaBannerType.Success && appointment.isPaid) {
                    Res.drawable.ic_check_16
                } else {
                    Res.drawable.ic_info_16
                },
                type,
            )
        }
    }
}

/** Figma input-field, read only: the service's title. */
@Composable
private fun InfoField(text: String) =
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .border(ShifaSize.S2, ShifaColors.Border.Default, ShifaRadius.ControlMd)
            .padding(ShifaSpacing.Inset.Sm),
        style = MaterialTheme.typography.bodyLarge,
        color = ShifaColors.Text.Primary,
    )

internal class DetailRow(
    val title: StringResource,
    val text: String,
    val style: TextStyle,
)

/** Clinic, Video Consultation, Date and Time, Location (in person) and the reason, each when known. */
@Composable
internal fun detailRows(
    appointment: Appointment,
    doctor: Doctor,
): List<DetailRow> {
    val value = MaterialTheme.typography.bodyLarge
    val small = ShifaTextStyles.chatMessage()
    val visit =
        appointment.start?.let {
            formatVisit(
                it,
                parseInstant(appointment.endAt),
                stringArrayResource(Res.array.weekdays),
                stringArrayResource(Res.array.months),
                appointment.zone,
            )
        }
    val place =
        if (appointment.isVideo) {
            null
        } else {
            listOf(appointment.locationLabel, appointment.location, doctor.fullAddress)
                .firstNotNullOfOrNull { it?.ifBlank { null } }
        }
    val reason =
        appointment.reason?.trim()?.ifEmpty { null }?.let {
            val checkUp = it.lowercase() == "check up" || it.lowercase() == "checkup"
            if (checkUp) stringResource(Res.string.checkUp) else it
        }
    return listOfNotNull(
        (appointment.doctorClinic ?: doctor.clinic)?.ifBlank { null }
            ?.let { DetailRow(Res.string.consultationInPerson, it, value) },
        DetailRow(
            Res.string.videoConsultation,
            stringResource(if (appointment.isVideo) Res.string.yes else Res.string.no),
            value,
        ),
        visit?.let { DetailRow(Res.string.dateAndTime, it, small) },
        place?.let { DetailRow(Res.string.location, it, small) },
        reason?.let { DetailRow(Res.string.additionalInformation, it, value) },
    )
}

/** Figma's "Appointment Details" card on a past visit and on Reschedule: the rows under one title, collapsible. */
@Composable
internal fun AppointmentSummaryCard(
    appointment: Appointment,
    doctor: Doctor,
    open: Boolean,
    onToggle: () -> Unit,
) = ShifaSection(
    stringResource(Res.string.appointmentDetails),
    action = {
        ShifaActionButton(
            onToggle,
            icon = if (open) Res.drawable.ic_chevron_down_16 else Res.drawable.ic_chevron_up_16,
            contentDescription = stringResource(Res.string.appointmentDetails),
            secondary = true,
        )
    },
) {
    if (!open) return@ShifaSection
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Sm)) {
        detailRows(appointment, doctor).forEach {
            Column(verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Xs)) {
                Text(stringResource(it.title), style = ShifaTextStyles.profileName(), color = ShifaColors.Text.Primary)
                Text(it.text, style = it.style, color = ShifaColors.Text.Primary)
            }
        }
    }
}

/** Figma section with a title and a line of text. Doctor Profile's tabs use it too. */
@Composable
internal fun InfoSection(
    title: StringResource?,
    text: String,
    style: TextStyle = ShifaTextStyles.chatMessage(),
) = ShifaSection(title?.let { stringResource(it) }) {
    Text(text, Modifier.fillMaxWidth(), style = style, color = ShifaColors.Text.Primary)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewSheet(viewModel: AppointmentDetailsViewModel) {
    val state by viewModel.state.collectAsState()
    ModalBottomSheet(
        onDismissRequest = viewModel::closeReview,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RectangleShape,
        containerColor = Color.Transparent,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        ReviewTray(
            state,
            onClose = viewModel::closeReview,
            onRate = viewModel::onRate,
            onCommentChange = viewModel::onCommentChange,
            onSubmit = viewModel::submitReview,
        )
    }
}

/** Figma 1887:19946 / 1891:20212: the visit, 1 to 5 stars, a comment, Submit once rated (D5). */
@Composable
internal fun ReviewTray(
    state: AppointmentDetailsUiState,
    onClose: () -> Unit = {},
    onRate: (Int) -> Unit = {},
    onCommentChange: (String) -> Unit = {},
    onSubmit: () -> Unit = {},
) {
    val appointment = state.appointment
    val doctor = state.shownDoctor
    val start = appointment.start
    val day = start?.toLocalDateTime(appointment.zone)?.date?.let(::formatDate).orEmpty()
    val lastName = doctor.name.trim().substringAfterLast(' ')
    val clinic = (appointment.doctorClinic ?: doctor.clinic)?.ifBlank { null }
    ShifaTray(stringResource(Res.string.leaveReview), onClose, Modifier.navigationBarsPadding().imePadding()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
        ) {
            Text(
                clinic?.let { stringResource(Res.string.rateYourVisit, lastName, it, day) }
                    ?: stringResource(Res.string.rateYourVisitNoClinic, lastName, day),
                Modifier.fillMaxWidth(),
                style = ShifaTextStyles.notificationBody(),
                color = ShifaColors.Text.Primary,
                textAlign = TextAlign.Center,
            )
            // Figma: the appointment card on the tray's canvas fill, no shadow.
            CompositionLocalProvider(LocalCardOnSurface provides true) {
                ShifaUpcomingAppointmentCard(
                    doctor.name,
                    listOfNotNull(doctor.profession, clinic).joinToString(" - "),
                    start?.let { "${formatTime(it, appointment.zone)}, $day" }.orEmpty(),
                    avatarUrl = doctor.photoUrl,
                )
            }
            TrayTitle(Res.string.howDidYouFindYourExperience) {
                ShifaRating(state.rating, Modifier.fillMaxWidth(), ShifaDimens.RatingStar, onRate = onRate)
            }
            TrayTitle(Res.string.leaveAComment) {
                ShifaInputField(
                    state.comment,
                    onCommentChange,
                    stringResource(Res.string.comment),
                    Modifier.fillMaxWidth(),
                    clearable = false,
                    multiline = true,
                )
            }
            Banners(state.reviewError)
            ShifaPrimaryButton(
                stringResource(Res.string.submit),
                onSubmit,
                Modifier.fillMaxWidth(),
                enabled = state.rating > 0,
                loading = state.isReviewing,
            )
        }
    }
}

/** A section header and its content, flush: a transparent [ShifaSection] would add its own padding in the tray. */
@Composable
private fun TrayTitle(
    title: StringResource,
    content: @Composable () -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md)) {
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = ShifaColors.Text.Primary)
    content()
}
