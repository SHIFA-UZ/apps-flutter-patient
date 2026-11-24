package shifa.uz.data.health

import com.google.common.truth.Truth.assertThat
import com.russhwolf.settings.MapSettings
import kotlinx.datetime.Instant
import org.junit.Test
import shifa.uz.data.model.HealthSample

class HealthSyncTest {
    private val start = Instant.parse("2026-11-17T12:00:00Z")
    private val end = Instant.parse("2026-11-24T12:00:00Z")

    @Test
    fun `a sample before the window or with no value is not uploaded`() {
        val batch =
            listOf(
                sample("2026-11-17T11:00:00Z"),
                sample("2026-11-20T01:00:00Z", value = 0.0),
                sample("2026-11-20T02:00:00Z"),
                sample("not-a-time"),
            ).readyToUpload(start, end)

        assertThat(batch.samples.map { it.startTime }).containsExactly("2026-11-20T02:00:00Z")
        assertThat(batch.nextStart).isNull()
    }

    @Test
    fun `the cap keeps every sample that shares the last included start`() {
        val first =
            (0 until HEALTH_SYNC_CAP).map {
                sample(
                    "2026-11-20T00:00:00Z",
                    end = plusSeconds(it),
                    type = "STEPS",
                )
            }
        val later = sample("2026-11-20T01:00:00Z", type = "HEART_RATE")
        val batch = (first + later).readyToUpload(start, end)

        assertThat(batch.samples).hasSize(HEALTH_SYNC_CAP)
        assertThat(batch.samples.map { it.type }.distinct()).containsExactly("STEPS")
        assertThat(batch.nextStart).isEqualTo(Instant.parse("2026-11-20T01:00:00Z"))
    }

    @Test
    fun `the cursor moves forward and a logout clears it`() {
        val settings = MapSettings()
        val cursor = HealthSyncCursor(settings)
        val now = end

        assertThat(cursor.since(now)).isEqualTo(start)
        cursor.advanceTo(Instant.parse("2026-11-20T00:00:00Z"))
        cursor.advanceTo(Instant.parse("2026-11-18T00:00:00Z"))
        assertThat(cursor.since(now)).isEqualTo(Instant.parse("2026-11-20T00:00:00Z"))

        cursor.clear()
        assertThat(cursor.since(now)).isEqualTo(start)
    }

    @Test
    fun `the window is at most seven days and never past now`() {
        assertThat(healthSyncWindowEnd(start, end)).isEqualTo(end)
        val earlier = Instant.parse("2026-11-01T00:00:00Z")
        assertThat(healthSyncWindowEnd(earlier, end)).isEqualTo(Instant.parse("2026-11-08T00:00:00Z"))
    }

    private fun plusSeconds(index: Int): String {
        val second = index % 60
        val minute = index / 60
        return "2026-11-20T%02d:%02d:00Z".format(minute, second)
    }

    private fun sample(
        startTime: String,
        end: String = startTime,
        value: Double = 72.0,
        type: String = "HEART_RATE",
    ) = HealthSample(type, value, "bpm", startTime, end, "apple_health")
}
