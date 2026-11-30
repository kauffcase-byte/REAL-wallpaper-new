package com.example.dailywallpaper

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private lateinit var status: TextView
    private val pickCode = 42

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        status = TextView(this).apply { textSize = 16f }
        root.addView(status)
        root.addView(button("1. Choose image folder") {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                ), pickCode
            )
        })
        root.addView(button("2. Start daily wallpaper") { start() })
        root.addView(button("Change now (test)") {
            Thread {
                val ok = try { WallpaperChanger.change(this) } catch (e: Exception) { false }
                runOnUiThread {
                    Toast.makeText(this, if (ok) "Wallpaper changed" else "Pick a folder with images first", Toast.LENGTH_SHORT).show()
                }
            }.start()
        })
        root.addView(button("Stop") {
            WorkManager.getInstance(this).cancelUniqueWork("daily_wallpaper")
            refresh()
        })
        setContentView(root)
        refresh()
    }

    private fun button(label: String, onClick: () -> Unit) =
        Button(this).apply { text = label; setOnClickListener { onClick() } }

    private fun start() {
        val prefs = getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(WallpaperChanger.KEY_FOLDER, null) == null) {
            Toast.makeText(this, "Choose a folder first", Toast.LENGTH_SHORT).show()
            return
        }
        Thread { try { WallpaperChanger.change(this) } catch (_: Exception) {} }.start()
        val req = PeriodicWorkRequestBuilder<WallpaperWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork("daily_wallpaper", ExistingPeriodicWorkPolicy.UPDATE, req)
        refresh()
    }

    @Deprecated("Fine for this simple app")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickCode && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE)
                .edit().putString(WallpaperChanger.KEY_FOLDER, uri.toString()).apply()
            refresh()
        }
    }

    private fun refresh() {
        val folder = getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE)
            .getString(WallpaperChanger.KEY_FOLDER, null)
        val infos = WorkManager.getInstance(this).getWorkInfosForUniqueWork("daily_wallpaper").get()
        val active = infos.any { !it.state.isFinished }
        status.text = "Folder: " + (if (folder == null) "not chosen" else "chosen") +
            "\nDaily change: " + (if (active) "ON (every 24h)" else "OFF")
    }
}
