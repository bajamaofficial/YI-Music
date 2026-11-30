package com.yusufit.music

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.random.Random

data class Track(val id: Long, val title: String, val artist: String, val uri: Uri)

class MainActivity : Activity() {
    private val tracks = mutableListOf<Track>()
    private val worker = Executors.newSingleThreadExecutor()
    private var player: MediaPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var current = -1
    private var isPrepared = false

    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var nowPlaying: TextView
    private lateinit var timeLabel: TextView
    private lateinit var playButton: Button
    private lateinit var progress: SeekBar
    private lateinit var libraryCount: TextView
    private lateinit var visualizer: SpectrumView

    private val bg = Color.rgb(12, 16, 18)
    private val panel = Color.rgb(25, 32, 35)
    private val panel2 = Color.rgb(17, 23, 25)
    private val green = Color.rgb(154, 255, 75)
    private val cyan = Color.rgb(80, 220, 220)
    private val text = Color.rgb(235, 242, 238)
    private val muted = Color.rgb(145, 158, 155)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildShell()
        showPlayer()
        if (hasAudioPermission()) scanMusic() else requestPermissions(
            arrayOf(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                    else Manifest.permission.READ_EXTERNAL_STORAGE), 70
        )
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun box(color: Int, stroke: Int = Color.TRANSPARENT, radius: Float = 7f): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius.toInt()).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(10))
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = box(panel, green)
        }
        top.addView(label("YI", 25f, green, true))
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(9), 0, 0, 0) }
        titleBox.addView(label("YI MUSIC", 17f, text, true))
        titleBox.addView(label("YUSUF IT  •  CLASSIC / MODERN", 9f, muted, true))
        top.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(label("●  OFFLINE", 10f, green, true))
        root.addView(top)

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(9))
        }
        fun tab(name: String, action: () -> Unit) {
            val b = Button(this).apply {
                text = name
                textSize = 10f
                isAllCaps = false
                setTextColor(green)
                background = box(panel2, Color.rgb(65, 86, 75))
                setOnClickListener { action() }
            }
            tabs.addView(b, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(5) })
        }
        tab("PLAYER") { showPlayer() }
        tab("EQUALIZER") { showEqualizer() }
        tab("PLAYLIST") { showPlaylist() }
        root.addView(tabs)

        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(label("YI MUSIC  •  BUILT FOR MUSIC LOVERS", 9f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        })
        setContentView(root)
    }

    private fun panelTitle(title: String, subtitle: String? = null): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = box(panel, Color.rgb(54, 72, 64))
        }
        box.addView(label(title, 12f, green, true))
        if (subtitle != null) box.addView(label(subtitle, 9f, muted))
        return box
    }

    private fun showPlayer() {
        content.removeAllViews()
        content.addView(panelTitle("MAIN PLAYER", "CLASSIC WINAMP FEEL  •  MODERN ANDROID"))
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(10))
            background = box(Color.rgb(5, 12, 10), green)
        }
        screen.addView(label("NOW PLAYING", 9f, cyan, true))
        nowPlaying = label(if (current in tracks.indices) tracks[current].title else "Pilih lagu dari playlist",
            16f, green, true)
        nowPlaying.maxLines = 1
        screen.addView(nowPlaying)
        timeLabel = label("00:00  /  00:00", 10f, cyan, true)
        screen.addView(timeLabel)
        progress = SeekBar(this).apply {
            progressTintList = android.content.res.ColorStateList.valueOf(green)
            thumbTintList = android.content.res.ColorStateList.valueOf(green)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser && isPrepared) {
                        try { player?.seekTo(p) } catch (_: Exception) {}
                    }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        screen.addView(progress)
        content.addView(screen, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        visualizer = SpectrumView()
        content.addView(visualizer, LinearLayout.LayoutParams(-1, dp(105)).apply { topMargin = dp(9) })

        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }
        fun control(caption: String, action: () -> Unit, weight: Float = 1f): Button {
            val b = Button(this).apply {
                text = caption
                textSize = 13f
                isAllCaps = false
                setTextColor(green)
                background = box(panel, Color.rgb(65, 100, 72))
                setOnClickListener { action() }
            }
            controls.addView(b, LinearLayout.LayoutParams(0, dp(48), weight).apply { marginEnd = dp(5) })
            return b
        }
        control("|◀", { if (tracks.isNotEmpty()) playAt((current - 1).coerceAtLeast(0)) })
        playButton = control("▶ / ❚❚", { togglePlayback() }, 1.4f)
        control("▶|", { if (tracks.isNotEmpty()) playAt((current + 1) % tracks.size) })
        content.addView(controls)

        val libraryHeader = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label("MUSIC LIBRARY", 11f, green, true), LinearLayout.LayoutParams(0, -2, 1f))
            libraryCount = label("${tracks.size} TRACKS", 9f, muted)
            addView(libraryCount)
        }
        content.addView(libraryHeader)
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tracks.take(5).forEachIndexed { index, track ->
            list.addView(trackRow(index, track))
        }
        scroll.addView(list)
        content.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        updateProgressLoop()
    }

    private fun trackRow(index: Int, track: Track): View = TextView(this).apply {
        text = String.format("%02d   ♫  %s\\n       %s", index + 1, track.title, track.artist)
        textSize = 12f
        setTextColor(if (index == current) green else this@MainActivity.text)
        setPadding(dp(10), dp(10), dp(8), dp(10))
        background = box(if (index % 2 == 0) panel2 else bg)
        setOnClickListener { playAt(index) }
    }

    private fun showEqualizer() {
        content.removeAllViews()
        content.addView(panelTitle("10-BAND EQUALIZER", "LIVE AUDIO EFFECTS  •  ADJUST THE SOUND"))
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = box(panel2)
        }
        val presets = listOf("Flat", "Rock", "Pop", "Jazz", "Classical", "Dance")
        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        presets.forEach { preset ->
            val b = Button(this).apply {
                text = preset; textSize = 9f; isAllCaps = false
                setTextColor(green); background = box(panel, Color.DKGRAY)
                setOnClickListener { applyPreset(preset) }
            }
            presetRow.addView(b, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(3) })
        }
        body.addView(presetRow)
        val bands = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(15), 0, dp(10))
        }
        bands.forEachIndexed { index, hz ->
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            val value = label("0", 8f, cyan)
            val seek = SeekBar(this).apply {
                max = 30
                progress = 15
                rotation = -90f
                progressTintList = android.content.res.ColorStateList.valueOf(green)
                thumbTintList = android.content.res.ColorStateList.valueOf(green)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        value.text = "${p - 15}"
                        if (fromUser) setBand(index, ((p - 15) * 100).toShort())
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            col.addView(value)
            col.addView(seek, LinearLayout.LayoutParams(dp(92), dp(42)).apply {
                topMargin = dp(35); bottomMargin = dp(35)
            })
            col.addView(label(hz, 8f, muted))
            row.addView(col, LinearLayout.LayoutParams(0, dp(175), 1f))
        }
        body.addView(row)
        val bassTitle = label("BASS BOOST", 11f, green, true)
        body.addView(bassTitle)
        val bass = SeekBar(this).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(green)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    bassTitle.text = "BASS BOOST  •  $p%"
                    try { bassBoost?.setStrength((p * 10).toShort()) } catch (_: Exception) {}
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        body.addView(bass)
        body.addView(label("Equalizer aktif setelah lagu diputar. Efek bergantung pada dukungan perangkat.", 10f, muted))
        scroll.addView(body)
        content.addView(scroll)
    }

    private fun showPlaylist() {
        content.removeAllViews()
        content.addView(panelTitle("PLAYLIST EDITOR", "ON-DEVICE MUSIC COLLECTION"))
        val info = label("${tracks.size} lagu ditemukan di perangkat", 11f, cyan)
        info.setPadding(dp(5), dp(10), dp(5), dp(8))
        content.addView(info)
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tracks.forEachIndexed { index, track -> list.addView(trackRow(index, track)) }
        scroll.addView(list)
        content.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val refresh = Button(this).apply {
            text = "SCAN ULANG MUSIK"
            isAllCaps = false; setTextColor(green); background = box(panel, green)
            setOnClickListener { scanMusic() }
        }
        content.addView(refresh)
    }

    private fun applyPreset(name: String) {
        val values = when (name) {
            "Rock" -> listOf(5, 3, -1, -3, 1, 3, 5, 6, 6, 5)
            "Pop" -> listOf(-1, 2, 4, 5, 2, -1, -1, 1, 2, 2)
            "Jazz" -> listOf(3, 2, 1, 2, -2, -2, 0, 1, 3, 4)
            "Classical" -> listOf(4, 3, 2, 1, -1, -1, 0, 2, 3, 4)
            "Dance" -> listOf(5, 4, 1, 0, -1, 2, 3, 4, 5, 4)
            else -> List(10) { 0 }
        }
        values.forEachIndexed { i, v -> setBand(i, (v * 100).toShort()) }
    }

    private fun setBand(index: Int, value: Short) {
        try {
            val eq = equalizer ?: return
            if (index < eq.numberOfBands) {
                val range = eq.bandLevelRange
                eq.setBandLevel(index.toShort(), value.coerceIn(range[0], range[1]))
            }
        } catch (_: Exception) {}
    }

    private fun attachEffects(mp: MediaPlayer) {
        releaseEffects()
        try {
            equalizer = Equalizer(0, mp.audioSessionId).apply { enabled = true }
            bassBoost = BassBoost(0, mp.audioSessionId).apply { enabled = true }
        } catch (_: Exception) {
            releaseEffects()
        }
    }

    private fun releaseEffects() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        equalizer = null
        bassBoost = null
    }

    private fun hasAudioPermission(): Boolean {
        val p = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                else Manifest.permission.READ_EXTERNAL_STORAGE
        return if (Build.VERSION.SDK_INT >= 23) checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED else true
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode == 70 && results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED) scanMusic()
        else if (::nowPlaying.isInitialized) nowPlaying.text = "Izin musik diperlukan untuk membaca koleksi."
    }

    private fun scanMusic() {
        worker.execute {
            val found = mutableListOf<Track>()
            val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST)
            try {
                contentResolver.query(collection, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                    null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { c: Cursor ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    while (c.moveToNext()) {
                        val id = c.getLong(idCol)
                        found.add(Track(id, c.getString(titleCol) ?: "Unknown",
                            c.getString(artistCol) ?: "Unknown artist",
                            Uri.withAppendedPath(collection, id.toString())))
                    }
                }
            } catch (_: Exception) {}
            runOnUiThread {
                tracks.clear()
                tracks.addAll(found)
                if (::libraryCount.isInitialized) libraryCount.text = "${tracks.size} TRACKS"
                if (::nowPlaying.isInitialized && current !in tracks.indices)
                    nowPlaying.text = if (tracks.isEmpty()) "Belum ada lagu ditemukan" else "Pilih lagu dari playlist"
                if (::content.isInitialized) {
                    // Refresh visible screen without changing the active playback screen.
                    if (tracks.isNotEmpty() && ::libraryCount.isInitialized) showPlayer()
                }
            }
        }
    }

    private fun playAt(index: Int) {
        if (index !in tracks.indices) return
        current = index
        isPrepared = false
        try {
            player?.release()
            releaseEffects()
            player = MediaPlayer().apply {
                setDataSource(this@MainActivity, tracks[index].uri)
                setOnPreparedListener { mp ->
                    isPrepared = true
                    attachEffects(mp)
                    mp.start()
                    if (::nowPlaying.isInitialized) nowPlaying.text = tracks[index].title
                    if (::playButton.isInitialized) playButton.text = "❚❚"
                    if (::progress.isInitialized) progress.max = max(mp.duration, 1)
                    if (::timeLabel.isInitialized) timeLabel.text = "00:00  /  ${formatTime(mp.duration)}"
                    if (::visualizer.isInitialized) visualizer.isPlaying = true
                }
                setOnCompletionListener {
                    if (tracks.isNotEmpty()) playAt((current + 1) % tracks.size)
                }
                setOnErrorListener { _, _, _ ->
                    isPrepared = false
                    if (::nowPlaying.isInitialized) nowPlaying.text = "Gagal memutar file ini"
                    true
                }
                prepareAsync()
            }
            if (::content.isInitialized && ::nowPlaying.isInitialized) {
                // Keep player screen synchronized when a track is selected from playlist.
                if (::libraryCount.isInitialized) showPlayer()
            }
        } catch (_: Exception) {
            if (::nowPlaying.isInitialized) nowPlaying.text = "Tidak dapat membuka file audio."
        }
    }

    private fun togglePlayback() {
        val p = player
        try {
            if (p == null) {
                if (tracks.isNotEmpty()) playAt(if (current < 0) 0 else current)
            } else if (p.isPlaying) {
                p.pause()
                if (::playButton.isInitialized) playButton.text = "▶"
                if (::visualizer.isInitialized) visualizer.isPlaying = false
            } else if (isPrepared) {
                p.start()
                if (::playButton.isInitialized) playButton.text = "❚❚"
                if (::visualizer.isInitialized) visualizer.isPlaying = true
            }
        } catch (_: Exception) {}
    }

    private fun formatTime(ms: Int): String {
        val total = ms / 1000
        return String.format("%02d:%02d", total / 60, total % 60)
    }

    private fun updateProgressLoop() {
        if (!::progress.isInitialized || !::timeLabel.isInitialized) return
        try {
            val p = player
            if (p != null && isPrepared) {
                progress.progress = p.currentPosition
                timeLabel.text = "${formatTime(p.currentPosition)}  /  ${formatTime(p.duration)}"
            }
        } catch (_: Exception) {}
        progress.postDelayed({ if (!isFinishing && ::progress.isInitialized) updateProgressLoop() }, 500)
    }

    override fun onDestroy() {
        releaseEffects()
        try { player?.release() } catch (_: Exception) {}
        player = null
        worker.shutdownNow()
        super.onDestroy()
    }

    private inner class SpectrumView : View(this@MainActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val heights = FloatArray(36) { Random.nextFloat() * 0.7f + 0.1f }
        var isPlaying = false
            set(value) { field = value; invalidate() }

        init { setBackgroundColor(Color.rgb(5, 12, 10)) }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            paint.color = Color.rgb(50, 80, 65)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1).toFloat()
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.style = Paint.Style.FILL
            val gap = dp(3).toFloat()
            val barW = (w - gap * (heights.size + 1)) / heights.size
            heights.forEachIndexed { i, level ->
                val barH = (h - dp(18)) * level
                paint.color = if (i % 3 == 0) cyan else green
                val left = gap + i * (barW + gap)
                canvas.drawRoundRect(left, h - dp(7) - barH, left + barW, h - dp(7),
                    dp(2).toFloat(), dp(2).toFloat(), paint)
            }
            if (isPlaying) {
                for (i in heights.indices) {
                    heights[i] = (heights[i] + (Random.nextFloat() - 0.48f) * 0.34f).coerceIn(0.08f, 1f)
                }
                postInvalidateDelayed(100)
            }
        }
    }
}
