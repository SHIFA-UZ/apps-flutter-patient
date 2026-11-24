package shifa.uz.data.health

import androidx.compose.runtime.Composable
import kotlinx.datetime.Instant
import shifa.uz.data.model.HealthSample

/** What a platform read returned. Shared code never touches HealthKit or Health Connect. */
sealed interface HealthRead {
    /** [more] is true when the platform stopped before the end of the window. */
    data class Samples(
        val samples: List<HealthSample>,
        val more: Boolean = false,
    ) : HealthRead

    data object PermissionDenied : HealthRead

    data object Unavailable : HealthRead

    data object Failed : HealthRead
}

/**
 * Reads heart rate, steps and sleep from the platform health store for [start, end).
 * Asks for read permission when it is missing. No background delivery.
 */
interface HealthReader {
    suspend fun read(
        start: Instant,
        end: Instant,
    ): HealthRead
}

/** The platform store. Profile passes it in; tests pass their own and never call [createHealthReader]. */
expect fun createHealthReader(): HealthReader

/** Used until Profile supplies [createHealthReader], so a ViewModel built in a test touches no platform API. */
fun unavailableHealthReader(): HealthReader =
    object : HealthReader {
        override suspend fun read(
            start: Instant,
            end: Instant,
        ): HealthRead = HealthRead.Unavailable
    }

/** Registers the Android permission callback while Profile is on screen. No-op on iOS. */
@Composable
expect fun BindHealthPermission()
