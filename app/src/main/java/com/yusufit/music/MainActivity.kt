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
import kotlin.math.max
import kotlin.random.Random

data class Track(val id: Long, val title: String, val artist: String, val uri: Uri)

class MainActivity : Activity() {
    private val tracks = mutableListOf<Track>()
    private var player: MediaPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var current = -1
    private var prepared = false
    private var shuffle = false
    private var repeat = false
    private var screen = "PLAYER"
    private lateinit var content: LinearLayout
    private lateinit var titleText: TextView
    private lateinit var timeText: TextView
    private lateinit var seek: SeekBar
    private lateinit var playBtn: Button
    private lateinit var countText: TextView
    private lateinit var spectrum: SpectrumView
    private var volume = 0.8f
    private var balance = 0f
    private val green = Color.rgb(0, 255, 80)
    private val lcd = Color.rgb(7, 24, 10)
    private val metal = Color.rgb(190, 190, 190)
    private val darkMetal = Color.rgb(105, 105, 105)
    private val black = Color.rgb(5, 7, 6)
    private val blue = Color.rgb(18, 48, 100)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(35, 35, 35)
        window.navigationBarColor = Color.BLACK
        buildShell()
        showPlayer()
        if (hasPermission()) scanMusic() else requestPermissions(
            arrayOf(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE), 70
        )
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
    private fun shape(color: Int, stroke: Int = Color.DKGRAY, radius: Int = 2): GradientDrawable =
        GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), stroke)
        }
    private fun txt(s: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            typeface = if (bold) Typeface.create("monospace", Typeface.BOLD)
                       else Typeface.create("monospace", Typeface.NORMAL)
        }
    private fun button(s: String, action: () -> Unit): Button = Button(this).apply {
        text = s; textSize = 11f; isAllCaps = false
        setTextColor(Color.BLACK); typeface = Typeface.create("monospace", Typeface.BOLD)
        background = shape(metal, Color.WHITE, 1)
        minHeight = dp(38); minimumHeight = dp(38)
        setPadding(dp(3), 0, dp(3), 0)
        setOnClickListener { action() }
    }
    private fun row(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    }
    private fun addGap(parent: LinearLayout, height: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }
    private fun buildShell() {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(5), dp(5), dp(5), dp(5))
            setBackgroundColor(Color.rgb(45, 45, 45))
        }
        val header = row().apply {
            setPadding(dp(7), dp(5), dp(7), dp(5))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(25, 65, 135), Color.rgb(5, 20, 65)))
        }
        header.addView(txt("YI", 17f, Color.WHITE, true))
        header.addView(txt("  YI MUSIC  •  WINAMP CLASSIC", 12f, Color.WHITE, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(txt("—  □  ×", 12f, Color.WHITE, true))
        outer.addView(header)
        val nav = row().apply {
            setPadding(0, dp(5), 0, dp(5))
            background = shape(Color.rgb(135, 135, 135), Color.BLACK, 0)
        }
        listOf("PLAYER", "EQUALIZER", "PLAYLIST").forEach { label ->
            nav.addView(button(label) {
                when (label) { "PLAYER" -> showPlayer(); "EQUALIZER" -> showEqualizer(); else -> showPlaylist() }
            }, LinearLayout.LayoutParams(0, dp(37), 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        outer.addView(nav)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(5), dp(4), dp(4))
            background = shape(Color.rgb(150, 150, 150), Color.BLACK, 0)
        }
        outer.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        outer.addView(txt("YI MUSIC  /  YUSUF IT  /  LOCAL AUDIO PLAYER", 9f, Color.LTGRAY).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(5), 0, 0)
        })
        setContentView(outer)
    }
    private fun classicPanel(title: String): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(5), dp(5), dp(5), dp(5))
            background = shape(metal, Color.BLACK, 0)
        }
        val bar = row().apply {
            setPadding(dp(5), dp(3), dp(5), dp(3))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(25, 65, 140), Color.rgb(5, 20, 65)))
            addView(txt(title, 10f, Color.WHITE, true))
            addView(txt("   YI", 9f, Color.LTGRAY), LinearLayout.LayoutParams(0, -2, 1f))
            addView(txt("—  □  ×", 9f, Color.WHITE, true))
        }
        panel.addView(bar)
        return panel
    }
    private fun lcdLine(value: String, size: Float = 15f): TextView =
        txt(value, size, green, true).apply {
            setPadding(dp(5), dp(3), dp(5), dp(3))
            background = shape(lcd, Color.rgb(55, 90, 55), 0)
            maxLines = 1
        }
    private fun showPlayer() {
        screen = "PLAYER"; content.removeAllViews()
        val p = classicPanel("YI MUSIC PLAYER")
        p.addView(lcdLine("YI MUSIC  •  WINAMP CLASSIC", 11f))
        titleText = lcdLine(if (current in tracks.indices) tracks[current].title else "NO TRACK LOADED", 14f)
        p.addView(titleText)
        timeText = lcdLine("00:00 / 00:00", 11f)
        p.addView(timeText)
        seek = SeekBar(this).apply {
            max = 1000
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(25, 80, 25))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.DKGRAY)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser && prepared) try { player?.seekTo(value * (player?.duration ?: 1) / 1000) } catch (_: Exception) {}
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        p.addView(seek)
        val controls = row().apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(4)) }
        fun ctl(label: String, action: () -> Unit, weight: Float = 1f) {
            controls.addView(button(label, action),
                LinearLayout.LayoutParams(0, dp(43), weight).apply { setMargins(dp(2), 0, dp(2), 0) })
        }
        ctl("|◀", { previous() }); ctl("▶", { toggle() }); ctl("❚❚", { pause() })
        ctl("■", { stop() }); ctl("▶|", { next() })
        p.addView(controls)
        val modes = row()
        val shuffleBtn = button(if (shuffle) "SHUFFLE ON" else "SHUFFLE") { shuffle = !shuffle; showPlayer() }
        val repeatBtn = button(if (repeat) "REPEAT ON" else "REPEAT") { repeat = !repeat; showPlayer() }
        modes.addView(shuffleBtn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { setMargins(dp(2),0,dp(2),0) })
        modes.addView(repeatBtn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { setMargins(dp(2),0,dp(2),0) })
        p.addView(modes)
        p.addView(txt("VOLUME", 9f, Color.BLACK, true))
        val vol = SeekBar(this).apply {
            max = 100; progress = (volume * 100).toInt()
            setOnSeekBarChangeListener(slider { value -> volume = value / 100f; setPlayerVolume() })
        }
        p.addView(vol)
        p.addView(txt("BALANCE   L  ◀────────●────────▶  R", 9f, Color.BLACK, true))
        val bal = SeekBar(this).apply {
            max = 200; progress = (balance * 100 + 100).toInt()
            setOnSeekBarChangeListener(slider { value -> balance = (value - 100) / 100f; setPlayerVolume() })
        }
        p.addView(bal)
        content.addView(p)
        spectrum = SpectrumView()
        content.addView(spectrum, LinearLayout.LayoutParams(-1, dp(72)).apply { topMargin = dp(5) })
        val library = classicPanel("PLAYLIST / LOCAL LIBRARY")
        countText = txt("${tracks.size} TRACKS FOUND", 10f, Color.BLACK, true)
        library.addView(countText)
        val list = ScrollView(this)
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tracks.take(4).forEachIndexed { i, t -> rows.addView(trackRow(i, t)) }
        list.addView(rows)
        library.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        content.addView(library, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(5) })
        updateLoop()
    }
    private fun slider(change: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) { if (fromUser) change(value) }
        override fun onStartTrackingTouch(s: SeekBar?) {}
        override fun onStopTrackingTouch(s: SeekBar?) {}
    }
    private fun trackRow(i: Int, track: Track): View = TextView(this).apply {
        text = String.format("%02d.  %s  —  %s", i + 1, track.title, track.artist)
        textSize = 10f; typeface = Typeface.MONOSPACE
        setTextColor(if (i == current) Color.WHITE else green)
        setPadding(dp(6), dp(8), dp(5), dp(8))
        background = shape(if (i == current) blue else Color.BLACK, Color.DKGRAY, 0)
        setOnClickListener { playAt(i) }
    }
    private fun showEqualizer() {
        screen = "EQUALIZER"; content.removeAllViews()
        val p = classicPanel("GRAPHIC EQUALIZER")
        val top = row()
        top.addView(button("ON") { try { equalizer?.enabled = true } catch (_: Exception) {} })
        top.addView(button("AUTO") {})
        top.addView(button("PRESET") { applyPreset("Rock") })
        p.addView(top)
        val bands = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")
        val sliders = row().apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8)) }
        bands.forEachIndexed { i, hz ->
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
            col.addView(txt("0", 8f, Color.BLACK))
            val sb = SeekBar(this).apply {
                max = 30; progress = 15; rotation = -90f
                progressTintList = android.content.res.ColorStateList.valueOf(Color.DKGRAY)
                thumbTintList = android.content.res.ColorStateList.valueOf(Color.BLACK)
                setOnSeekBarChangeListener(slider { v -> setBand(i, ((v - 15) * 100).toShort()) })
            }
            col.addView(sb, LinearLayout.LayoutParams(dp(82), dp(42)).apply {
                topMargin = dp(28); bottomMargin = dp(28)
            })
            col.addView(txt(hz, 8f, Color.BLACK))
            sliders.addView(col, LinearLayout.LayoutParams(0, dp(155), 1f))
        }
        p.addView(sliders)
        val preset = row()
        listOf("Flat", "Rock", "Pop", "Jazz", "Dance").forEach { name ->
            preset.addView(button(name) { applyPreset(name) },
                LinearLayout.LayoutParams(0, dp(36), 1f).apply { setMargins(dp(1),0,dp(1),0) })
        }
        p.addView(preset)
        p.addView(txt("BASS BOOST", 9f, Color.BLACK, true))
        val bass = SeekBar(this).apply {
            max = 100
            setOnSeekBarChangeListener(slider { v -> try { bassBoost?.setStrength((v * 10).toShort()) } catch (_: Exception) {} })
        }
        p.addView(bass)
        p.addView(txt("Efek audio aktif saat perangkat mendukung dan lagu sedang diputar.", 9f, Color.DKGRAY))
        content.addView(p)
    }
    private fun showPlaylist() {
        screen = "PLAYLIST"; content.removeAllViews()
        val p = classicPanel("PLAYLIST EDITOR")
        p.addView(lcdLine("YI MUSIC PLAYLIST  •  ${tracks.size} TRACKS", 11f))
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }
        tracks.forEachIndexed { i, t -> list.addView(trackRow(i, t)) }
        scroll.addView(list)
        p.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val controls = row()
        controls.addView(button("RESCAN") { scanMusic() }, LinearLayout.LayoutParams(0, dp(40), 1f))
        controls.addView(button("CLEAR VIEW") { showPlaylist() }, LinearLayout.LayoutParams(0, dp(40), 1f))
        p.addView(controls)
        content.addView(p, LinearLayout.LayoutParams(-1, -1))
    }
    private fun applyPreset(name: String) {
        val values = when (name) {
            "Rock" -> listOf(5,3,-1,-3,1,3,5,6,6,5)
            "Pop" -> listOf(-1,2,4,5,2,-1,-1,1,2,2)
            "Jazz" -> listOf(3,2,1,2,-2,-2,0,1,3,4)
            "Dance" -> listOf(5,4,1,0,-1,2,3,4,5,4)
            else -> List(10) { 0 }
        }
        values.forEachIndexed { i, v -> setBand(i, (v * 100).toShort()) }
    }
    private fun setBand(i: Int, level: Short) {
        try {
            val eq = equalizer ?: return
            if (i < eq.numberOfBands) {
                val range = eq.bandLevelRange
                eq.setBandLevel(i.toShort(), level.coerceIn(range[0], range[1]))
            }
        } catch (_: Exception) {}
    }
    private fun attachEffects(mp: MediaPlayer) {
        releaseEffects()
        try {
            equalizer = Equalizer(0, mp.audioSessionId).apply { enabled = true }
            bassBoost = BassBoost(0, mp.audioSessionId).apply { enabled = true }
        } catch (_: Exception) { releaseEffects() }
    }
    private fun releaseEffects() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        equalizer = null; bassBoost = null
    }
    private fun hasPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                   else Manifest.permission.READ_EXTERNAL_STORAGE
        return Build.VERSION.SDK_INT < 23 || checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED
    }
    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == 70 && results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED) scanMusic()
        else Toast.makeText(this, "Izin membaca musik diperlukan", Toast.LENGTH_SHORT).show()
    }
    private fun scanMusic() {
        Thread {
            val found = mutableListOf<Track>()
            val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val cols = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST)
            try {
                contentResolver.query(uri, cols, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null,
                    "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { c: Cursor ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    while (c.moveToNext()) {
                        val id = c.getLong(idCol)
                        found.add(Track(id, c.getString(titleCol) ?: "Unknown",
                            c.getString(artistCol) ?: "Unknown artist", Uri.withAppendedPath(uri, id.toString())))
                    }
                }
            } catch (_: Exception) {}
            runOnUiThread {
                tracks.clear(); tracks.addAll(found)
                if (screen == "PLAYER") showPlayer() else if (screen == "PLAYLIST") showPlaylist()
                Toast.makeText(this, "${tracks.size} lagu ditemukan", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }
    private fun playAt(index: Int) {
        if (index !in tracks.indices) return
        current = index; prepared = false
        try {
            player?.release(); releaseEffects()
            player = MediaPlayer().apply {
                setDataSource(this@MainActivity, tracks[index].uri)
                setOnPreparedListener { mp ->
                    prepared = true; attachEffects(mp); mp.setVolume(volume, volume); mp.start()
                    if (screen != "PLAYER") showPlayer() else {
                        titleText.text = tracks[index].title
                        playBtn.text = "❚❚"
                    }
                    if (::spectrum.isInitialized) spectrum.playing = true
                }
                setOnCompletionListener {
                    if (repeat) playAt(current) else next()
                }
                setOnErrorListener { _, _, _ ->
                    Toast.makeText(this@MainActivity, "Gagal memutar lagu", Toast.LENGTH_SHORT).show(); true
                }
                prepareAsync()
            }
            if (screen == "PLAYER") {
                titleText.text = tracks[index].title
                playBtn.text = "…"
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Tidak dapat membuka audio", Toast.LENGTH_SHORT).show()
        }
    }
    private fun toggle() {
        val p = player
        if (p == null) { if (tracks.isNotEmpty()) playAt(if (current < 0) 0 else current); return }
        try {
            if (p.isPlaying) pause() else if (prepared) {
                p.start(); playBtn.text = "❚❚"
                if (::spectrum.isInitialized) spectrum.playing = true
            }
        } catch (_: Exception) {}
    }
    private fun pause() {
        try { player?.pause(); if (::playBtn.isInitialized) playBtn.text = "▶"; if (::spectrum.isInitialized) spectrum.playing = false } catch (_: Exception) {}
    }
    private fun stop() {
        try { player?.pause(); player?.seekTo(0); if (::playBtn.isInitialized) playBtn.text = "▶"; if (::spectrum.isInitialized) spectrum.playing = false } catch (_: Exception) {}
    }
    private fun previous() {
        if (tracks.isEmpty()) return
        val pos = try { player?.currentPosition ?: 0 } catch (_: Exception) { 0 }
        if (pos > 3000) stop() else playAt((current - 1).coerceAtLeast(0))
    }
    private fun next() {
        if (tracks.isEmpty()) return
        val n = if (shuffle && tracks.size > 1) {
            (tracks.indices.filter { it != current }.randomOrNull() ?: 0)
        } else (current + 1) % tracks.size
        playAt(n)
    }
    private fun setPlayerVolume() {
        val left = if (balance > 0) volume * (1f - balance) else volume
        val right = if (balance < 0) volume * (1f + balance) else volume
        try { player?.setVolume(left, right) } catch (_: Exception) {}
    }
    private fun format(ms: Int): String {
        val sec = ms.coerceAtLeast(0) / 1000
        return String.format("%02d:%02d", sec / 60, sec % 60)
    }
    private fun updateLoop() {
        if (screen == "PLAYER" && ::seek.isInitialized && prepared) {
            try {
                val p = player
                if (p != null) {
                    val duration = max(p.duration, 1)
                    seek.progress = (p.currentPosition * 1000 / duration).coerceIn(0, 1000)
                    timeText.text = "${format(p.currentPosition)} / ${format(duration)}"
                    titleText.text = tracks.getOrNull(current)?.title ?: "NO TRACK"
                }
            } catch (_: Exception) {}
        }
        content.postDelayed({ if (!isFinishing) updateLoop() }, 500)
    }
    override fun onDestroy() {
        releaseEffects()
        try { player?.release() } catch (_: Exception) {}
        player = null
        super.onDestroy()
    }
    private inner class SpectrumView : View(this@MainActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val levels = FloatArray(32) { Random.nextFloat() * .7f + .1f }
        var playing = false
            set(value) { field = value; invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.BLACK)
            paint.color = Color.rgb(80, 80, 80); paint.style = Paint.Style.STROKE
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.style = Paint.Style.FILL
            val gap = dp(3).toFloat()
            val bw = (width - gap * 33) / 32f
            levels.forEachIndexed { i, level ->
                val h = (height - dp(8)) * level
                paint.color = if (i % 4 == 0) Color.YELLOW else if (i % 4 == 1) Color.GREEN else Color.rgb(0, 190, 30)
                val x = gap + i * (bw + gap)
                canvas.drawRect(x, height - dp(4) - h, x + bw, height - dp(4).toFloat(), paint)
            }
            if (playing) {
                for (i in levels.indices) levels[i] =
                    (levels[i] + (Random.nextFloat() - .48f) * .32f).coerceIn(.05f, 1f)
                postInvalidateDelayed(100)
            }
        }
    }
}
