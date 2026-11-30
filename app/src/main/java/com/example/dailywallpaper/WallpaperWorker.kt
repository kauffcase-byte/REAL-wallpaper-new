package com.example.dailywallpaper

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class WallpaperWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        return try {
            WallpaperChanger.change(applicationContext)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
