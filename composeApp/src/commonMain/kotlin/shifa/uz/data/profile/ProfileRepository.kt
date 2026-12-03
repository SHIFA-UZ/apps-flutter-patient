package shifa.uz.data.profile

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import shifa.uz.data.api.ApiConfig
import shifa.uz.data.api.FAILED_TO_DELETE_ACCOUNT
import shifa.uz.data.api.FAILED_TO_LOAD_PROFILE
import shifa.uz.data.api.FAILED_TO_UPDATE_PROFILE
import shifa.uz.data.api.FAILED_TO_UPLOAD_PHOTO
import shifa.uz.data.api.apiCall
import shifa.uz.data.api.appendFile
import shifa.uz.data.api.httpClient
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.DeleteAccountChallenge
import shifa.uz.data.model.DeleteAccountConfirmRequest
import shifa.uz.data.model.OtpChannel
import shifa.uz.data.model.PatientProfile
import shifa.uz.data.model.ProfileUpdate

private const val DELETION_TIMEOUT_MS = 10_000L

class ProfileRepository(
    private val client: HttpClient = httpClient,
) {
    /** P1. */
    suspend fun getProfile(): Result<PatientProfile> =
        apiCall(FAILED_TO_LOAD_PROFILE) { client.get(ApiConfig.Endpoints.PROFILE) }

    /** P2. Returns the updated profile. */
    suspend fun updateProfile(update: ProfileUpdate): Result<PatientProfile> =
        apiCall(FAILED_TO_UPDATE_PROFILE) {
            client.patch(ApiConfig.Endpoints.PROFILE) {
                contentType(ContentType.Application.Json)
                setBody(update)
            }
        }

    /**
     * P2 `{timeZone}` with the device zone when it differs from [patient]'s (15 §Time zone, 01 §timezone sync): the
     * backend and the doctor app read task times in it. Null when nothing was sent.
     */
    suspend fun syncTimeZone(
        patient: PatientProfile,
        zone: String = TimeZone.currentSystemDefault().id,
    ): Result<PatientProfile>? =
        if (zone.isBlank() || zone == patient.timeZone) null else updateProfile(ProfileUpdate(timeZone = zone))

    /** P5, 10 s timeout (14 §3.1.3). */
    suspend fun requestDeletion(): Result<DeleteAccountChallenge> =
        apiCall<DeleteAccountChallenge>(FAILED_TO_DELETE_ACCOUNT) {
            client.post(
                ApiConfig.Endpoints.DELETE_ACCOUNT_REQUEST,
            ) { timeout { requestTimeoutMillis = DELETION_TIMEOUT_MS } }
        }.mapCatching { if (it.challengeId.isBlank()) throw ApiException.ServerError(FAILED_TO_DELETE_ACCOUNT) else it }

    /** P5b: the deletion SMS code, sent to the account's own phone (the number P6 verifies against). */
    suspend fun sendDeletionSmsCode(): Result<Unit> =
        apiCall<String>(FAILED_TO_DELETE_ACCOUNT) {
            client.post(
                ApiConfig.Endpoints.DELETE_ACCOUNT_SMS_CODE,
            ) { timeout { requestTimeoutMillis = DELETION_TIMEOUT_MS } }
        }.map {}

    /** P6: the code with the e-mail it went to, or the SMS code alone. The response body is not read. */
    suspend fun confirmDeletion(
        challengeId: String,
        channel: OtpChannel,
        email: String,
        code: String,
    ): Result<Unit> =
        apiCall<String>(FAILED_TO_DELETE_ACCOUNT) {
            client.post(ApiConfig.Endpoints.DELETE_ACCOUNT_CONFIRM) {
                timeout { requestTimeoutMillis = DELETION_TIMEOUT_MS }
                contentType(ContentType.Application.Json)
                setBody(
                    if (channel == OtpChannel.Sms) {
                        DeleteAccountConfirmRequest(challengeId, smsOtp = code)
                    } else {
                        DeleteAccountConfirmRequest(challengeId, email, code)
                    },
                )
            }
        }.map {}

    /** P3. Returns the new photo URL. P4 `/profile/photo` is unverified and not used as a fallback. */
    suspend fun uploadPhoto(
        bytes: ByteArray,
        fileName: String,
    ): Result<String> =
        apiCall<String>(FAILED_TO_UPLOAD_PHOTO) {
            client.submitFormWithBinaryData(
                ApiConfig.Endpoints.PATIENT_PHOTO,
                formData { appendFile("file", bytes, fileName) },
            )
        }.mapCatching { photoUrl(it) ?: throw ApiException.ServerError(FAILED_TO_UPLOAD_PHOTO) }

    /** P3, then P2 with the new URL (14 §2.3). Returns the updated profile. */
    suspend fun changePhoto(
        bytes: ByteArray,
        fileName: String,
    ): Result<PatientProfile> {
        val url = uploadPhoto(bytes, fileName).getOrElse { return Result.failure(it) }
        return updateProfile(ProfileUpdate(photoUrl = url))
    }
}

/** P3 answers `{"photoUrl": "…"}` or a bare URL, quoted or not. */
internal fun photoUrl(body: String): String? {
    val json = runCatching { Json.parseToJsonElement(body) }.getOrElse { return body.trim().ifEmpty { null } }
    val url = if (json is JsonObject) json["photoUrl"] else json
    return (url as? JsonPrimitive)?.contentOrNull?.ifBlank { null }
}
