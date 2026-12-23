package shifa.uz.ui.billing

import androidx.compose.runtime.Stable
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.all
import shifa.composeapp.generated.resources.billingFilterRefunds
import shifa.composeapp.generated.resources.notificationFilterPayments
import shifa.uz.data.model.Payment

/** The chips; [code] is the server's `filter` parameter. The app never filters rows itself. */
enum class BillingFilter(
    val title: StringResource,
    val code: String,
) {
    All(Res.string.all, "ALL"),
    Payments(Res.string.notificationFilterPayments, "PAYMENTS"),
    Refunds(Res.string.billingFilterRefunds, "REFUNDS"),
}

@Stable
data class BillingHistoryUiState(
    val payments: List<Payment>? = null, // null until the first page
    val filter: BillingFilter = BillingFilter.All,
    val isLoading: Boolean = false,
    val page: Int = 0,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val unavailable: Boolean = false, // the route is missing (404)
    val error: StringResource? = null,
) {
    /**
     * Rows under the month of their server date (`paidOn`), in the server's order; a row without one stays with the row
     * above it. Key = the month's first day; null only when the first rows have no date. No time zone is read.
     */
    val groups: List<Pair<LocalDate?, List<Payment>>>
        get() {
            val out = mutableListOf<Pair<LocalDate?, MutableList<Payment>>>()
            payments.orEmpty().forEach { p ->
                val month = p.day?.let { LocalDate(it.year, it.month, 1) }
                if (out.isEmpty() || month != null && month != out.last().first) out += month to mutableListOf()
                out.last().second += p
            }
            return out
        }
}
