package shifa.uz.data.health

import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import kotlinx.datetime.Instant
import shifa.uz.data.model.HealthSample

/** One manual sync looks at most this far, and posts at most this many samples (the backend allows 10000). */
internal const val HEALTH_SYNC_WINDOW_DAYS = 7
internal const val HEALTH_SYNC_CAP = 1000

private const val DAY_MS = 24L * 60 * 60 * 1000
private const val CURSOR = "health_sync_until_epoch_ms"

internal data class UploadBatch(
    val samples: List<HealthSample>,
    /** Where the next sync starts. Null means this window was covered, so the caller advances to its end. */
    val nextStart: Instant? = null,
)

/** Samples that start in [start, end), oldest first, capped for one POST. */
internal fun List<HealthSample>.readyToUpload(
    start: Instant,
    end: Instant,
): UploadBatch {
    val inWindow =
        mapNotNull { sample ->
            val sampleStart = runCatching { Instant.parse(sample.startTime) }.getOrNull() ?: return@mapNotNull null
            val sampleEnd = runCatching { Instant.parse(sample.endTime) }.getOrNull() ?: return@mapNotNull null
            if (sample.value > 0.0 && sampleStart >= start && sampleStart < end && sampleEnd >= sampleStart) {
                sample
            } else {
                null
            }
        }.sortedWith(compareBy({ it.startTime }, { it.endTime }, { it.type }))
    if (inWindow.size <= HEALTH_SYNC_CAP) return UploadBatch(inWindow)
    // Keep every sample that shares a start time, so the cursor (the next start) skips none of them.
    val boundary = inWindow[HEALTH_SYNC_CAP].startTime
    val taken = inWindow.filter { it.startTime < boundary }
    if (taken.isNotEmpty()) return UploadBatch(taken, Instant.parse(boundary))
    val same = inWindow.filter { it.startTime == boundary }
    val later = inWindow.firstOrNull { it.startTime > boundary }?.startTime
    return UploadBatch(same, later?.let(Instant::parse))
}

/** The end of this tap's window: at most [HEALTH_SYNC_WINDOW_DAYS] after [start], and never past [now]. */
internal fun healthSyncWindowEnd(
    start: Instant,
    now: Instant,
): Instant {
    val cap = Instant.fromEpochMilliseconds(start.toEpochMilliseconds() + HEALTH_SYNC_WINDOW_DAYS * DAY_MS)
    return if (cap < now) cap else now
}

/** Last sample end we successfully uploaded. Missing means the first sync looks back one window. */
class HealthSyncCursor(
    private val settings: Settings = Settings(),
) {
    fun since(now: Instant): Instant =
        settings.getLongOrNull(CURSOR)?.let(Instant::fromEpochMilliseconds)
            ?: Instant.fromEpochMilliseconds(now.toEpochMilliseconds() - HEALTH_SYNC_WINDOW_DAYS * DAY_MS)

    fun advanceTo(instant: Instant) {
        val next = instant.toEpochMilliseconds()
        val current = settings.getLongOrNull(CURSOR) ?: Long.MIN_VALUE
        if (next > current) settings[CURSOR] = next
    }

    fun clear() {
        settings.remove(CURSOR)
    }
}
