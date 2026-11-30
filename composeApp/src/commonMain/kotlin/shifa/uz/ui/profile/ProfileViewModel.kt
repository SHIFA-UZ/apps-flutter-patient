package shifa.uz.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import org.jetbrains.compose.resources.StringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.deleteAccountNoChannel
import shifa.composeapp.generated.resources.healthSyncDenied
import shifa.composeapp.generated.resources.healthSyncDone
import shifa.composeapp.generated.resources.healthSyncFailed
import shifa.composeapp.generated.resources.healthSyncNone
import shifa.composeapp.generated.resources.healthSyncUnavailable
import shifa.composeapp.generated.resources.languageChanged
import shifa.composeapp.generated.resources.passwordChangedSuccess
import shifa.composeapp.generated.resources.profilePhotoUpdatedSuccessfully
import shifa.uz.data.analytics.Analytics
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.AnalyticsSettings
import shifa.uz.data.analytics.AnalyticsTracker
import shifa.uz.data.analytics.analyticsReason
import shifa.uz.data.api.toUserMessage
import shifa.uz.data.health.HealthRead
import shifa.uz.data.health.HealthReader
import shifa.uz.data.health.HealthRepository
import shifa.uz.data.health.HealthSyncCursor
import shifa.uz.data.health.healthSyncWindowEnd
import shifa.uz.data.health.readyToUpload
import shifa.uz.data.health.unavailableHealthReader
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.PatientProfile
import shifa.uz.data.model.ProfileUpdate
import shifa.uz.data.profile.ProfileRepository
import shifa.uz.data.storage.AppLanguage
import shifa.uz.data.storage.LanguageStorage
import shifa.uz.data.storage.languageStorage
import shifa.uz.utils.ImagePickerResult
import shifa.uz.utils.getCurrentInstant

enum class ProfileEvent { SignedOut, Changed }

class ProfileViewModel(
    private val profile: ProfileRepository = ProfileRepository(),
    private val languages: LanguageStorage = languageStorage,
    private val analyticsSettings: AnalyticsSettings = AnalyticsSettings(),
    private val analytics: AnalyticsTracker = Analytics,
    private val setAnalyticsOptedOut: (Boolean, PatientProfile?) -> Unit = Analytics::setOptedOut,
    private val identify: (PatientProfile) -> Unit = Analytics::identify,
    private val health: HealthRepository = HealthRepository(),
    private val healthReader: HealthReader = unavailableHealthReader(),
    private val healthCursor: HealthSyncCursor = HealthSyncCursor(),
    private val clock: () -> Instant = ::getCurrentInstant,
) : ViewModel() {
    private val _state =
        MutableStateFlow(
            ProfileUiState(language = languages.language.value, shareUsageData = !analyticsSettings.optedOut),
        )
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    // SignedOut: P1 answered 401, as on Home. Changed: Home's name and avatar are stale.
    private val _events = Channel<ProfileEvent>(Channel.BUFFERED)
    val events: Flow<ProfileEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch { languages.language.collect { update { copy(language = it) } } }
        load()
    }

    private fun update(transform: ProfileUiState.() -> ProfileUiState) {
        _state.value = _state.value.transform()
    }

    /** Pull to refresh (events.md §12). */
    fun refresh() {
        analytics.track(AnalyticsEvent.ProfileRefreshed)
        load()
    }

    /** P1, also pull to refresh. The last profile stays on screen meanwhile (14 Q13). */
    fun load() {
        if (_state.value.isLoading) return
        update { copy(isLoading = true) }
        viewModelScope.launch {
            profile.getProfile().fold(
                onSuccess = { update { copy(isLoading = false, profile = it, error = null) } },
                onFailure = {
                    update { copy(isLoading = false, error = it.toUserMessage(), notice = null) }
                    if (it is ApiException.Unauthorized) _events.send(ProfileEvent.SignedOut)
                },
            )
        }
    }

    fun showDialog(dialog: ProfileDialog) = update { copy(dialog = dialog) }

    fun dismissDialog() {
        if (!_state.value.isRequestingDeletion) update { copy(dialog = null) }
    }

    /** 14 §3.1.1. The app language is local; the PATCH only tells the backend, errors ignored. */
    fun selectLanguage(language: AppLanguage) {
        val from = languages.language.value
        if (language != from) analytics.track(AnalyticsEvent.LanguageChanged(from.code, language.code, "profile"))
        languages.set(language)
        // The person's `language` follows (docs/posthog/events.md §1.2); Edit profile's path goes through Home.
        _state.value.profile?.let(identify)
        update { copy(dialog = null, error = null, notice = Res.string.languageChanged) }
        viewModelScope.launch { profile.updateProfile(ProfileUpdate(language = language.code)) }
    }

    /**
     * docs/posthog/privacy.md §4: off sends `analytics_opted_out` as the last event, then opts the SDK out; on opts
     * back in (re-identifying the patient) and sends `analytics_opted_in` as the first.
     */
    fun setShareUsageData(on: Boolean) {
        if (on == _state.value.shareUsageData) return
        analyticsSettings.optedOut = !on
        update { copy(shareUsageData = on) }
        if (on) {
            setAnalyticsOptedOut(false, _state.value.profile)
            analytics.track(AnalyticsEvent.AnalyticsOptedIn)
        } else {
            analytics.track(AnalyticsEvent.AnalyticsOptedOut)
            setAnalyticsOptedOut(true, null)
        }
    }

    /** 14 §2.3. Null is a cancelled pick. */
    fun uploadPhoto(picked: ImagePickerResult?) {
        if (picked == null || _state.value.isUploading) return
        update { copy(isUploading = true, error = null, notice = null) }
        viewModelScope.launch {
            profile.changePhoto(picked.fileBytes, picked.fileName).fold(
                onSuccess = {
                    analytics.track(AnalyticsEvent.ProfilePhotoUpdated("profile"))
                    onProfileChanged(it, Res.string.profilePhotoUpdatedSuccessfully)
                },
                onFailure = {
                    analytics.track(AnalyticsEvent.ProfilePhotoFailed("profile", it.analyticsReason()))
                    update { copy(isUploading = false, error = it.toUserMessage()) }
                },
            )
        }
    }

    /** From here or from Edit profile; [notice] is what to show on this page. */
    fun onProfileChanged(
        updated: PatientProfile,
        notice: StringResource? = null,
    ) {
        update { copy(profile = updated, isUploading = false, error = null, notice = notice) }
        _events.trySend(ProfileEvent.Changed)
    }

    /**
     * 14 §3.1.3: P5, then the code page. The code goes to the e-mail, or by SMS for an account without one; an
     * account that can get neither is told to add an e-mail instead of landing on a page that cannot work.
     */
    fun requestDeletion() {
        val s = _state.value
        if (s.isRequestingDeletion) return
        update { copy(isRequestingDeletion = true) }
        viewModelScope.launch {
            val result = profile.requestDeletion()
            val noChannel = result.getOrNull()?.let { it.channel(s.email, s.phone) == null } == true
            analytics.track(
                result.fold(
                    onSuccess = {
                        if (noChannel) {
                            AnalyticsEvent.AccountDeletionFailed("request", "email_required")
                        } else {
                            AnalyticsEvent.AccountDeletionStarted
                        }
                    },
                    onFailure = { AnalyticsEvent.AccountDeletionFailed("request", it.analyticsReason()) },
                ),
            )
            update {
                copy(
                    isRequestingDeletion = false,
                    dialog = null,
                    deletion = result.getOrNull().takeUnless { noChannel },
                    error =
                        if (noChannel) Res.string.deleteAccountNoChannel else result.exceptionOrNull()?.toUserMessage(),
                    notice = null,
                )
            }
        }
    }

    fun closeDeletion() = update { copy(deletion = null) }

    fun onPasswordChanged() = update { copy(error = null, notice = Res.string.passwordChangedSuccess) }

    /** Profile → Sync now. One window per tap; nothing runs in the background. */
    fun syncHealth() {
        if (_state.value.isSyncing) return
        update { copy(isSyncing = true, error = null, notice = null) }
        viewModelScope.launch {
            val now = clock()
            val start = healthCursor.since(now)
            if (start >= now) {
                update { copy(isSyncing = false, notice = Res.string.healthSyncNone) }
                return@launch
            }
            val end = healthSyncWindowEnd(start, now)
            when (val read = healthReader.read(start, end)) {
                HealthRead.Unavailable -> finish(error = Res.string.healthSyncUnavailable)
                HealthRead.PermissionDenied -> finish(error = Res.string.healthSyncDenied)
                HealthRead.Failed -> finish(error = Res.string.healthSyncFailed)
                is HealthRead.Samples -> deliver(read, start, end, now)
            }
        }
    }

    private suspend fun deliver(
        read: HealthRead.Samples,
        start: Instant,
        end: Instant,
        now: Instant,
    ) {
        val batch = read.samples.readyToUpload(start, end)
        if (batch.samples.isEmpty()) {
            if (read.more) {
                finish(error = Res.string.healthSyncFailed)
            } else {
                healthCursor.advanceTo(end)
                finish(notice = if (end >= now) Res.string.healthSyncNone else Res.string.healthSyncDone)
            }
            return
        }
        health.upload(batch.samples).fold(
            onSuccess = {
                // A reader that stopped early must not jump the cursor to the window end.
                val through = batch.nextStart ?: if (read.more) start else end
                if (through > start) healthCursor.advanceTo(through)
                finish(notice = Res.string.healthSyncDone)
            },
            onFailure = { finish(error = it.toUserMessage()) },
        )
    }

    private fun finish(
        error: StringResource? = null,
        notice: StringResource? = null,
    ) = update { copy(isSyncing = false, error = error, notice = notice) }
}
