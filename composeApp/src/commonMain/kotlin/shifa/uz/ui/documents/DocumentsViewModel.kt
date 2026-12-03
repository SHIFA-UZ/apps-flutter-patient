package shifa.uz.ui.documents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.documentDeleted
import shifa.composeapp.generated.resources.documentUploadedSuccessfully
import shifa.composeapp.generated.resources.enterDocumentTitle
import shifa.uz.data.analytics.Analytics
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.analytics.AnalyticsTracker
import shifa.uz.data.analytics.analyticsReason
import shifa.uz.data.analytics.fileType
import shifa.uz.data.analytics.sizeKbBucket
import shifa.uz.data.api.toUserMessage
import shifa.uz.data.documents.DocumentsRepository
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.PatientDocument
import shifa.uz.utils.formatDate
import shifa.uz.utils.getCurrentInstant

private val EXTENSION = Regex("\\.(pdf|jpe?g|png|gif|webp|heic)$", RegexOption.IGNORE_CASE)

class DocumentsViewModel(
    private val documents: DocumentsRepository = DocumentsRepository(),
    private val analytics: AnalyticsTracker = Analytics,
) : ViewModel() {
    private val _state = MutableStateFlow(DocumentsUiState())

    /** Pull to refresh (events.md §8). */
    fun refresh() {
        analytics.track(AnalyticsEvent.DocumentsRefreshed)
        load()
    }

    val state: StateFlow<DocumentsUiState> = _state.asStateFlow()

    // F1 answered 401, as on Home.
    private val _signedOut = Channel<Unit>(Channel.BUFFERED)
    val signedOut: Flow<Unit> = _signedOut.receiveAsFlow()

    private fun update(transform: DocumentsUiState.() -> DocumentsUiState) {
        _state.value = _state.value.transform()
    }

    /** The notice has faded, so the same one can show again. */
    fun clearNotice() = update { copy(notice = null) }

    /** F1, on first open and pull to refresh. The list stays on screen meanwhile. */
    fun load() {
        if (_state.value.isLoading) return
        update { copy(isLoading = true) }
        viewModelScope.launch {
            documents.getDocuments().fold(
                onSuccess = { update { copy(isLoading = false, documents = it, error = null) } },
                onFailure = {
                    update { copy(isLoading = false, error = it.toUserMessage(), notice = null) }
                    if (it is ApiException.Unauthorized) _signedOut.send(Unit)
                },
            )
        }
    }

    fun search(query: String) = update { copy(query = query) }

    /** An error with no request behind it (camera access denied): in the popup when it's open ("Change"). */
    fun showError(error: StringResource) =
        update { draft?.let { copy(draft = it.copy(error = error)) } ?: copy(error = error, notice = null) }

    /** Null is All. */
    fun filterBy(category: String?) {
        update { copy(category = category) }
        analytics.track(AnalyticsEvent.DocumentsFiltered(category ?: "all", _state.value.shown.size))
    }

    /**
     * A picked file opens the popup, or replaces the popup's file ("Change"). A title the user typed is kept. A file is
     * titled by its name; a photo by [photoWord] ("Photo" in the app's language) and today's date, as the pickers name
     * photos "20.jpg" (Android's photo picker: the media id) or "photo.jpg".
     */
    fun pick(
        fileName: String,
        bytes: ByteArray,
        source: String = "file", // `camera` / `photo` / `file` (events.md §8)
        photoWord: String? = null,
    ) {
        val draft = _state.value.draft
        if (_state.value.isUploading) return
        analytics.track(
            if (draft == null) AnalyticsEvent.DocumentUploadStarted(source) else AnalyticsEvent.DocumentUploadChanged,
        )
        val defaultTitle =
            if (source != "file" && photoWord != null) {
                "$photoWord ${formatDate(getCurrentInstant().toLocalDateTime(TimeZone.currentSystemDefault()).date)}"
            } else {
                fileName.replace(EXTENSION, "")
            }
        val title = draft?.title?.takeIf { it != draft.defaultTitle } ?: defaultTitle
        update {
            copy(
                draft =
                    draft?.copy(
                        fileName = fileName,
                        bytes = bytes,
                        title = title,
                        defaultTitle = defaultTitle,
                        error = null,
                        source = source,
                    ) ?: UploadDraft(fileName, bytes, title, defaultTitle, source = source),
                error = null,
                notice = null,
            )
        }
    }

    fun editTitle(title: String) =
        update {
            copy(
                draft = draft?.copy(title = title, titleMissing = false, error = null),
            )
        }

    /** Picking the chosen type again clears it (11 quirk 8). */
    fun selectCategory(code: String) =
        update { copy(draft = draft?.copy(category = code.takeIf { it != draft.category })) }

    fun cancelUpload() {
        if (_state.value.isUploading) return
        if (_state.value.draft != null) analytics.track(AnalyticsEvent.DocumentUploadCancelled)
        update { copy(draft = null) }
    }

    /** F2. A failure keeps the popup open and the list as it was (11 quirk 6). */
    fun upload() {
        val s = _state.value
        val draft = s.draft ?: return
        if (s.isUploading) return
        val title = draft.title.trim()
        if (title.isEmpty()) {
            analytics.track(AnalyticsEvent.DocumentUploadFailed("title_missing"))
            return update {
                copy(draft = draft.copy(titleMissing = true, error = Res.string.enterDocumentTitle))
            }
        }
        update { copy(isUploading = true, draft = draft.copy(error = null)) }
        viewModelScope.launch {
            documents.upload(draft.bytes, draft.fileName, title, draft.category).fold(
                onSuccess = {
                    analytics.track(
                        AnalyticsEvent.DocumentUploaded(
                            source = draft.source,
                            fileType = fileType(draft.fileName.substringAfterLast('.', "")),
                            category = draft.category ?: "none",
                            sizeKbBucket = sizeKbBucket(draft.bytes.size.toLong()),
                            titleEdited = title != draft.defaultTitle,
                            at = getCurrentInstant().toString(),
                        ),
                    )
                    update {
                        copy(
                            isUploading = false,
                            draft = null,
                            documents = listOf(it) + documents.orEmpty(),
                            error = null,
                            notice = Res.string.documentUploadedSuccessfully,
                        )
                    }
                },
                onFailure = {
                    analytics.track(AnalyticsEvent.DocumentUploadFailed(it.analyticsReason()))
                    update {
                        copy(
                            isUploading = false,
                            draft = this.draft?.copy(error = it.toUserMessage()),
                        )
                    }
                },
            )
        }
    }

    /** F3 from a swipe; the card only swipes for the patient's own uploads. A failure puts the card back with the error. */
    fun delete(document: PatientDocument) {
        val id = document.id
        if (id.isBlank() || id in _state.value.deleting) return
        update { copy(deleting = deleting + id, error = null, notice = null) }
        viewModelScope.launch {
            documents.delete(id).fold(
                onSuccess = {
                    analytics.track(AnalyticsEvent.DocumentDeleted("swipe"))
                    onDeleted(id)
                },
                onFailure = {
                    analytics.track(AnalyticsEvent.DocumentDeleteFailed("swipe", it.analyticsReason()))
                    update { copy(deleting = deleting - id, error = it.toUserMessage()) }
                    if (it is ApiException.Unauthorized) _signedOut.send(Unit)
                },
            )
        }
    }

    /** [id] is gone (F3), from a swipe or the viewer. */
    fun onDeleted(id: String) =
        update {
            copy(
                documents = documents?.filterNot { it.id == id },
                deleting = deleting - id,
                error = null,
                notice = Res.string.documentDeleted,
            )
        }
}
