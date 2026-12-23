package shifa.uz.ui.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.billingEmptyBody
import shifa.composeapp.generated.resources.billingEmptyPayments
import shifa.composeapp.generated.resources.billingEmptyPaymentsBody
import shifa.composeapp.generated.resources.billingEmptyRefunds
import shifa.composeapp.generated.resources.billingEmptyRefundsBody
import shifa.composeapp.generated.resources.billingEmptyTitle
import shifa.composeapp.generated.resources.billingHistory
import shifa.composeapp.generated.resources.billingUnavailable
import shifa.composeapp.generated.resources.monthsStandalone
import shifa.composeapp.generated.resources.retry
import shifa.uz.data.analytics.Analytics
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.AnalyticsScreen
import shifa.uz.data.model.Payment
import shifa.uz.ui.notifications.Empty
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaDimens
import shifa.uz.ui.theme.ShifaSize
import shifa.uz.ui.theme.ShifaSpacing
import shifa.uz.ui.theme.ShifaTextStyles
import shifa.uz.ui.theme.lineBox
import shifa.uz.ui.widgets.Banners
import shifa.uz.ui.widgets.ShifaCardSkeleton
import shifa.uz.ui.widgets.ShifaCarousel
import shifa.uz.ui.widgets.ShifaChip
import shifa.uz.ui.widgets.ShifaListSkeleton
import shifa.uz.ui.widgets.ShifaPageElement
import shifa.uz.ui.widgets.ShifaPageElementType
import shifa.uz.ui.widgets.ShifaSecondaryButton
import shifa.uz.ui.widgets.ShifaSubHeader
import shifa.uz.ui.widgets.TrackScreen

/** Profile → Billing History: the patient's payments by month, newest first, with server-side chips and paging. */
@Composable
fun BillingHistoryScreen(
    onBack: () -> Unit,
    onPayment: (ref: String) -> Unit,
    onSignedOut: () -> Unit,
    viewModel: BillingHistoryViewModel = viewModel { BillingHistoryViewModel() },
) {
    val state by viewModel.state.collectAsState()
    TrackScreen(AnalyticsScreen.BillingHistory)
    val signedOut by rememberUpdatedState(onSignedOut)
    LaunchedEffect(viewModel) { viewModel.signedOut.collect { signedOut() } }
    BillingHistoryScreenContent(
        state,
        onBack = onBack,
        onFilter = viewModel::select,
        onRefresh = viewModel::refresh,
        onRetry = {
            Analytics.track(AnalyticsEvent.RetryTapped("billing_history"))
            viewModel.refresh()
        },
        onPayment = { onPayment(it.ref) },
        onLoadMore = viewModel::loadMore,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BillingHistoryScreenContent(
    state: BillingHistoryUiState,
    onBack: () -> Unit = {},
    onFilter: (BillingFilter) -> Unit = {},
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = onRefresh,
    onPayment: (Payment) -> Unit = {},
    onLoadMore: () -> Unit = {},
) {
    // The next page when the end is reached (or the list is shorter than the screen), one request at a time.
    val scroll = rememberScrollState()
    val atEnd = !scroll.canScrollForward
    LaunchedEffect(atEnd, state.hasMore, state.isLoadingMore, state.isLoading, state.payments?.size) {
        if (atEnd && state.hasMore && !state.isLoadingMore && !state.isLoading && state.payments != null) onLoadMore()
    }
    LaunchedEffect(state.filter) { scroll.scrollTo(0) } // a new chip's list starts at its top
    Column(Modifier.fillMaxSize().background(ShifaColors.Bg.Surface).statusBarsPadding()) {
        ShifaPageElement(ShifaPageElementType.Header) {
            ShifaSubHeader(stringResource(Res.string.billingHistory), onBack = onBack)
        }
        ShifaPageElement(ShifaPageElementType.ActionTray) {
            ShifaCarousel(Modifier.fillMaxWidth()) {
                BillingFilter.entries.forEach {
                    ShifaChip(stringResource(it.title), it == state.filter, { onFilter(it) })
                }
            }
        }
        PullToRefreshBox(
            state.isLoading && state.payments != null,
            onRefresh,
            Modifier.weight(1f).background(ShifaColors.Bg.Canvas),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .navigationBarsPadding()
                    .padding(ShifaSpacing.Inset.Md),
                verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Banners(state.error)
                val payments = state.payments
                when {
                    payments == null && state.isLoading ->
                        ShifaListSkeleton(count = 6, gap = ShifaSpacing.Gap.Md) {
                            ShifaCardSkeleton(avatar = ShifaDimens.AppointmentAvatar, shadow = false)
                        }
                    // A failed first load offers a retry; the error is the banner's.
                    payments == null -> ShifaSecondaryButton(stringResource(Res.string.retry), onRetry)
                    // 404: the route is missing on this backend. No error and no retry; pull to refresh still works.
                    state.unavailable ->
                        Text(
                            stringResource(Res.string.billingUnavailable),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ShifaColors.Text.Tertiary,
                            textAlign = TextAlign.Center,
                        )
                    // Empty only when the history is complete: not before the next page, not after a failed one,
                    // not while a retry loads.
                    payments.isEmpty() && !state.hasMore && state.error == null && !state.isLoading ->
                        when (state.filter) {
                            BillingFilter.All -> Empty(Res.string.billingEmptyTitle, Res.string.billingEmptyBody)
                            // A payment with a refund is under Refunds, so this chip never says "no payments".
                            BillingFilter.Payments ->
                                Empty(Res.string.billingEmptyPayments, Res.string.billingEmptyPaymentsBody)
                            BillingFilter.Refunds ->
                                Empty(Res.string.billingEmptyRefunds, Res.string.billingEmptyRefundsBody)
                        }
                    else -> {
                        val months = stringArrayResource(Res.array.monthsStandalone)
                        state.groups.forEach { (month, rows) ->
                            month?.let { MonthHeader("${months[it.monthNumber - 1]} ${it.year}") }
                            rows.forEach { PaymentCard(it, onClick = { onPayment(it) }) }
                        }
                        if (state.isLoadingMore) {
                            CircularProgressIndicator(
                                Modifier.size(ShifaSize.S24),
                                ShifaColors.Icon.Brand,
                                ShifaSize.S2,
                            )
                        }
                        // Paging stopped on a failure: the list's end says so, not only the banner at its top.
                        if (state.error != null && !state.isLoading) {
                            ShifaSecondaryButton(stringResource(Res.string.retry), onRetry)
                        }
                    }
                }
            }
        }
    }
}

/** The inbox's `DayHeader` look. */
@Composable
private fun MonthHeader(text: String) {
    val style = ShifaTextStyles.profileName()
    Text(text, Modifier.fillMaxWidth().lineBox(style), style = style, color = ShifaColors.Text.Primary)
}
