package shifa.uz.ui.billing

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.errorNetworkConnection
import shifa.uz.ui.widgets.PreviewTheme

// Two months; every row state of samplePayments (reserved and unknown ones, the long wrapping amount last).
@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun BillingHistoryLoadedPreview() =
    PreviewTheme { BillingHistoryScreenContent(BillingHistoryUiState(samplePayments)) }

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun BillingHistoryLoadingPreview() =
    PreviewTheme { BillingHistoryScreenContent(BillingHistoryUiState(isLoading = true)) }

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun BillingHistoryEmptyPreview() =
    PreviewTheme {
        BillingHistoryScreenContent(BillingHistoryUiState(emptyList(), filter = BillingFilter.Refunds))
    }

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun BillingHistoryUnavailablePreview() =
    PreviewTheme { BillingHistoryScreenContent(BillingHistoryUiState(emptyList(), unavailable = true)) }

@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun BillingHistoryErrorPreview() =
    PreviewTheme { BillingHistoryScreenContent(BillingHistoryUiState(error = Res.string.errorNetworkConnection)) }

// A next page or a refresh failed: the list stays, the banner on top, Retry at the list's end.
@Preview(widthDp = 393, heightDp = 852)
@Composable
internal fun BillingHistoryPageFailedPreview() =
    PreviewTheme {
        BillingHistoryScreenContent(
            BillingHistoryUiState(samplePayments.take(2), error = Res.string.errorNetworkConnection),
        )
    }
