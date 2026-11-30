package com.example.dailywallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

object WallpaperChanger {
    const val PREFS = "prefs"
    const val KEY_FOLDER = "folder"
    private const val KEY_LAST = "last"

    /** Picks a random image from the chosen folder and sets it as the home wallpaper. */
    fun change(ctx: Context): Boolean {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val folder = prefs.getString(KEY_FOLDER, null) ?: return false
        val tree = DocumentFile.fromTreeUri(ctx, Uri.parse(folder)) ?: return false

        val images = tree.listFiles().filter { it.type?.startsWith("image/") == true }
        if (images.isEmpty()) return false

        val last = prefs.getString(KEY_LAST, null)
        val pool = if (images.size > 1) images.filter { it.uri.toString() != last } else images
        val pick = pool.random()

        val wm = WallpaperManager.getInstance(ctx)
        val bmp = decode(ctx, pick.uri, wm.desiredMinimumWidth, wm.desiredMinimumHeight) ?: return false
        wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM) // FLAG_SYSTEM = home screen only
        bmp.recycle()
        prefs.edit().putString(KEY_LAST, pick.uri.toString()).apply()
        return true
    }

    private fun decode(ctx: Context, uri: Uri, w: Int, h: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        val maxW = maxOf(w, 1080) * 2
        val maxH = maxOf(h, 1920) * 2
        while (bounds.outWidth / sample > maxW || bounds.outHeight / sample > maxH) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
}
