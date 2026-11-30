package com.example.dailywallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

object WallpaperChanger {
    const val PREFS = "prefs"
    private const val KEY_LAST = "last"

    fun dir(ctx: Context): File = File(ctx.filesDir, "wallpapers").apply { mkdirs() }

    fun images(ctx: Context): List<File> =
        dir(ctx).listFiles()?.filter { it.isFile } ?: emptyList()

    /** Copies a picked image into the app's private storage. */
    fun importImage(ctx: Context, uri: Uri): Boolean {
        val dest = File(dir(ctx), "${System.currentTimeMillis()}_${Random.nextInt(100000)}")
        val input = ctx.contentResolver.openInputStream(uri) ?: return false
        input.use { i -> FileOutputStream(dest).use { o -> i.copyTo(o) } }
        return true
    }

    fun clearAll(ctx: Context) {
        images(ctx).forEach { it.delete() }
    }

    /** Picks a random saved image and sets it as the home wallpaper. */
    fun change(ctx: Context): Boolean {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val all = images(ctx)
        if (all.isEmpty()) return false
        val last = prefs.getString(KEY_LAST, null)
        val pool = if (all.size > 1) all.filter { it.name != last } else all
        val pick = pool.random()

        val wm = WallpaperManager.getInstance(ctx)
        val bmp = decode(pick, wm.desiredMinimumWidth, wm.desiredMinimumHeight) ?: return false
        wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM) // home screen only
        bmp.recycle()
        prefs.edit().putString(KEY_LAST, pick.name).apply()
        return true
    }

    private fun decode(file: File, w: Int, h: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        val maxW = maxOf(w, 1080) * 2
        val maxH = maxOf(h, 1920) * 2
        while (bounds.outWidth / sample > maxW || bounds.outHeight / sample > maxH) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.path, opts)
    }
}
