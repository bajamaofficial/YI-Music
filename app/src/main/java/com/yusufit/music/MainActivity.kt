package com.yusufit.music

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.database.Cursor
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import java.util.concurrent.Executors

data class Track(val id: Long, val title: String, val artist: String, val uri: Uri)

class MainActivity : Activity() {
    private val tracks = mutableListOf<Track>()
    private val worker = Executors.newSingleThreadExecutor()
    private var player: MediaPlayer? = null
    private var current = -1
    private lateinit var list: LinearLayout
    private lateinit var nowPlaying: TextView
    private lateinit var playButton: Button
    private lateinit var progress: SeekBar
    private val green = Color.rgb(0, 255, 120)
    private val bg = Color.rgb(8, 13, 12)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        if (hasAudioPermission()) scanMusic() else requestPermissions(
            arrayOf(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                    else Manifest.permission.READ_EXTERNAL_STORAGE), 70
        )
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 22, 18, 12)
            setBackgroundColor(bg)
        }
        val logo = TextView(this).apply {
            text = "YI MUSIC  ▰"
            textSize = 27f
            setTextColor(green)
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        }
        page.addView(logo)
        page.addView(TextView(this).apply {
            text = "YUSUF IT  •  OFFLINE PLAYER"
            textSize = 11f; setTextColor(Color.LTGRAY)
        })
        val deck = TextView(this).apply {
            text = "WINAMP INSPIRED PLAYER"
            gravity = Gravity.CENTER
            textSize = 15f
            setTextColor(green)
            setPadding(8, 24, 8, 24)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(17, 27, 23)); setStroke(1, green); cornerRadius = 8f
            }
        }
        page.addView(deck, LinearLayout.LayoutParams(-1, 105).apply { topMargin = 18 })
        nowPlaying = TextView(this).apply {
            text = "Pilih lagu dari koleksi musik"
            setTextColor(Color.WHITE); textSize = 15f
            setPadding(4, 16, 4, 8)
        }
        page.addView(nowPlaying)
        progress = SeekBar(this).apply { progressTintList = android.content.res.ColorStateList.valueOf(green) }
        page.addView(progress)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fun button(label: String, action: () -> Unit): Button =
            Button(this).apply { text = label; setOnClickListener { action() } }
        controls.addView(button("|◀") { playAt((current - 1).coerceAtLeast(0)) })
        playButton = button("▶ / ❚❚") { togglePlayback() }
        controls.addView(playButton)
        controls.addView(button("▶|") { if (tracks.isNotEmpty()) playAt((current + 1) % tracks.size) })
        page.addView(controls)
        page.addView(TextView(this).apply {
            text = "LIBRARY  •  LAGU DI PERANGKAT"
            setTextColor(green); textSize = 13f
            setPadding(0, 18, 0, 8)
        })
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(page)
    }

    private fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                         else Manifest.permission.READ_EXTERNAL_STORAGE
        return checkSelfPermissionCompat(permission)
    }

    private fun checkSelfPermissionCompat(permission: String) =
        if (Build.VERSION.SDK_INT >= 23) checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        else true

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode == 70 && results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED) scanMusic()
        else nowPlaying.text = "Izin musik diperlukan untuk membaca koleksi perangkat."
    }

    private fun scanMusic() {
        nowPlaying.text = "Memindai koleksi musik..."
        worker.execute {
            val found = mutableListOf<Track>()
            val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST
            )
            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            var cursor: Cursor? = null
            try {
                cursor = contentResolver.query(collection, projection, selection, null, sort)
                cursor?.use {
                    val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    while (it.moveToNext()) {
                        val id = it.getLong(idCol)
                        val title = it.getString(titleCol) ?: "Unknown"
                        val artist = it.getString(artistCol) ?: "Unknown artist"
                        found.add(Track(id, title, artist,
                            Uri.withAppendedPath(collection, id.toString())))
                    }
                }
            } catch (_: Exception) { }
            runOnUiThread {
                tracks.clear(); tracks.addAll(found); renderTracks()
                nowPlaying.text = if (tracks.isEmpty()) "Belum ada lagu ditemukan" else "${tracks.size} lagu ditemukan"
            }
        }
    }

    private fun renderTracks() {
        list.removeAllViews()
        tracks.forEachIndexed { index, track ->
            val row = TextView(this).apply {
                text = "♫  ${track.title}\n     ${track.artist}"
                textSize = 14f; setTextColor(Color.WHITE)
                setPadding(12, 13, 8, 13)
                setBackgroundColor(if (index % 2 == 0) Color.rgb(16, 23, 20) else bg)
                setOnClickListener { playAt(index) }
            }
            list.addView(row, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private fun playAt(index: Int) {
        if (index !in tracks.indices) return
        current = index
        try {
            player?.release()
            player = MediaPlayer().apply {
                setDataSource(this@MainActivity, tracks[index].uri)
                setOnPreparedListener {
                    it.start()
                    nowPlaying.text = "NOW PLAYING\n${tracks[index].title} — ${tracks[index].artist}"
                    playButton.text = "❚❚"
                    progress.max = it.duration.coerceAtLeast(1)
                }
                setOnCompletionListener {
                    if (tracks.isNotEmpty()) playAt((current + 1) % tracks.size)
                }
                setOnErrorListener { _, _, _ ->
                    nowPlaying.text = "Gagal memutar file ini"; true
                }
                prepareAsync()
            }
            renderTracks()
        } catch (_: Exception) {
            nowPlaying.text = "Tidak dapat membuka file audio."
        }
    }

    private fun togglePlayback() {
        val p = player
        if (p == null) {
            if (tracks.isNotEmpty()) playAt(if (current < 0) 0 else current)
            return
        }
        if (p.isPlaying) { p.pause(); playButton.text = "▶" }
        else { p.start(); playButton.text = "❚❚" }
    }

    override fun onDestroy() {
        player?.release(); player = null
        worker.shutdownNow()
        super.onDestroy()
    }
}
