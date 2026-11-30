package com.example.dailywallpaper

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import kotlin.random.Random

object DailyScheduler {
    const val NAME = "daily_wallpaper"
    const val KEY_NEXT = "next"
    const val KEY_SHIFT = "shift"

    // A shift starts at 11 PM on these days and ends at 8 AM the next morning.
    // No Friday or Saturday starts, so nothing runs Friday night or Saturday.
    private val shiftDays = setOf(
        DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY
    )

    /** True if right now is inside a work shift. */
    fun inWorkWindow(): Boolean {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        for (back in 0..1) {
            val date = now.toLocalDate().minusDays(back.toLong())
            if (date.dayOfWeek !in shiftDays) continue
            val start = date.atTime(23, 0).atZone(zone)
            val end = date.plusDays(1).atTime(8, 0).atZone(zone)
            if (!now.isBefore(start) && now.isBefore(end)) return true
        }
        return false
    }

    /** Schedules one change at a random time inside the next work shift. */
    fun scheduleNext(ctx: Context, afterShift: Long?) {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        var date = now.toLocalDate().minusDays(1)
        repeat(15) {
            if (date.dayOfWeek in shiftDays && (afterShift == null || date.toEpochDay() > afterShift)) {
                val start = date.atTime(23, 0).atZone(zone)
                val end = date.plusDays(1).atTime(7, 50).atZone(zone) // 10 min buffer before 8 AM
                val earliest = now.plusMinutes(1)
                val lo = if (start.isAfter(earliest)) start else earliest
                if (lo.isBefore(end)) {
                    val fireAt = Random.nextLong(lo.toInstant().toEpochMilli(), end.toInstant().toEpochMilli())
                    val delay = fireAt - System.currentTimeMillis()
                    val req = OneTimeWorkRequestBuilder<WallpaperWorker>()
                        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                        .build()
                    WorkManager.getInstance(ctx)
                        .enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, req)
                    ctx.getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE).edit()
                        .putLong(KEY_NEXT, fireAt)
                        .putLong(KEY_SHIFT, date.toEpochDay())
                        .apply()
                    return
                }
            }
            date = date.plusDays(1)
        }
    }
}

class WallpaperWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE)
        val shift = prefs.getLong(DailyScheduler.KEY_SHIFT, -1L)
        try {
            // Only change while at work, even if Android ran the job late.
            if (DailyScheduler.inWorkWindow()) WallpaperChanger.change(applicationContext)
        } catch (e: Exception) {
            // ignore, still schedule the next shift below
        }
        DailyScheduler.scheduleNext(applicationContext, if (shift >= 0) shift else null)
        return Result.success()
    }
}
