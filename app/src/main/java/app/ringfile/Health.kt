package app.ringfile

import android.annotation.TargetApi
import android.content.Context
import android.content.pm.PackageManager
import android.health.connect.AggregateRecordsRequest
import android.health.connect.AggregateRecordsResponse
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.ReadRecordsRequestUsingFilters
import android.health.connect.ReadRecordsResponse
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.HydrationRecord
import android.health.connect.datatypes.SleepSessionRecord
import android.health.connect.datatypes.StepsRecord
import android.health.connect.datatypes.units.Volume
import android.os.Build
import android.os.OutcomeReceiver
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

// Read only, and only while the app is open. Uses Android's own Health Connect, which needs Android 14.

val HealthPermissions = arrayOf(
    "android.permission.health.READ_STEPS",
    "android.permission.health.READ_HYDRATION",
    "android.permission.health.READ_SLEEP",
)

fun healthThere() = Build.VERSION.SDK_INT >= 34
fun healthAllowed(c: Context) =
    healthThere() && HealthPermissions.any { c.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

@TargetApi(34)
private suspend fun <T : Any> ask(call: (OutcomeReceiver<T, HealthConnectException>) -> Unit): T = suspendCoroutine { waiting ->
    call(object : OutcomeReceiver<T, HealthConnectException> {
        override fun onResult(result: T) = waiting.resume(result)
        override fun onError(error: HealthConnectException) = waiting.resumeWithException(error)
    })
}

private fun instant(t: LocalDateTime): Instant = t.atZone(ZoneId.systemDefault()).toInstant()
private fun local(i: Instant): LocalDateTime = LocalDateTime.ofInstant(i, ZoneId.systemDefault())
private fun range(from: Instant, to: Instant) = TimeInstantRangeFilter.Builder().setStartTime(from).setEndTime(to).build()

/** Brings in the last two weeks, then ticks what the numbers show is done. */
suspend fun syncHealth(c: Context, store: Store, today: LocalDate) {
    if (Build.VERSION.SDK_INT >= 34 && healthAllowed(c)) read(c, store, today)
    settle(store, today)
}

@TargetApi(34)
private suspend fun read(c: Context, store: Store, today: LocalDate) {
    val health = c.getSystemService(HealthConnectManager::class.java) ?: return
    val steps = mutableMapOf<LocalDate, Double>()
    val water = mutableMapOf<LocalDate, Double>()
    val now = Instant.now()
    for (i in 0L..13L) {
        val day = today.minusDays(i)
        // a day runs from 04:00 to 04:00, like the rest of the app
        val from = instant(day.atTime(4, 0))
        val to = minOf(instant(day.plusDays(1).atTime(4, 0)), now)
        if (from >= to) continue
        runCatching {
            val request = AggregateRecordsRequest.Builder<Long>(range(from, to)).addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build()
            ask<AggregateRecordsResponse<Long>> { health.aggregate(request, c.mainExecutor, it) }.get(StepsRecord.STEPS_COUNT_TOTAL)
        }.getOrNull()?.let { steps[day] = it.toDouble() }
        runCatching {
            val request = AggregateRecordsRequest.Builder<Volume>(range(from, to)).addAggregationType(HydrationRecord.VOLUME_TOTAL).build()
            ask<AggregateRecordsResponse<Volume>> { health.aggregate(request, c.mainExecutor, it) }.get(HydrationRecord.VOLUME_TOTAL)
        }.getOrNull()?.let { water[day] = it.inLiters }
    }
    store.merge("steps", steps)
    store.merge("water", water)

    runCatching {
        val request = ReadRecordsRequestUsingFilters.Builder(SleepSessionRecord::class.java)
            .setTimeRangeFilter(range(instant(today.minusDays(14).atTime(4, 0)), now)).setPageSize(200).build()
        ask<ReadRecordsResponse<SleepSessionRecord>> { health.readRecords(request, c.mainExecutor, it) }.records
    }.getOrNull()?.let { records ->
        val sleeps = records.map { local(it.startTime) to local(it.endTime) }
        val nights = (0L..13L).map { today.minusDays(it) }.mapNotNull { day ->
            val (night, naps) = sleepOf(sleeps, day)
            if (night + naps == 0) null else entry(day).put("night", night).put("naps", naps)
        }
        store.setEntries("sleep", nights.sortedBy { it.date() })
    }
}

/** Moves the step goal on, and ticks water and step habits that the numbers show. Never unticks. */
fun settle(store: Store, today: LocalDate) {
    val steps = (0L..13L).map { today.minusDays(it) }.associateWith { store.steps(it) }
    stepGoal(store.goal, store.goalSet, today, steps)?.let { (goal, on) -> store.setGoal(goal, on) }
    val water = store.amounts("water")
    var day = maxOf(store.first, today.minusDays(13))
    while (day <= today) {
        if ((water[day] ?: 0.0) >= waterGoal(day, store.waterBase) - 0.001) store.mark(day, "water")
        store.mine.filter { it.tick == "steps" && it.on(day) && it.amount > 0 && (steps[day] ?: 0) >= it.amount }
            .forEach { store.mark(day, it.id) }
        day = day.plusDays(1)
    }
}
