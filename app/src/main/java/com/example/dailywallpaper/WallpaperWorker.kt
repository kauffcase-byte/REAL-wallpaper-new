package com.example.dailywallpaper

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlin.random.Random

object DailyScheduler {
    const val NAME = "daily_wallpaper"
    const val KEY_NEXT = "next"

    /** Schedules the next change at a random time during tomorrow. */
    fun scheduleNext(ctx: Context) {
        val now = LocalDateTime.now()
        val target = now.toLocalDate().plusDays(1).atStartOfDay()
            .plusSeconds(Random.nextLong(0, 24 * 3600))
        val delayMs = Duration.between(now, target).toMillis()

        val req = OneTimeWorkRequestBuilder<WallpaperWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(ctx)
            .enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, req)

        ctx.getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE)
            .edit().putLong(KEY_NEXT, System.currentTimeMillis() + delayMs).apply()
    }
}

class WallpaperWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        try {
            WallpaperChanger.change(applicationContext)
        } catch (e: Exception) {
            // ignore, we still schedule tomorrow's change below
        }
        DailyScheduler.scheduleNext(applicationContext)
        return Result.success()
    }
}
