package shifa.uz.ui.billing

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.close
import shifa.composeapp.generated.resources.date
import shifa.composeapp.generated.resources.downloadReceipt
import shifa.composeapp.generated.resources.fromAppointment
import shifa.composeapp.generated.resources.ic_alert_circle_16
import shifa.composeapp.generated.resources.ic_check_16
import shifa.composeapp.generated.resources.ic_check_circle_16
import shifa.composeapp.generated.resources.ic_credit_card_24
import shifa.composeapp.generated.resources.ic_download_22
import shifa.composeapp.generated.resources.ic_info_16
import shifa.composeapp.generated.resources.ic_x_16
import shifa.composeapp.generated.resources.paidOn
import shifa.composeapp.generated.resources.payment
import shifa.composeapp.generated.resources.paymentDetails
import shifa.composeapp.generated.resources.paymentId
import shifa.composeapp.generated.resources.paymentNotFound
import shifa.composeapp.generated.resources.paymentStatusRefundPending
import shifa.composeapp.generated.resources.paymentStatusRefunded
import shifa.composeapp.generated.resources.receiptOpen
import shifa.composeapp.generated.resources.refundReason
import shifa.composeapp.generated.resources.retry
import shifa.composeapp.generated.resources.service
import shifa.composeapp.generated.resources.unknownDoctor
import shifa.uz.data.analytics.Analytics
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.AnalyticsScreen
import shifa.uz.data.model.Appointment
import shifa.uz.data.model.Payment
import shifa.uz.ui.bookings.PastCard
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaSpacing
import shifa.uz.ui.widgets.Banners
import shifa.uz.ui.widgets.ShifaActionButton
import shifa.uz.ui.widgets.ShifaBanner
import shifa.uz.ui.widgets.ShifaBannerType
import shifa.uz.ui.widgets.ShifaDetailRow
import shifa.uz.ui.widgets.ShifaDoctorCard
import shifa.uz.ui.widgets.ShifaPageElement
import shifa.uz.ui.widgets.ShifaPageElementType
import shifa.uz.ui.widgets.ShifaPaymentMethodCard
import shifa.uz.ui.widgets.ShifaPrimaryButton
import shifa.uz.ui.widgets.ShifaSecondaryButton
import shifa.uz.ui.widgets.ShifaSection
import shifa.uz.ui.widgets.ShifaSectionType
import shifa.uz.ui.widgets.ShifaSubHeader
import shifa.uz.ui.widgets.ShifaTertiaryButton
import shifa.uz.ui.widgets.TrackScreen
import shifa.uz.ui.widgets.providerLogo
import shifa.uz.utils.formatDate
import shifa.uz.utils.rememberFileSaver

/** One payment: who and how, the refund banner, the dated pairs, its visit and, for a clinic receipt, Download. */
@Composable
fun PaymentDetailsScreen(
    ref: String,
    source: String,
    onBack: () -> Unit,
    onAppointment: (Appointment) -> Unit,
    onSignedOut: () -> Unit,
    savedReceipt: String? = null,
    onReceiptSaved: (String) -> Unit = {},
    viewModel: PaymentDetailsViewModel =
        viewModel { PaymentDetailsViewModel(ref, source, savedReceipt = savedReceipt) },
) {
    val state by viewModel.state.collectAsState()
    val saved by rememberUpdatedState(onReceiptSaved)
    LaunchedEffect(state.savedReceipt) { state.savedReceipt?.let { saved(it) } }
    TrackScreen(AnalyticsScreen.PaymentDetails, "source" to source)
    val signedOut by rememberUpdatedState(onSignedOut)
    LaunchedEffect(viewModel) { viewModel.signedOut.collect { signedOut() } }
    val saver = rememberFileSaver()
    PaymentDetailsScreenContent(
        state,
        onBack = onBack,
        onRetry = {
            Analytics.track(AnalyticsEvent.RetryTapped("payment_details"))
            viewModel.load()
        },
        onReceipt = { viewModel.receipt(saver::saveFile, saver::openFile) },
        onOpenReceipt = { viewModel.openReceipt(saver::openFile) },
        onAppointment = {
            Analytics.track(AnalyticsEvent.PaymentAppointmentOpened)
            onAppointment(it)
        },
        onNoticeGone = viewModel::clearNotice,
    )
}

@Composable
internal fun PaymentDetailsScreenContent(
    state: PaymentDetailsUiState,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onReceipt: () -> Unit = {},
    onAppointment: (Appointment) -> Unit = {},
    onNoticeGone: () -> Unit = {},
    onOpenReceipt: () -> Unit = {},
) {
    // The receipt's result shows at the top: a page scrolled down to Download goes up to it.
    val scroll = rememberScrollState()
    LaunchedEffect(state.notice, state.error) {
        if (state.notice != null || state.error != null) scroll.animateScrollTo(0)
    }
    Column(Modifier.fillMaxSize().background(ShifaColors.Bg.Surface).statusBarsPadding()) {
        ShifaPageElement(ShifaPageElementType.Header) {
            ShifaSubHeader(stringResource(Res.string.paymentDetails), onBack = onBack)
        }
        val payment = state.payment
        if (payment == null) {
            Column(
                Modifier.weight(1f).fillMaxWidth().background(ShifaColors.Bg.Canvas).padding(ShifaSpacing.Inset.Lg),
                verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val error = state.error
                when {
                    state.isLoading -> CircularProgressIndicator(color = ShifaColors.Icon.Brand)
                    state.notFound -> Message(stringResource(Res.string.paymentNotFound))
                    error != null -> {
                        ShifaSecondaryButton(stringResource(Res.string.retry), onRetry)
                        Message(stringResource(error))
                    }
                }
            }
            return@Column
        }
        ShifaPageElement(ShifaPageElementType.FlexHeader) {
            ShifaDoctorCard(
                name = payment.doctorName ?: payment.clinicName ?: stringResource(Res.string.unknownDoctor),
                specialty = payment.clinicName.takeIf { payment.doctorName != null }.orEmpty(), // else it is the name
                avatarUrl = payment.doctorPhotoUrl,
                verified = false,
                shadow = false,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ShifaColors.Bg.Canvas)
                .verticalScroll(scroll)
                .padding(ShifaSpacing.Inset.Md),
            verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Sm),
        ) {
            Banners(state.error)
            state.notice?.let {
                ShifaBanner(stringResource(it), Res.drawable.ic_check_circle_16, ShifaBannerType.Success) {
                    ShifaTertiaryButton(stringResource(Res.string.receiptOpen), onOpenReceipt)
                    ShifaActionButton(
                        onNoticeGone,
                        icon = Res.drawable.ic_x_16,
                        contentDescription = stringResource(Res.string.close),
                        secondary = true,
                    )
                }
            }
            ShifaSection(stringResource(Res.string.payment)) {
                val method = payment.methodLabel()
                ShifaPaymentMethodCard(
                    method,
                    payment.amount.takeIf { payment.status != Payment.FAILED }, // as the row: no amount was paid
                    logo =
                        providerLogo(payment.providerCode) ?: Res.drawable.ic_credit_card_24.takeUnless {
                            payment.isClinic
                        },
                    amountLines = Int.MAX_VALUE,
                )
                payment.banner(method)?.let {
                    ShifaBanner(stringResource(it.text, *it.args.toTypedArray()), it.type.icon, it.type)
                }
            }
            ShifaSection(stringResource(Res.string.paymentDetails)) { Pairs(payment) }
            // It comes after the payment (a second call): it eases in, as in the document viewer.
            AnimatedVisibility(state.appointment != null) {
                state.appointment?.let {
                    ShifaSection(stringResource(Res.string.fromAppointment), type = ShifaSectionType.CardTransparent) {
                        PastCard(it, onAppointment, link = true)
                    }
                }
            }
        }
        if (payment.hasReceipt) {
            ShifaPageElement(ShifaPageElementType.ActionTray, Modifier.navigationBarsPadding()) {
                ShifaPrimaryButton(
                    stringResource(Res.string.downloadReceipt),
                    onReceipt,
                    Modifier.fillMaxWidth(),
                    icon = Res.drawable.ic_download_22,
                    loading = state.isGettingReceipt,
                )
            }
        }
    }
}

/** "Paid on" only where the money was paid; a failed or unknown status says "Date". */
private val PAID_STATUSES = setOf(Payment.PAID, Payment.REFUND_PENDING, Payment.REFUNDED, Payment.PARTIALLY_REFUNDED)

private val ShifaBannerType.icon
    get() =
        when (this) {
            ShifaBannerType.Success -> Res.drawable.ic_check_16
            ShifaBannerType.Warning -> Res.drawable.ic_info_16
            ShifaBannerType.Error -> Res.drawable.ic_alert_circle_16
        }

/** Dates only: the server's days, never a time of day. Each refund with its own amount, currency and reason. */
@Composable
private fun Pairs(payment: Payment) =
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Sm)) {
        payment.serviceTitle?.takeIf { it.isNotBlank() }?.let { ShifaDetailRow(Res.string.service, it) }
        payment.shownId?.let { ShifaDetailRow(Res.string.paymentId, it) }
        payment.day?.let {
            ShifaDetailRow(if (payment.status in PAID_STATUSES) Res.string.paidOn else Res.string.date, formatDate(it))
        }
        payment.shownRefunds.forEach { refund ->
            ShifaDetailRow(
                if (refund.status == Payment.REFUND_IN_TRANSIT) {
                    Res.string.paymentStatusRefundPending
                } else {
                    Res.string.paymentStatusRefunded
                },
                refund.text(),
            )
            refundReason(refund.reasonCode)?.let { ShifaDetailRow(Res.string.refundReason, stringResource(it)) }
        }
    }

@Composable
internal fun Message(text: String) =
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = ShifaColors.Text.Tertiary,
        textAlign = TextAlign.Center,
    )
