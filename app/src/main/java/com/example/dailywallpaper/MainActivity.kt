package com.example.dailywallpaper

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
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
        root.addView(button("1. Add images") {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    type = "image/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }, pickCode
            )
        })
        root.addView(button("2. Start scheduled wallpaper") { start() })
        root.addView(button("Change now (test)") {
            Thread {
                val ok = try { WallpaperChanger.change(this) } catch (e: Exception) { false }
                runOnUiThread {
                    Toast.makeText(this, if (ok) "Wallpaper changed" else "Add images first", Toast.LENGTH_SHORT).show()
                }
            }.start()
        })
        root.addView(button("Stop") {
            WorkManager.getInstance(this).cancelUniqueWork(DailyScheduler.NAME)
            getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE)
                .edit().remove(DailyScheduler.KEY_NEXT).remove(DailyScheduler.KEY_SHIFT).apply()
            refresh()
        })
        root.addView(button("Remove all saved images") {
            WallpaperChanger.clearAll(this)
            refresh()
        })
        setContentView(root)
        refresh()
    }

    private fun button(label: String, onClick: () -> Unit) =
        Button(this).apply { text = label; setOnClickListener { onClick() } }

    private fun start() {
        if (WallpaperChanger.images(this).isEmpty()) {
            Toast.makeText(this, "Add images first", Toast.LENGTH_SHORT).show()
            return
        }
        DailyScheduler.scheduleNext(this, null)
        refresh()
    }

    @Deprecated("Fine for this simple app")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickCode && resultCode == RESULT_OK && data != null) {
            val uris = mutableListOf<Uri>()
            data.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
            }
            data.data?.let { if (uris.isEmpty()) uris.add(it) }
            Thread {
                var saved = 0
                uris.forEach { u ->
                    val ok = try { WallpaperChanger.importImage(this, u) } catch (e: Exception) { false }
                    if (ok) saved++
                }
                runOnUiThread {
                    Toast.makeText(this, "Saved $saved image(s)", Toast.LENGTH_SHORT).show()
                    refresh()
                }
            }.start()
        }
    }

    private fun refresh() {
        val prefs = getSharedPreferences(WallpaperChanger.PREFS, Context.MODE_PRIVATE)
        val count = WallpaperChanger.images(this).size
        val next = prefs.getLong(DailyScheduler.KEY_NEXT, 0L)
        val infos = WorkManager.getInstance(this).getWorkInfosForUniqueWork(DailyScheduler.NAME).get()
        val active = infos.any { !it.state.isFinished }
        val nextText = if (active && next > 0)
            "ON, next change: " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(next))
        else "OFF"
        status.text = "Saved images: $count\nScheduled change: $nextText"
    }
}
