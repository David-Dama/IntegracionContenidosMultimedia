package com.example.ud3.e1

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    private var soundPool: SoundPool? = null
    private var musicPlayer: MediaPlayer? = null
    private val soundIds = mutableMapOf<String, Int>()
    private val activeStreams = mutableSetOf<Int>()
    private val readySoundIds = mutableSetOf<Int>()
    private var volume = 70
    private var muted = false
    private var rate = 1f
    private var musicPrepared = false
    private var playRequested = false
    private lateinit var musicButton: Button
    private lateinit var volumeLabel: TextView
    private lateinit var speedLabel: TextView
    private lateinit var effectsStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(18, 30, 48)
        window.navigationBarColor = Color.rgb(18, 30, 48)
        buildInterface()
    }

    override fun onStart() {
        super.onStart()
        createAudioPlayers()
    }

    override fun onStop() {
        playRequested = false
        musicPrepared = false
        musicPlayer?.release()
        musicPlayer = null
        soundPool?.release()
        soundPool = null
        soundIds.clear()
        activeStreams.clear()
        readySoundIds.clear()
        super.onStop()
    }

    private fun buildInterface() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(244, 247, 251)) }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(30))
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

        page.addView(label("SONIDO · UD3", 14, Color.rgb(28, 94, 135), true))
        page.addView(label("Botonera de sonidos", 30, Color.rgb(18, 30, 48), true).also {
            it.setPadding(0, dp(5), 0, dp(4))
        })
        page.addView(label("Tres efectos simultáneos y música de fondo en bucle.", 16, Color.DKGRAY, false).also {
            it.setPadding(0, 0, 0, dp(20))
        })

        val effectsCard = card()
        effectsCard.addView(sectionTitle("Efectos"))
        effectsStatus = label("Cargando efectos…", 14, Color.DKGRAY, false).also {
            it.setPadding(0, 0, 0, dp(8))
        }
        effectsCard.addView(effectsStatus)
        listOf("🔔  Campana" to "campana.wav", "🥁  Tambor" to "tambor.wav", "✨  Brillo" to "brillo.wav").forEach { (text, asset) ->
            val button = Button(this).apply {
                this.text = text
                isAllCaps = false
                minHeight = dp(80)
                textSize = 18f
                setOnClickListener { playEffect(asset) }
            }
            effectsCard.addView(button, LinearLayout.LayoutParams(-1, dp(80)).apply { bottomMargin = dp(8) })
        }
        page.addView(effectsCard)

        val musicCard = card()
        musicCard.addView(sectionTitle("Música de fondo"))
        musicButton = Button(this).apply {
            text = "▶  Reproducir música"
            isAllCaps = false
            setOnClickListener { toggleMusic() }
        }
        musicCard.addView(musicButton, LinearLayout.LayoutParams(-1, dp(56)))
        page.addView(musicCard)

        val controlsCard = card()
        controlsCard.addView(sectionTitle("Controles"))
        volumeLabel = label("Volumen: 70%", 16, Color.DKGRAY, true)
        controlsCard.addView(volumeLabel)
        controlsCard.addView(SeekBar(this).apply {
            max = 100
            progress = volume
            contentDescription = "Volumen de audio"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    volume = progress
                    updateVolume()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }, LinearLayout.LayoutParams(-1, dp(48)))
        speedLabel = label("Velocidad de efectos: 1,0×", 16, Color.DKGRAY, true).also {
            it.setPadding(0, dp(8), 0, 0)
        }
        controlsCard.addView(speedLabel)
        controlsCard.addView(SeekBar(this).apply {
            max = 15
            progress = 5
            contentDescription = "Velocidad de efectos, de 0,5 a 2 veces"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    rate = 0.5f + progress * 0.1f
                    speedLabel.text = "Velocidad de efectos: ${String.format(Locale.forLanguageTag("es-ES"), "%.1f", rate)}×"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }, LinearLayout.LayoutParams(-1, dp(48)))
        controlsCard.addView(Switch(this).apply {
            text = "Silencio"
            textSize = 16f
            setOnCheckedChangeListener { _, checked ->
                muted = checked
                updateVolume()
            }
        }.also { it.setPadding(0, dp(8), 0, 0) })
        page.addView(controlsCard)
    }

    private fun createAudioPlayers() {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        readySoundIds.clear()
        val pool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attributes)
            .build()
        soundPool = pool
        pool.setOnLoadCompleteListener { loadedPool, sampleId, status ->
            if (loadedPool !== soundPool) return@setOnLoadCompleteListener
            runOnUiThread {
                if (status == 0) {
                    readySoundIds.add(sampleId)
                    effectsStatus.text = if (readySoundIds.size == 3) "Efectos listos · puedes superponerlos" else "Cargando efectos (${readySoundIds.size}/3)…"
                } else {
                    effectsStatus.text = "No se pudo cargar un efecto"
                }
            }
        }
        listOf("campana.wav", "tambor.wav", "brillo.wav").forEach { asset ->
            try {
                assets.openFd(asset).use { descriptor -> soundIds[asset] = pool.load(descriptor, 1) }
            } catch (_: Exception) {
                effectsStatus.text = "No se pudo abrir $asset"
            }
        }

        try {
            val player = MediaPlayer()
            musicPlayer = player
            assets.openFd("musica_fondo.wav").use { descriptor ->
                player.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
            }
            player.isLooping = true
            player.setOnPreparedListener { prepared ->
                if (prepared !== musicPlayer) return@setOnPreparedListener
                musicPrepared = true
                updateVolume()
                if (playRequested) startMusic()
            }
            player.setOnErrorListener { failed, _, _ ->
                if (failed === musicPlayer) {
                    musicPrepared = false
                    playRequested = false
                    try { failed.release() } catch (_: IllegalStateException) { }
                    musicPlayer = null
                    musicButton.text = "▶  Reproducir música"
                    Toast.makeText(this, "No se pudo reproducir la música", Toast.LENGTH_SHORT).show()
                }
                true
            }
            player.prepareAsync()
        } catch (_: Exception) {
            musicPlayer?.release()
            musicPlayer = null
            musicButton.isEnabled = false
            musicButton.text = "Música no disponible"
        }
        updateVolume()
    }

    private fun playEffect(asset: String) {
        val pool = soundPool ?: return
        val sample = soundIds[asset]
        if (sample == null || sample !in readySoundIds) {
            Toast.makeText(this, "El efecto aún no está listo", Toast.LENGTH_SHORT).show()
            return
        }
        val effectiveVolume = if (muted) 0f else volume / 100f
        val stream = pool.play(sample, effectiveVolume, effectiveVolume, 1, 0, rate)
        if (stream != 0) {
            activeStreams.add(stream)
            if (activeStreams.size > 8) activeStreams.remove(activeStreams.first())
        }
    }

    private fun toggleMusic() {
        playRequested = !(musicPlayer?.isPlaying == true || playRequested)
        if (musicPrepared) {
            if (playRequested) startMusic() else pauseMusic()
        } else {
            musicButton.text = if (playRequested) "Preparando música…" else "▶  Reproducir música"
        }
    }

    private fun startMusic() {
        try {
            musicPlayer?.start()
            playRequested = true
            updateVolume()
            musicButton.text = "❚❚  Pausar música"
        } catch (_: IllegalStateException) {
            musicButton.text = "▶  Reproducir música"
        }
    }

    private fun pauseMusic() {
        try {
            if (musicPlayer?.isPlaying == true) musicPlayer?.pause()
        } catch (_: IllegalStateException) {
            musicPrepared = false
        }
        musicButton.text = "▶  Reproducir música"
    }

    private fun updateVolume() {
        val effectiveVolume = if (muted) 0f else volume / 100f
        volumeLabel.text = "Volumen: $volume%${if (muted) " · silencio" else ""}"
        musicPlayer?.setVolume(effectiveVolume, effectiveVolume)
        activeStreams.toList().forEach { stream -> soundPool?.setVolume(stream, effectiveVolume, effectiveVolume) }
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(14))
        background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), Color.rgb(223, 230, 238))
        }
        elevation = dp(2).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
    }

    private fun sectionTitle(text: String) = label(text, 20, Color.rgb(18, 30, 48), true).also {
        it.setPadding(0, 0, 0, dp(10))
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}








