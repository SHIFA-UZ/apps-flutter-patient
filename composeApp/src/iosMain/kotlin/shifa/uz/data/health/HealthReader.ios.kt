@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.UnsafeNumber::class)

package shifa.uz.data.health

import androidx.compose.runtime.Composable
import kotlinx.cinterop.convert
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.datetime.Instant
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSSortDescriptor
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970
import platform.HealthKit.HKCategorySample
import platform.HealthKit.HKCategoryType
import platform.HealthKit.HKCategoryTypeIdentifierSleepAnalysis
import platform.HealthKit.HKHealthStore
import platform.HealthKit.HKObjectQueryNoLimit
import platform.HealthKit.HKQuantitySample
import platform.HealthKit.HKQuantityType
import platform.HealthKit.HKQuantityTypeIdentifierHeartRate
import platform.HealthKit.HKQuantityTypeIdentifierStepCount
import platform.HealthKit.HKQuery
import platform.HealthKit.HKQueryOptionStrictStartDate
import platform.HealthKit.HKSampleQuery
import platform.HealthKit.HKSampleSortIdentifierStartDate
import platform.HealthKit.HKSampleType
import platform.HealthKit.HKStatistics
import platform.HealthKit.HKStatisticsCollectionQuery
import platform.HealthKit.HKStatisticsOptionCumulativeSum
import platform.HealthKit.HKUnit
import platform.HealthKit.countUnit
import platform.HealthKit.minuteUnit
import platform.HealthKit.predicateForSamplesWithStartDate
import shifa.uz.data.api.httpLogger
import shifa.uz.data.model.HealthSample
import shifa.uz.data.model.HealthSource
import shifa.uz.data.model.HealthTypes
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// 0 in bed and 2 awake are not sleep. 1 unspecified, 3 core, 4 deep, 5 REM are.
private val ASLEEP = setOf(1L, 3L, 4L, 5L)

private val bpmUnit = HKUnit.countUnit().unitDividedByUnit(HKUnit.minuteUnit())
private val countUnit = HKUnit.countUnit()

actual fun createHealthReader(): HealthReader = HealthKitReader

@Composable
actual fun BindHealthPermission() = Unit

private object HealthKitReader : HealthReader {
    private val store = HKHealthStore()

    override suspend fun read(
        start: Instant,
        end: Instant,
    ): HealthRead {
        if (!HKHealthStore.isHealthDataAvailable()) return HealthRead.Unavailable
        if (start >= end) return HealthRead.Samples(emptyList())
        val heart = HKQuantityType.quantityTypeForIdentifier(HKQuantityTypeIdentifierHeartRate)
        val steps = HKQuantityType.quantityTypeForIdentifier(HKQuantityTypeIdentifierStepCount)
        val sleep = HKCategoryType.categoryTypeForIdentifier(HKCategoryTypeIdentifierSleepAnalysis)
        if (heart == null || steps == null || sleep == null) return HealthRead.Failed
        val authorized =
            runCatching { requestRead(setOf(heart, steps, sleep)) }.getOrElse {
                httpLogger.log("FAILED to read health samples: $it")
                return HealthRead.Failed
            }
        if (!authorized) return HealthRead.Failed
        return runCatching {
            val from = start.toAppleDate()
            val to = end.toAppleDate()
            HealthRead.Samples(
                heartRate(heart, from, to) + stepBuckets(steps, from, to) + sleepSamples(sleep, from, to),
            )
        }.getOrElse {
            httpLogger.log("FAILED to read health samples: $it")
            HealthRead.Failed
        }
    }

    private suspend fun requestRead(types: Set<HKSampleType>): Boolean =
        suspendCancellableCoroutine { cont ->
            store.requestAuthorizationToShareTypes(typesToShare = null, readTypes = types) { _, error ->
                if (!cont.isActive) return@requestAuthorizationToShareTypes
                if (error == null) {
                    cont.resume(true)
                } else {
                    cont.resumeWithException(IllegalStateException(error.toString()))
                }
            }
        }

    private suspend fun heartRate(
        type: HKQuantityType,
        start: NSDate,
        end: NSDate,
    ): List<HealthSample> =
        query(type, start, end).mapNotNull { item ->
            val sample = item as? HKQuantitySample ?: return@mapNotNull null
            val bpm = sample.quantity.doubleValueForUnit(bpmUnit)
            if (bpm <= 0.0) return@mapNotNull null
            reading(HealthTypes.HEART_RATE, bpm, HealthTypes.BPM, sample.startDate, sample.endDate)
        }

    private suspend fun stepBuckets(
        type: HKQuantityType,
        start: NSDate,
        end: NSDate,
    ): List<HealthSample> {
        val buckets =
            suspendCancellableCoroutine { cont ->
                val query =
                    HKStatisticsCollectionQuery(
                        quantityType = type,
                        quantitySamplePredicate =
                            HKQuery.predicateForSamplesWithStartDate(
                                startDate = start,
                                endDate = end,
                                options = HKQueryOptionStrictStartDate,
                            ),
                        options = HKStatisticsOptionCumulativeSum,
                        anchorDate = start,
                        intervalComponents = oneHour(),
                    )
                query.setInitialResultsHandler { _, data, error ->
                    if (!cont.isActive) return@setInitialResultsHandler
                    if (error != null) {
                        cont.resumeWithException(IllegalStateException(error.toString()))
                    } else {
                        @Suppress("UNCHECKED_CAST")
                        cont.resume((data?.statistics() as? List<HKStatistics>).orEmpty())
                    }
                }
                store.executeQuery(query)
            }
        return buckets.mapNotNull { bucket ->
            val count = bucket.sumQuantity()?.doubleValueForUnit(countUnit) ?: 0.0
            if (count <= 0.0) return@mapNotNull null
            reading(HealthTypes.STEPS, count, HealthTypes.COUNT, bucket.startDate, bucket.endDate)
        }
    }

    private suspend fun sleepSamples(
        type: HKSampleType,
        start: NSDate,
        end: NSDate,
    ): List<HealthSample> =
        query(type, start, end).mapNotNull { item ->
            val sample = item as? HKCategorySample ?: return@mapNotNull null
            if (sample.value !in ASLEEP) return@mapNotNull null
            val from = sample.startDate.toKotlinInstant()
            val to = sample.endDate.toKotlinInstant()
            val minutes = (to.toEpochMilliseconds() - from.toEpochMilliseconds()) / 60_000.0
            if (minutes <= 0.0) return@mapNotNull null
            reading(HealthTypes.SLEEP, minutes, HealthTypes.MINUTES, sample.startDate, sample.endDate)
        }

    private suspend fun query(
        type: HKSampleType,
        start: NSDate,
        end: NSDate,
    ): List<*> =
        suspendCancellableCoroutine { cont ->
            val query =
                HKSampleQuery(
                    sampleType = type,
                    predicate =
                        HKQuery.predicateForSamplesWithStartDate(
                            startDate = start,
                            endDate = end,
                            options = HKQueryOptionStrictStartDate,
                        ),
                    limit = HKObjectQueryNoLimit,
                    sortDescriptors = listOf(NSSortDescriptor(HKSampleSortIdentifierStartDate, ascending = true)),
                ) { _, result, error ->
                    if (!cont.isActive) return@HKSampleQuery
                    if (error != null) {
                        cont.resumeWithException(IllegalStateException(error.toString()))
                    } else {
                        cont.resume(result.orEmpty())
                    }
                }
            store.executeQuery(query)
        }
}

private fun oneHour(): NSDateComponents = NSDateComponents().apply { hour = 1.convert() }

private fun reading(
    type: String,
    value: Double,
    unit: String,
    start: NSDate,
    end: NSDate,
) = HealthSample(
    type = type,
    value = value,
    unit = unit,
    startTime = start.toKotlinInstant().toString(),
    endTime = end.toKotlinInstant().toString(),
    source = HealthSource.APPLE_HEALTH,
)

private fun Instant.toAppleDate(): NSDate = NSDate.dateWithTimeIntervalSince1970(toEpochMilliseconds() / 1000.0)

private fun NSDate.toKotlinInstant(): Instant = Instant.fromEpochMilliseconds((timeIntervalSince1970 * 1000.0).toLong())
