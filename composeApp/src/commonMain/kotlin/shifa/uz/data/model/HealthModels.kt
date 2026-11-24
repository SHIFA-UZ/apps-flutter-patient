package shifa.uz.data.model

import kotlinx.serialization.Serializable

/** One reading uploaded to `POST patients/me/wearable-samples`. Times are UTC ISO-8601. */
@Serializable
data class HealthSample(
    val type: String,
    val value: Double,
    val unit: String,
    val startTime: String,
    val endTime: String,
    val source: String,
)

/** `POST patients/me/wearable-samples` answer. A repeat of the same type, start and source counts as updated. */
@Serializable
data class WearableSampleSyncResult(
    val received: Int,
    val inserted: Int,
    val updated: Int,
)

object HealthTypes {
    const val HEART_RATE = "HEART_RATE"
    const val STEPS = "STEPS"
    const val SLEEP = "SLEEP"
    const val BPM = "bpm"
    const val COUNT = "count"
    const val MINUTES = "min"
}

object HealthSource {
    const val APPLE_HEALTH = "apple_health"
    const val HEALTH_CONNECT = "health_connect"
}
