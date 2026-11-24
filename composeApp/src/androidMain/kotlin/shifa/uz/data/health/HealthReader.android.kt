package shifa.uz.data.health

import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.datetime.Instant
import shifa.uz.data.api.httpLogger
import shifa.uz.data.model.HealthSample
import shifa.uz.data.model.HealthSource
import shifa.uz.data.model.HealthTypes
import java.time.Duration
import kotlin.coroutines.resume

private val READ_PERMISSIONS =
    setOf(
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
    )

private val ASLEEP =
    setOf(
        SleepSessionRecord.STAGE_TYPE_SLEEPING,
        SleepSessionRecord.STAGE_TYPE_LIGHT,
        SleepSessionRecord.STAGE_TYPE_DEEP,
        SleepSessionRecord.STAGE_TYPE_REM,
        SleepSessionRecord.STAGE_TYPE_UNKNOWN,
    )

private object HealthPermissionBridge {
    var launch: ((Set<String>) -> Unit)? = null
    var deliver: ((Set<String>) -> Unit)? = null
}

private lateinit var appContext: Context

/** Called from [shifa.uz.ShifaApp] before a sync can run. */
fun initHealthReader(context: Context) {
    appContext = context.applicationContext
}

actual fun createHealthReader(): HealthReader = HealthConnectReader

@Composable
actual fun BindHealthPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) BindHealthConnectPermission()
}

@Composable
private fun BindHealthConnectPermission() {
    val launcher =
        rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
            HealthPermissionBridge.deliver?.invoke(granted)
        }
    DisposableEffect(launcher) {
        HealthPermissionBridge.launch = { launcher.launch(it) }
        onDispose {
            HealthPermissionBridge.launch = null
            HealthPermissionBridge.deliver?.invoke(emptySet())
            HealthPermissionBridge.deliver = null
        }
    }
}

private object HealthConnectReader : HealthReader {
    override suspend fun read(
        start: Instant,
        end: Instant,
    ): HealthRead {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !::appContext.isInitialized) {
            return HealthRead.Unavailable
        }
        if (start >= end) return HealthRead.Samples(emptyList())
        val context = appContext
        if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) {
            return HealthRead.Unavailable
        }
        return try {
            val client = HealthConnectClient.getOrCreate(context)
            if (!ensurePermission(client)) return HealthRead.PermissionDenied
            readGranted(client, start.toJava(), end.toJava())
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            HealthRead.PermissionDenied
        } catch (e: Exception) {
            httpLogger.log("FAILED to read health samples: $e")
            HealthRead.Failed
        }
    }
}

private suspend fun ensurePermission(client: HealthConnectClient): Boolean {
    val missing = READ_PERMISSIONS - client.permissionController.getGrantedPermissions()
    if (missing.isEmpty()) return true
    val launch = HealthPermissionBridge.launch ?: return false
    val granted =
        suspendCancellableCoroutine { cont ->
            HealthPermissionBridge.deliver = { result ->
                HealthPermissionBridge.deliver = null
                if (cont.isActive) cont.resume(result)
            }
            cont.invokeOnCancellation { HealthPermissionBridge.deliver = null }
            launch(missing)
        }
    return READ_PERMISSIONS.all { it in granted }
}

private suspend fun readGranted(
    client: HealthConnectClient,
    start: java.time.Instant,
    end: java.time.Instant,
): HealthRead {
    val samples = mutableListOf<HealthSample>()
    val range = TimeRangeFilter.between(start, end)
    readHeartRate(client, range, samples)
    readSteps(client, start, end, samples)
    readSleep(client, range, samples)
    return HealthRead.Samples(samples)
}

private suspend fun readHeartRate(
    client: HealthConnectClient,
    range: TimeRangeFilter,
    out: MutableList<HealthSample>,
) {
    var token: String? = null
    do {
        val page =
            client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = range,
                    ascendingOrder = true,
                    pageSize = 500,
                    pageToken = token,
                ),
            )
        page.records.forEach { record ->
            record.samples.forEach { beat ->
                if (beat.beatsPerMinute > 0) {
                    out +=
                        sample(
                            HealthTypes.HEART_RATE,
                            beat.beatsPerMinute.toDouble(),
                            HealthTypes.BPM,
                            beat.time,
                            beat.time,
                        )
                }
            }
        }
        token = page.pageToken
    } while (token != null)
}

private suspend fun readSteps(
    client: HealthConnectClient,
    start: java.time.Instant,
    end: java.time.Instant,
    out: MutableList<HealthSample>,
) {
    val buckets =
        client.aggregateGroupByDuration(
            AggregateGroupByDurationRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                timeRangeSlicer = Duration.ofHours(1),
            ),
        )
    buckets.forEach { bucket ->
        val count = bucket.result[StepsRecord.COUNT_TOTAL] ?: 0L
        if (count > 0) {
            out += sample(HealthTypes.STEPS, count.toDouble(), HealthTypes.COUNT, bucket.startTime, bucket.endTime)
        }
    }
}

private suspend fun readSleep(
    client: HealthConnectClient,
    range: TimeRangeFilter,
    out: MutableList<HealthSample>,
) {
    var token: String? = null
    do {
        val page =
            client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = range,
                    ascendingOrder = true,
                    pageSize = 200,
                    pageToken = token,
                ),
            )
        page.records.forEach { session ->
            if (session.stages.isEmpty()) {
                out += sleepSample(session.startTime, session.endTime)
            } else {
                session.stages.filter { it.stage in ASLEEP }.forEach { stage ->
                    out += sleepSample(stage.startTime, stage.endTime)
                }
            }
        }
        token = page.pageToken
    } while (token != null)
}

private fun sleepSample(
    start: java.time.Instant,
    end: java.time.Instant,
): HealthSample =
    sample(
        HealthTypes.SLEEP,
        (end.toEpochMilli() - start.toEpochMilli()) / 60_000.0,
        HealthTypes.MINUTES,
        start,
        end,
    )

private fun sample(
    type: String,
    value: Double,
    unit: String,
    start: java.time.Instant,
    end: java.time.Instant,
) = HealthSample(
    type = type,
    value = value,
    unit = unit,
    startTime = start.toKotlin().toString(),
    endTime = end.toKotlin().toString(),
    source = HealthSource.HEALTH_CONNECT,
)

private fun Instant.toJava(): java.time.Instant = java.time.Instant.ofEpochMilli(toEpochMilliseconds())

private fun java.time.Instant.toKotlin(): Instant = Instant.fromEpochMilliseconds(toEpochMilli())
