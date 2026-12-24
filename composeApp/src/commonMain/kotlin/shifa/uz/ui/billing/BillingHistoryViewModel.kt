package shifa.uz.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import shifa.uz.data.analytics.Analytics
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.AnalyticsTracker
import shifa.uz.data.analytics.analyticsName
import shifa.uz.data.analytics.analyticsReason
import shifa.uz.data.api.toUserMessage
import shifa.uz.data.model.ApiException
import shifa.uz.data.payments.PaymentsRepository

/** Billing History: the inbox's paging (`NotificationsViewModel`) with a server-side filter chip. */
class BillingHistoryViewModel(
    private val repository: PaymentsRepository = PaymentsRepository(),
    private val analytics: AnalyticsTracker = Analytics,
) : ViewModel() {
    private var viewed = false
    private val _state = MutableStateFlow(BillingHistoryUiState())
    val state: StateFlow<BillingHistoryUiState> = _state.asStateFlow()

    private val _signedOut = Channel<Unit>(Channel.BUFFERED)
    val signedOut: Flow<Unit> = _signedOut.receiveAsFlow()

    private var firstPage: Job? = null
    private var nextPage: Job? = null

    init {
        refresh()
    }

    private fun update(transform: BillingHistoryUiState.() -> BillingHistoryUiState) {
        _state.value = _state.value.transform()
    }

    /** A chip: the first page again, with its filter. A page on its way for the old chip is dropped. */
    fun select(filter: BillingFilter) {
        if (filter == _state.value.filter) return
        analytics.track(AnalyticsEvent.BillingFilterSelected(filter.analyticsName()))
        firstPage?.cancel()
        nextPage?.cancel()
        // isLoading = false: the cancelled first page never clears it, and refresh() returns while it is set.
        update {
            copy(
                filter = filter,
                payments = null,
                isLoading = false,
                isLoadingMore = false,
                error = null,
                unavailable = false,
            )
        }
        refresh()
    }

    /** Page 0 of the current chip: the first load, pull to refresh and Retry. The list stays on screen meanwhile. */
    fun refresh() {
        if (_state.value.isLoading) return
        nextPage?.cancel()
        update { copy(isLoading = true, isLoadingMore = false, error = null) } // no old error over the new try
        val filter = _state.value.filter
        firstPage =
            viewModelScope.launch {
                repository.getPayments(0, filter.code).fold(
                    onSuccess = {
                        if (!viewed) {
                            viewed = true
                            analytics.track(AnalyticsEvent.BillingHistoryViewed(it.items.size, !it.last))
                        }
                        update {
                            copy(
                                payments = it.items,
                                page = 0,
                                hasMore = !it.last,
                                isLoading = false,
                                unavailable = false,
                                error = null,
                            )
                        }
                    },
                    onFailure = {
                        if (it is ApiException.NotFound) {
                            // The route is missing (a backend before the release): say so, no error, no paging.
                            analytics.track(AnalyticsEvent.BillingHistoryFailed(it.analyticsReason()))
                            update {
                                copy(
                                    payments = emptyList(),
                                    unavailable = true,
                                    error = null,
                                    hasMore = false,
                                    isLoading = false,
                                )
                            }
                        } else {
                            fail(it)
                        }
                    },
                )
            }
    }

    /** The next page at the list's end. A ref already shown is skipped; a failure stops the paging until a refresh. */
    fun loadMore() {
        val current = _state.value
        if (current.payments == null || !current.hasMore || current.isLoadingMore || current.isLoading) return
        update { copy(isLoadingMore = true) }
        nextPage =
            viewModelScope.launch {
                repository.getPayments(current.page + 1, current.filter.code).fold(
                    onSuccess = { next ->
                        update {
                            val shown = payments.orEmpty()
                            val refs = shown.map { it.ref }.toSet()
                            copy(
                                payments = shown + next.items.filter { it.ref !in refs },
                                page = current.page + 1,
                                hasMore = !next.last,
                                isLoadingMore = false,
                            )
                        }
                    },
                    onFailure = { fail(it) },
                )
            }
    }

    // The list stays; paging stops (the inbox keeps hasMore here, this page does not). After a 404 there is no list to
    // keep: the error and Retry replace the "not available" text.
    private suspend fun fail(e: Throwable) {
        analytics.track(AnalyticsEvent.BillingHistoryFailed(e.analyticsReason()))
        update {
            copy(
                payments = payments.takeUnless { unavailable },
                unavailable = false,
                isLoading = false,
                isLoadingMore = false,
                hasMore = false,
                error = e.toUserMessage(),
            )
        }
        if (e is ApiException.Unauthorized) _signedOut.send(Unit)
    }
}
