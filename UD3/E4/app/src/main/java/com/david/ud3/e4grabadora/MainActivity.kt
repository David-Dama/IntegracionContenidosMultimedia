package com.david.ud3.e4grabadora

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var statusText: TextView
    private lateinit var timerText: TextView
    private lateinit var levelText: TextView
    private lateinit var levelBar: ProgressBar
    private lateinit var recordButton: Button
    private lateinit var playbackButton: Button
    private lateinit var latestText: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var recordingFile: File? = null
    private var latestFile: File? = null
    private var recordingStartedAt = 0L
    private var peakAmplitude = 0
    private var isRecording = false
    private var isPlaying = false
    private val preferences by lazy { getSharedPreferences("permission_state", MODE_PRIVATE) }

    private val meterUpdate = object : Runnable {
        override fun run() {
            if (!isRecording) return
            val elapsed = SystemClock.elapsedRealtime() - recordingStartedAt
            timerText.text = "Tiempo: ${formatTime(elapsed)}"
            val amplitude = try {
                recorder?.maxAmplitude ?: 0
            } catch (exception: RuntimeException) {
                Log.w(TAG, "No se pudo consultar el nivel de entrada", exception)
                0
            }
            peakAmplitude = maxOf(peakAmplitude, amplitude)
            val normalized = (amplitude / 327.67f).toInt().coerceIn(0, 100)
            levelBar.progress = normalized
            val decibels = if (amplitude > 0) 20.0 * kotlin.math.log10(amplitude / 32767.0) else -60.0
            levelText.text = "Nivel: ${"%.1f".format(Locale.getDefault(), decibels)} dB"
            handler.postDelayed(this, 100L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        refreshLatestFile()
    }

    private fun buildInterface() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        val scroll = ScrollView(this).apply { addView(content) }
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val top = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.systemBars()).top
            } else {
                insets.systemWindowInsetTop
            }
            val bottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.systemBars()).bottom
            } else {
                insets.systemWindowInsetBottom
            }
            view.setPadding(dp(24), top + dp(16), dp(24), bottom + dp(16))
            insets
        }
        content.addView(label("Grabadora de voz", 26f, bold = true))
        content.addView(label("Graba una nota MPEG-4 con audio AAC y escucha la última toma.", 16f))
        statusText = label("Lista para grabar.", 15f)
        content.addView(statusText)
        timerText = label("Tiempo: 00:00", 18f, bold = true)
        content.addView(timerText)
        levelText = label("Nivel: — dB", 15f)
        content.addView(levelText)
        levelBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        content.addView(levelBar, matchWrap())

        recordButton = Button(this).apply {
            text = "Grabar"
            setOnClickListener {
                if (isRecording) stopRecording() else requestRecordingPermission()
            }
        }
        content.addView(recordButton, matchWrap())
        latestText = label("Última grabación: todavía no hay ninguna.", 15f)
        content.addView(latestText)
        playbackButton = Button(this).apply {
            text = "Escuchar última"
            isEnabled = false
            setOnClickListener { playLatest() }
        }
        content.addView(playbackButton, matchWrap())
        content.addView(label("La grabación se detiene y se guarda al salir de la aplicación.", 14f))
        setContentView(scroll)
    }

    private fun requestRecordingPermission() {
        when {
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                startRecording()
            shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) ->
                showPermissionRationale()
            preferences.getBoolean("asked_before", false) ->
                showPermissionDenied()
            else -> {
                preferences.edit().putBoolean("asked_before", true).apply()
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO)
            }
        }
    }

    private fun showPermissionRationale() {
        AlertDialog.Builder(this)
            .setTitle("Permiso de micrófono")
            .setMessage("Se necesita acceso al micrófono para grabar. Puedes seguir usando la aplicación sin concederlo.")
            .setNegativeButton("Ahora no") { _, _ ->
                statusText.text = "Permiso denegado: puedes volver a intentarlo cuando quieras."
            }
            .setPositiveButton("Continuar") { _, _ ->
                preferences.edit().putBoolean("asked_before", true).apply()
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO)
            }
            .show()
    }

    private fun showPermissionDenied() {
        AlertDialog.Builder(this)
            .setTitle("Micrófono no disponible")
            .setMessage("No se concedió el permiso. La aplicación sigue funcionando; si lo bloqueaste permanentemente, habilítalo en Ajustes del sistema.")
            .setPositiveButton("Entendido", null)
            .show()
        statusText.text = "Sin permiso de micrófono. No se inició ninguna grabación."
    }

    @Deprecated("Usa el resultado del diálogo de permisos del sistema")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_AUDIO) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startRecording()
        } else {
            statusText.text = "Permiso denegado. Puedes continuar usando la aplicación."
            Toast.makeText(this, "No se concedió acceso al micrófono.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startRecording() {
        if (isRecording) return
        val directory = getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: filesDir
        if (!directory.exists() && !directory.mkdirs()) {
            statusText.text = "No se pudo crear la carpeta de grabaciones."
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(directory, "nota_$stamp.m4a")
        val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else MediaRecorder()
        try {
            newRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            newRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            newRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            newRecorder.setOutputFile(file.absolutePath)
            newRecorder.prepare()
            newRecorder.start()
            recorder = newRecorder
            recordingFile = file
            recordingStartedAt = SystemClock.elapsedRealtime()
            peakAmplitude = 0
            isRecording = true
            recordButton.text = "Detener grabación"
            playbackButton.isEnabled = false
            statusText.text = "Grabando: ${file.name}"
            handler.post(meterUpdate)
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo iniciar la grabación", exception)
            try {
                newRecorder.reset()
                newRecorder.release()
            } catch (_: RuntimeException) {
            }
            file.delete()
            recorder = null
            recordingFile = null
            statusText.text = "Error al iniciar el micrófono o preparar el archivo."
            Toast.makeText(this, "No se pudo iniciar la grabación.", Toast.LENGTH_LONG).show()
        }
    }

    private fun stopRecording() {
        if (!isRecording) return
        val duration = SystemClock.elapsedRealtime() - recordingStartedAt
        val file = recordingFile
        var saved = false
        handler.removeCallbacks(meterUpdate)
        try {
            recorder?.stop()
            saved = duration >= MIN_RECORDING_MS && peakAmplitude > 0 && file?.exists() == true && file.length() > 0L
        } catch (exception: RuntimeException) {
            Log.w(TAG, "La grabación no produjo un archivo reproducible", exception)
        } finally {
            releaseRecorder()
            isRecording = false
            recordingFile = null
            recordButton.text = "Grabar"
            levelBar.progress = 0
        }

        if (saved && file != null) {
            latestFile = file
            statusText.text = if (peakAmplitude < MIN_AUDIBLE_AMPLITUDE) {
                "Grabación guardada, pero el nivel es muy bajo. Revisa el micrófono."
            } else {
                "Grabación guardada."
            }
            if (peakAmplitude < MIN_AUDIBLE_AMPLITUDE) {
                Toast.makeText(this, "Señal muy baja; comprueba el micrófono.", Toast.LENGTH_LONG).show()
            }
            refreshLatestFile()
        } else {
            file?.delete()
            statusText.text = when {
                peakAmplitude == 0 -> "No se detectó audio. Comprueba el micrófono y vuelve a grabar."
                duration < MIN_RECORDING_MS -> "Toma descartada: debe durar al menos 1 segundo."
                else -> "No se pudo guardar una grabación reproducible."
            }
            if (peakAmplitude == 0) {
                Log.w(TAG, "La grabación no recibió señal del micrófono.")
                Toast.makeText(this, "No se detectó audio del micrófono.", Toast.LENGTH_LONG).show()
            }
            refreshLatestFile()
        }
        timerText.text = "Tiempo: ${formatTime(duration)}"
    }

    private fun releaseRecorder() {
        try {
            recorder?.reset()
        } catch (_: RuntimeException) {
        }
        try {
            recorder?.release()
        } catch (_: RuntimeException) {
        }
        recorder = null
    }

    private fun playLatest() {
        val file = latestFile?.takeIf { it.exists() && it.length() > 0L }
        if (file == null) {
            statusText.text = "No hay una grabación válida para escuchar."
            refreshLatestFile()
            return
        }
        stopPlayback()
        try {
            player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    statusText.text = "Reproducción terminada."
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "Error de reproducción: $what / $extra")
                    stopPlayback()
                    statusText.text = "No se pudo reproducir el archivo."
                    true
                }
                prepare()
                start()
            }
            isPlaying = true
            playbackButton.text = "Detener reproducción"
            playbackButton.setOnClickListener {
                stopPlayback()
                statusText.text = "Reproducción detenida."
            }
            statusText.text = "Reproduciendo ${file.name}"
        } catch (exception: Exception) {
            Log.e(TAG, "Error al reproducir la grabación", exception)
            stopPlayback()
            statusText.text = "No se pudo abrir la grabación."
            Toast.makeText(this, "Error de reproducción.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: IllegalStateException) {
        }
        try {
            player?.release()
        } catch (_: RuntimeException) {
        }
        player = null
        isPlaying = false
        playbackButton.text = "Escuchar última"
        playbackButton.setOnClickListener { playLatest() }
        playbackButton.isEnabled = latestFile?.let { it.isFile && it.length() > 0L } == true
    }

    private fun refreshLatestFile() {
        val file = latestFile?.takeIf { it.isFile && it.length() > 0L } ?: recordingDirectory()
            ?.listFiles { candidate ->
                candidate.isFile && candidate.extension.equals("m4a", true) && candidate.length() > 0L
            }
            ?.maxByOrNull { it.lastModified() }
        latestFile = file
        if (file == null) {
            latestText.text = "Última grabación: todavía no hay ninguna."
            playbackButton.isEnabled = false
        } else {
            latestText.text = "Archivo: ${file.name}\nTamaño: ${"%.1f".format(Locale.getDefault(), file.length() / 1024.0)} KB"
            playbackButton.isEnabled = !isRecording
        }
    }

    override fun onStop() {
        if (isRecording) stopRecording()
        if (isPlaying) stopPlayback()
        super.onStop()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (isRecording) stopRecording()
        stopPlayback()
        releaseRecorder()
        super.onDestroy()
    }

    private fun label(text: String, size: Float, bold: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = size
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(8), 0, dp(8))
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(8) }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun formatTime(milliseconds: Long): String {
        val seconds = milliseconds / 1000
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60)
    }

    private fun recordingDirectory(): File =
        getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: filesDir

    companion object {
        private const val TAG = "UD3Grabadora"
        private const val REQUEST_AUDIO = 10
        private const val MIN_RECORDING_MS = 1_000L
        private const val MIN_AUDIBLE_AMPLITUDE = 100
    }
}
