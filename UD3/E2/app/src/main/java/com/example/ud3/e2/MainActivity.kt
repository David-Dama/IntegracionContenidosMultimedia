package com.example.ud3.e2

import android.animation.ObjectAnimator
import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    private data class Track(val title: String, val asset: String)

    private val tracks = listOf(
        Track("Amanecer", "amanecer.wav"),
        Track("Pasos", "pasos.wav"),
        Track("Pista de prueba inválida", "pista_rota.mp3")
    )
    private val failedTracks = mutableSetOf<Int>()
    private val handler = Handler(Looper.getMainLooper())
    private var currentIndex = 0
    private var currentPlayer: MediaPlayer? = null
    private var prepared = false
    private var wantsPlayback = false
    private var isDragging = false
    private var savedPosition = 0
    private var discAnimator: ObjectAnimator? = null
    private lateinit var trackLabel: TextView
    private lateinit var statusLabel: TextView
    private lateinit var disc: TextView
    private lateinit var playButton: Button
    private lateinit var progressBar: SeekBar
    private lateinit var timeLabel: TextView

    private val progressUpdater = object : Runnable {
        override fun run() {
            val player = currentPlayer
            if (prepared && player != null) {
                try {
                    savedPosition = player.currentPosition
                    if (!isDragging) progressBar.progress = savedPosition
                    updateTime(savedPosition, player.duration)
                } catch (_: IllegalStateException) {
                    // The player can enter its error state just before its callback runs.
                }
            }
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(18, 30, 48)
        window.navigationBarColor = Color.rgb(18, 30, 48)
        currentIndex = savedInstanceState?.getInt(STATE_TRACK, 0) ?: 0
        savedPosition = savedInstanceState?.getInt(STATE_POSITION, 0) ?: 0
        wantsPlayback = savedInstanceState?.getBoolean(STATE_PLAYING, false) ?: false
        buildInterface()
    }

    override fun onStart() {
        super.onStart()
        handler.removeCallbacks(progressUpdater)
        startTrack(currentIndex, savedPosition, wantsPlayback)
        handler.post(progressUpdater)
    }

    override fun onStop() {
        savedPosition = safePosition()
        wantsPlayback = if (prepared) currentPlayer?.let { safeIsPlaying(it) } ?: false else wantsPlayback
        stopDisc()
        handler.removeCallbacks(progressUpdater)
        releasePlayer()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        savedPosition = safePosition()
        wantsPlayback = if (prepared) currentPlayer?.let { safeIsPlaying(it) } ?: false else wantsPlayback
        outState.putInt(STATE_TRACK, currentIndex)
        outState.putInt(STATE_POSITION, savedPosition)
        outState.putBoolean(STATE_PLAYING, wantsPlayback)
        super.onSaveInstanceState(outState)
    }

    private fun buildInterface() {
        val scroll = android.widget.ScrollView(this).apply { setBackgroundColor(Color.rgb(244, 247, 251)) }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
        }
        scroll.addView(page)
        setContentView(scroll)
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val top: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                top = bars.top
                bottom = bars.bottom
            } else {
                top = insets.systemWindowInsetTop
                bottom = insets.systemWindowInsetBottom
            }
            view.setPadding(view.paddingLeft, top, view.paddingRight, bottom)
            insets
        }

        page.addView(label("AUDIO · UD3", 14, Color.rgb(28, 94, 135), true))
        page.addView(label("Mi playlist", 30, Color.rgb(18, 30, 48), true).also {
            it.setPadding(0, dp(5), 0, dp(5))
        })
        page.addView(label("Tres pistas en una lista circular.", 16, Color.DKGRAY, false).also {
            it.setPadding(0, 0, 0, dp(18))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(22), dp(18), dp(22))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.rgb(223, 230, 238))
            }
            elevation = dp(2).toFloat()
        }
        disc = label("💿", 84, Color.rgb(28, 94, 135), false).apply {
            gravity = Gravity.CENTER
            contentDescription = "Disco; gira mientras se reproduce"
        }
        card.addView(disc, LinearLayout.LayoutParams(dp(140), dp(140)))
        trackLabel = label("", 21, Color.rgb(18, 30, 48), true).apply { gravity = Gravity.CENTER }
        card.addView(trackLabel, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(8)
            bottomMargin = dp(5)
        })
        statusLabel = label("Preparando pista…", 14, Color.DKGRAY, false).apply { gravity = Gravity.CENTER }
        card.addView(statusLabel)
        page.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })

        val seekCard = card()
        timeLabel = label("00:00 / 00:00", 14, Color.DKGRAY, true)
        seekCard.addView(timeLabel)
        progressBar = SeekBar(this).apply {
            max = 1
            contentDescription = "Posición de reproducción"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(seekBar: SeekBar?) { isDragging = true }
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) timeLabel.text = formatTime(progress) + " / " + formatTime(currentPlayer?.duration ?: 0)
                }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    isDragging = false
                    if (prepared) {
                        val position = seekBar?.progress ?: 0
                        try {
                            currentPlayer?.seekTo(position)
                            savedPosition = position
                        } catch (_: IllegalStateException) {
                            statusLabel.text = "No se pudo cambiar la posición"
                        }
                    }
                }
            })
        }
        seekCard.addView(progressBar, LinearLayout.LayoutParams(-1, dp(48)))
        page.addView(seekCard)

        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14), 0, dp(8))
        }
        val previousButton = Button(this).apply {
            text = "⏮  Anterior"
            isAllCaps = false
            setOnClickListener { selectRelative(-1) }
        }
        playButton = Button(this).apply {
            text = "▶  Reproducir"
            isAllCaps = false
            setOnClickListener { togglePlayback() }
        }
        val nextButton = Button(this).apply {
            text = "Siguiente  ⏭"
            isAllCaps = false
            setOnClickListener { selectRelative(1) }
        }
        controls.addView(previousButton, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            marginEnd = dp(4)
        })
        controls.addView(playButton, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            marginStart = dp(4)
            marginEnd = dp(4)
        })
        controls.addView(nextButton, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            marginStart = dp(4)
        })
        page.addView(controls)
        page.addView(label("La tercera entrada es inválida a propósito: se avisa y se salta.", 14, Color.DKGRAY, false).also {
            it.setPadding(0, dp(8), 0, 0)
        })
    }

    private fun startTrack(index: Int, position: Int, autoplay: Boolean, skipped: Int = 0) {
        if (skipped >= tracks.size) {
            releasePlayer()
            prepared = false
            wantsPlayback = false
            statusLabel.text = "No hay pistas reproducibles"
            playButton.text = "▶  Reproducir"
            trackLabel.text = "Lista no disponible"
            progressBar.progress = 0
            progressBar.max = 1
            updateTime(0, 0)
            stopDisc()
            return
        }
        val candidate = ((index % tracks.size) + tracks.size) % tracks.size
        if (candidate in failedTracks) {
            startTrack(candidate + 1, 0, autoplay, skipped + 1)
            return
        }

        releasePlayer()
        currentIndex = candidate
        savedPosition = position.coerceAtLeast(0)
        wantsPlayback = autoplay
        prepared = false
        trackLabel.text = "${candidate + 1}/${tracks.size} · ${tracks[candidate].title}"
        statusLabel.text = "Preparando pista…"
        playButton.text = if (autoplay) "Preparando…" else "▶  Reproducir"
        progressBar.progress = 0
        progressBar.max = 1
        updateTime(0, 0)
        stopDisc()

        val player = MediaPlayer()
        currentPlayer = player
        player.setOnPreparedListener { readyPlayer ->
            if (readyPlayer !== currentPlayer) return@setOnPreparedListener
            prepared = true
            val duration = readyPlayer.duration.coerceAtLeast(1)
            progressBar.max = duration
            val seekPosition = savedPosition.coerceIn(0, duration)
            if (seekPosition > 0) readyPlayer.seekTo(seekPosition)
            savedPosition = seekPosition
            updateTime(seekPosition, duration)
            statusLabel.text = "Lista para escuchar"
            if (wantsPlayback) playPreparedTrack() else playButton.text = "▶  Reproducir"
        }
        player.setOnCompletionListener { endedPlayer ->
            if (endedPlayer === currentPlayer) selectRelative(1)
        }
        player.setOnErrorListener { failedPlayer, _, _ ->
            if (failedPlayer === currentPlayer) handleTrackFailure(candidate)
            true
        }
        try {
            assets.openFd(tracks[candidate].asset).use { descriptor ->
                player.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
            }
            player.prepareAsync()
        } catch (_: Exception) {
            handleTrackFailure(candidate)
        }
    }

    private fun handleTrackFailure(index: Int) {
        failedTracks.add(index)
        releasePlayer()
        prepared = false
        stopDisc()
        Toast.makeText(this, "La pista ‘${tracks[index].asset}’ no se puede reproducir; se omite.", Toast.LENGTH_LONG).show()
        statusLabel.text = "Pista inválida; buscando la siguiente…"
        startTrack(index + 1, 0, true)
    }

    private fun selectRelative(step: Int) {
        val nextIndex = (currentIndex + step + tracks.size) % tracks.size
        startTrack(nextIndex, 0, true)
    }

    private fun togglePlayback() {
        wantsPlayback = !wantsPlayback
        if (!prepared) {
            playButton.text = if (wantsPlayback) "Preparando…" else "▶  Reproducir"
            if (!wantsPlayback) stopDisc()
            return
        }
        if (wantsPlayback) playPreparedTrack() else pauseTrack()
    }

    private fun playPreparedTrack() {
        try {
            currentPlayer?.start()
            wantsPlayback = true
            playButton.text = "❚❚  Pausar"
            statusLabel.text = "Reproduciendo"
            startDisc()
        } catch (_: IllegalStateException) {
            statusLabel.text = "No se pudo iniciar esta pista"
            stopDisc()
        }
    }

    private fun pauseTrack() {
        try {
            currentPlayer?.pause()
            savedPosition = safePosition()
        } catch (_: IllegalStateException) {
            prepared = false
        }
        playButton.text = "▶  Reproducir"
        statusLabel.text = "En pausa"
        stopDisc()
    }

    private fun startDisc() {
        if (discAnimator?.isRunning == true) return
        discAnimator?.cancel()
        discAnimator = ObjectAnimator.ofFloat(disc, View.ROTATION, disc.rotation, disc.rotation + 360f).apply {
            duration = 5000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
    }

    private fun stopDisc() {
        discAnimator?.cancel()
        discAnimator = null
        if (::disc.isInitialized) disc.rotation = 0f
    }

    private fun releasePlayer() {
        val player = currentPlayer
        currentPlayer = null
        if (player != null) {
            player.setOnPreparedListener(null)
            player.setOnCompletionListener(null)
            player.setOnErrorListener(null)
            try {
                player.release()
            } catch (_: IllegalStateException) {
                // release is still attempted if the decoder has just reported an error.
            }
        }
    }

    private fun safePosition(): Int = try {
        currentPlayer?.currentPosition ?: savedPosition
    } catch (_: IllegalStateException) {
        savedPosition
    }

    private fun safeIsPlaying(player: MediaPlayer): Boolean = try {
        player.isPlaying
    } catch (_: IllegalStateException) {
        false
    }

    private fun updateTime(position: Int, duration: Int) {
        timeLabel.text = "${formatTime(position)} / ${formatTime(duration)}"
    }

    private fun formatTime(milliseconds: Int): String {
        val totalSeconds = (milliseconds.coerceAtLeast(0) / 1000)
        return String.format(Locale.ROOT, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(12), dp(15), dp(10))
        background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), Color.rgb(223, 230, 238))
        }
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val STATE_TRACK = "track"
        private const val STATE_POSITION = "position"
        private const val STATE_PLAYING = "playing"
    }
}


