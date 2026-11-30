package com.example.dailywallpaper

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.work.WorkManager
import java.text.DateFormat
import java.util.Date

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
            WorkManager.getInstance(this).cancelUniqueWork(DailyScheduler.NAME)
            getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE)
                .edit().remove(DailyScheduler.KEY_NEXT).apply()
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
        DailyScheduler.scheduleNext(this)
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
        val prefs = getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE)
        val folder = prefs.getString(WallpaperChanger.KEY_FOLDER, null)
        val next = prefs.getLong(DailyScheduler.KEY_NEXT, 0L)
        val infos = WorkManager.getInstance(this).getWorkInfosForUniqueWork(DailyScheduler.NAME).get()
        val active = infos.any { !it.state.isFinished }
        val nextText = if (active && next > 0)
            "ON, next change: " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(next))
        else "OFF"
        status.text = "Folder: " + (if (folder == null) "not chosen" else "chosen") +
            "\nDaily random change: " + nextText
    }
}
