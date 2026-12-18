package com.david.ud3.e5editor

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var imageView: ImageView
    private lateinit var statusText: TextView
    private lateinit var imageInfoText: TextView
    private lateinit var comparisonText: TextView
    private lateinit var brightnessLabel: TextView
    private lateinit var contrastLabel: TextView
    private lateinit var brightnessBar: SeekBar
    private lateinit var contrastBar: SeekBar
    private lateinit var grayscaleCheck: CheckBox
    private lateinit var formatSpinner: Spinner
    private lateinit var rotateButton: Button
    private lateinit var compareButton: Button
    private lateinit var saveButton: Button

    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var workVersion = 0
    private var originalBitmap: Bitmap? = null
    private var processedBitmap: Bitmap? = null
    private var selectedUri: Uri? = null
    private var restoredSettings: RestoredSettings? = null
    private var rotationDegrees = 0
    private var selectedFormat = 0

    private val renderRunnable = Runnable { renderCurrentImage() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        val state = savedInstanceState ?: return
        val savedUri = state.getString(STATE_IMAGE_URI)
        if (savedUri != null) {
            restoredSettings = RestoredSettings(
                state.getBoolean(STATE_GRAYSCALE),
                state.getInt(STATE_BRIGHTNESS, 100),
                state.getInt(STATE_CONTRAST, 100),
                state.getInt(STATE_ROTATION)
            )
            loadImage(Uri.parse(savedUri))
        }
    }

    private fun buildInterface() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        val scroll = android.widget.ScrollView(this).apply { addView(content) }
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
            view.setPadding(dp(20), top + dp(12), dp(20), bottom + dp(12))
            insets
        }

        content.addView(label("Editor de imágenes", 25f, bold = true))
        content.addView(label("Elige una foto, aplica ajustes y compara su compresión.", 15f))
        val chooseButton = Button(this).apply {
            text = "Elegir foto"
            setOnClickListener { openImagePicker() }
        }
        content.addView(chooseButton, matchWrap())
        imageInfoText = label("No hay una imagen cargada.", 14f)
        content.addView(imageInfoText)
        imageView = ImageView(this).apply {
            contentDescription = "Vista previa de la imagen editada"
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            minimumHeight = dp(220)
            setBackgroundColor(0xFFECEFF1.toInt())
        }
        content.addView(imageView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(280)
        ).apply { topMargin = dp(6); bottomMargin = dp(6) })

        grayscaleCheck = CheckBox(this).apply {
            text = "Escala de grises"
            isEnabled = false
            setOnCheckedChangeListener { _, _ -> scheduleRender() }
        }
        content.addView(grayscaleCheck)

        brightnessLabel = label("Brillo: 0", 14f)
        content.addView(brightnessLabel)
        brightnessBar = SeekBar(this).apply {
            max = 200
            progress = 100
            isEnabled = false
            setOnSeekBarChangeListener(seekListener { value ->
                brightnessLabel.text = "Brillo: ${value - 100}"
            })
        }
        content.addView(brightnessBar, matchWrap())

        contrastLabel = label("Contraste: 100 %", 14f)
        content.addView(contrastLabel)
        contrastBar = SeekBar(this).apply {
            max = 200
            progress = 100
            isEnabled = false
            setOnSeekBarChangeListener(seekListener { value ->
                contrastLabel.text = "Contraste: $value %"
            })
        }
        content.addView(contrastBar, matchWrap())

        rotateButton = Button(this).apply {
            text = "Girar 90°"
            isEnabled = false
            setOnClickListener {
                rotationDegrees = (rotationDegrees + 90) % 360
                scheduleRender()
            }
        }
        content.addView(rotateButton, matchWrap())

        content.addView(label("Formato para comparar / guardar", 15f, bold = true))
        formatSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_item,
                listOf("JPEG · calidad 85", "PNG · calidad 100 (sin pérdida)", "WebP · calidad 80")
            ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            isEnabled = false
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    selectedFormat = position
                }
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }
        content.addView(formatSpinner, matchWrap())

        compareButton = Button(this).apply {
            text = "Comparar JPEG / PNG / WebP"
            isEnabled = false
            setOnClickListener { compareFormats() }
        }
        content.addView(compareButton, matchWrap())
        comparisonText = label("Los tamaños y tiempos aparecerán aquí al comparar.", 14f)
        content.addView(comparisonText)
        saveButton = Button(this).apply {
            text = "Guardar en galería"
            isEnabled = false
            setOnClickListener { saveToGallery() }
        }
        content.addView(saveButton, matchWrap())
        statusText = label("Las fotos se eligen con el selector del sistema.", 14f)
        content.addView(statusText)
        setContentView(scroll)
    }

    private fun seekListener(updateLabel: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            updateLabel(progress)
            if (fromUser) scheduleRender()
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
    }

    private fun openImagePicker() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent(MediaStore.ACTION_PICK_IMAGES).apply {
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
        }
        try {
            startActivityForResult(intent, REQUEST_IMAGE)
        } catch (exception: Exception) {
            Log.e(TAG, "No hay selector de fotos disponible", exception)
            statusText.text = "No se pudo abrir el selector de fotos."
        }
    }

    @Deprecated("Resultado del selector del sistema")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_IMAGE || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (exception: SecurityException) {
            Log.i(TAG, "El proveedor no ofrece permiso persistente; se usa el permiso temporal.", exception)
        } catch (exception: UnsupportedOperationException) {
            Log.i(TAG, "El proveedor no admite permisos persistentes.", exception)
        }
        loadImage(uri)
    }

    private fun loadImage(uri: Uri) {
        val token = ++workVersion
        setEditingEnabled(false)
        statusText.text = "Cargando y reduciendo la imagen…"
        imageInfoText.text = "Procesando el archivo seleccionado."
        comparisonText.text = "Los tamaños y tiempos aparecerán aquí al comparar."
        worker.execute {
            try {
                val decoded = decodeSampledImage(uri)
                mainHandler.post {
                    if (token != workVersion || isFinishing || isDestroyed) {
                        decoded.bitmap.recycle()
                        return@post
                    }
                    selectedUri = uri
                    originalBitmap = decoded.bitmap
                    processedBitmap = decoded.bitmap
                    val restore = restoredSettings
                    rotationDegrees = restore?.rotation ?: 0
                    grayscaleCheck.isChecked = restore?.grayscale ?: false
                    brightnessBar.progress = restore?.brightness ?: 100
                    contrastBar.progress = restore?.contrast ?: 100
                    restoredSettings = null
                    imageView.setImageBitmap(decoded.bitmap)
                    imageInfoText.text = "Original reducida: ${decoded.bitmap.width} × ${decoded.bitmap.height}px · inSampleSize = ${decoded.sampleSize}"
                    statusText.text = "Imagen cargada. Los cambios se calculan siempre desde el original reducido."
                    setEditingEnabled(true)
                    Log.i(TAG, "Imagen ${decoded.sourceWidth}x${decoded.sourceHeight}; inSampleSize=${decoded.sampleSize}; salida=${decoded.bitmap.width}x${decoded.bitmap.height}")
                }
            } catch (exception: Exception) {
                Log.e(TAG, "No se pudo leer la imagen", exception)
                mainHandler.post {
                    if (token != workVersion || isFinishing || isDestroyed) return@post
                    statusText.text = "No se pudo abrir la imagen. Prueba con otro archivo."
                    imageInfoText.text = "Error al decodificar la imagen."
                    setEditingEnabled(originalBitmap != null)
                    toast("Error al cargar la foto.")
                }
            }
        }
    }

    @Throws(IOException::class)
    private fun decodeSampledImage(uri: Uri): DecodedImage {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = contentResolver.openInputStream(uri)
            ?: throw IOException("El proveedor no abrió el archivo.")
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("El archivo no contiene una imagen legible.")

        var sampleSize = 1
        while (maxOf(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) >= MAX_PREVIEW_SIDE) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("No se pudo decodificar la imagen.")
        return DecodedImage(bitmap, sampleSize, bounds.outWidth, bounds.outHeight)
    }

    private fun scheduleRender() {
        if (originalBitmap == null) return
        workVersion++
        compareButton.isEnabled = false
        saveButton.isEnabled = false
        mainHandler.removeCallbacks(renderRunnable)
        mainHandler.postDelayed(renderRunnable, 120L)
    }

    private fun renderCurrentImage() {
        val source = originalBitmap ?: return
        val token = workVersion
        val grayscale = grayscaleCheck.isChecked
        val brightness = brightnessBar.progress
        val contrast = contrastBar.progress
        val rotation = rotationDegrees
        statusText.text = "Aplicando ajustes…"
        worker.execute {
            try {
                val result = transform(source, grayscale, brightness, contrast, rotation)
                mainHandler.post {
                    if (token != workVersion || isFinishing || isDestroyed) {
                        if (result !== source && !result.isRecycled) result.recycle()
                        return@post
                    }
                    processedBitmap = result
                    imageView.setImageBitmap(result)
                    comparisonText.text = "Vuelve a comparar para medir esta versión editada."
                    statusText.text = "Cambios aplicados desde la imagen original."
                    compareButton.isEnabled = true
                    saveButton.isEnabled = true
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Falló el procesamiento de imagen", exception)
                mainHandler.post {
                    if (token == workVersion && !isFinishing && !isDestroyed) {
                        statusText.text = "No se pudieron aplicar los cambios."
                        compareButton.isEnabled = processedBitmap != null
                        saveButton.isEnabled = processedBitmap != null
                        toast("Error al procesar la imagen.")
                    }
                }
            }
        }
    }

    private fun transform(
        source: Bitmap,
        grayscale: Boolean,
        brightnessProgress: Int,
        contrastProgress: Int,
        rotation: Int
    ): Bitmap {
        val contrast = contrastProgress / 100f
        val brightnessOffset = ((brightnessProgress - 100) / 100f) * 255f
        val contrastOffset = 128f * (1f - contrast) + brightnessOffset
        val red = if (grayscale) 0.213f else 1f
        val green = if (grayscale) 0.715f else 0f
        val blue = if (grayscale) 0.072f else 0f
        val secondRed = if (grayscale) 0.213f else 0f
        val secondGreen = if (grayscale) 0.715f else 1f
        val secondBlue = if (grayscale) 0.072f else 0f
        val thirdRed = if (grayscale) 0.213f else 0f
        val thirdGreen = if (grayscale) 0.715f else 0f
        val thirdBlue = if (grayscale) 0.072f else 1f
        val matrix = ColorMatrix(floatArrayOf(
            red * contrast, green * contrast, blue * contrast, 0f, contrastOffset,
            secondRed * contrast, secondGreen * contrast, secondBlue * contrast, 0f, contrastOffset,
            thirdRed * contrast, thirdGreen * contrast, thirdBlue * contrast, 0f, contrastOffset,
            0f, 0f, 0f, 1f, 0f
        ))
        val filtered = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        Canvas(filtered).drawBitmap(source, 0f, 0f, paint)
        if (rotation == 0) return filtered
        val rotated = Bitmap.createBitmap(
            filtered, 0, 0, filtered.width, filtered.height,
            Matrix().apply { postRotate(rotation.toFloat()) }, true
        )
        if (rotated !== filtered) filtered.recycle()
        return rotated
    }

    private fun compareFormats() {
        val snapshot = processedBitmap ?: return
        val token = workVersion
        compareButton.isEnabled = false
        statusText.text = "Midiendo compresión y tiempo…"
        worker.execute {
            try {
                val results = FORMAT_SPECS.map { spec ->
                    val stream = ByteArrayOutputStream()
                    val start = SystemClock.elapsedRealtimeNanos()
                    val success = snapshot.compress(spec.format, spec.quality, stream)
                    val elapsedMs = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                    if (!success || stream.size() == 0) throw IOException("Falló la compresión ${spec.label}.")
                    CompressionResult(spec, stream.size().toLong(), elapsedMs)
                }
                mainHandler.post {
                    if (token != workVersion || isFinishing || isDestroyed) return@post
                    comparisonText.text = results.joinToString("\n") { result ->
                        "${result.spec.label} (calidad ${result.spec.quality}): " +
                            "${"%.1f".format(Locale.getDefault(), result.bytes / 1024.0)} KB · " +
                            "${"%.2f".format(Locale.getDefault(), result.elapsedMs)} ms"
                    }
                    statusText.text = "Comparación completada para la imagen editada actual."
                    compareButton.isEnabled = true
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Falló la comparación de formatos", exception)
                mainHandler.post {
                    if (token == workVersion && !isFinishing && !isDestroyed) {
                        statusText.text = "No se pudo completar la comparación."
                        compareButton.isEnabled = true
                        toast("Error al medir los formatos.")
                    }
                }
            }
        }
    }

    private fun saveToGallery() {
        val bitmap = processedBitmap ?: return
        val spec = FORMAT_SPECS[selectedFormat]
        saveButton.isEnabled = false
        statusText.text = "Guardando en Pictures/UD3…"
        worker.execute {
            var inserted: Uri? = null
            try {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "edicion_$stamp.${spec.extension}")
                    put(MediaStore.Images.Media.MIME_TYPE, spec.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/UD3")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val destination = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("MediaStore no creó el elemento.")
                inserted = destination
                contentResolver.openOutputStream(destination, "w")?.use { output ->
                    if (!bitmap.compress(spec.format, spec.quality, output)) {
                        throw IOException("Falló la compresión para guardar.")
                    }
                } ?: throw IOException("No se pudo abrir el destino de galería.")
                val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                contentResolver.update(destination, ready, null, null)
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    statusText.text = "Guardada en Pictures/UD3 como ${spec.extension.uppercase(Locale.ROOT)}."
                    saveButton.isEnabled = processedBitmap != null
                    toast("Imagen guardada en la galería.")
                }
            } catch (exception: Exception) {
                inserted?.let { uri -> try { contentResolver.delete(uri, null, null) } catch (_: Exception) { } }
                Log.e(TAG, "No se pudo guardar en la galería", exception)
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    statusText.text = "Error al guardar. Comprueba el espacio disponible."
                    saveButton.isEnabled = processedBitmap != null
                    toast("No se pudo guardar la imagen.")
                }
            }
        }
    }

    private fun setEditingEnabled(enabled: Boolean) {
        grayscaleCheck.isEnabled = enabled
        brightnessBar.isEnabled = enabled
        contrastBar.isEnabled = enabled
        rotateButton.isEnabled = enabled
        formatSpinner.isEnabled = enabled
        compareButton.isEnabled = enabled
        saveButton.isEnabled = enabled
    }

    override fun onSaveInstanceState(outState: Bundle) {
        selectedUri?.let { outState.putString(STATE_IMAGE_URI, it.toString()) }
        outState.putBoolean(STATE_GRAYSCALE, grayscaleCheck.isChecked)
        outState.putInt(STATE_BRIGHTNESS, brightnessBar.progress)
        outState.putInt(STATE_CONTRAST, contrastBar.progress)
        outState.putInt(STATE_ROTATION, rotationDegrees)
        super.onSaveInstanceState(outState)
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        workVersion++
        mainHandler.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun label(text: String, size: Float, bold: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = size
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(5), 0, dp(5))
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(4) }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private data class DecodedImage(
        val bitmap: Bitmap,
        val sampleSize: Int,
        val sourceWidth: Int,
        val sourceHeight: Int
    )

    private data class FormatSpec(
        val label: String,
        val extension: String,
        val mimeType: String,
        val format: Bitmap.CompressFormat,
        val quality: Int
    )

    private data class CompressionResult(val spec: FormatSpec, val bytes: Long, val elapsedMs: Double)
    private data class RestoredSettings(
        val grayscale: Boolean,
        val brightness: Int,
        val contrast: Int,
        val rotation: Int
    )

    companion object {
        private const val TAG = "UD3EditorImagen"
        private const val REQUEST_IMAGE = 20
        private const val MAX_PREVIEW_SIDE = 1080
        private const val STATE_IMAGE_URI = "selected_image_uri"
        private const val STATE_GRAYSCALE = "grayscale"
        private const val STATE_BRIGHTNESS = "brightness"
        private const val STATE_CONTRAST = "contrast"
        private const val STATE_ROTATION = "rotation"
        private val FORMAT_SPECS = listOf(
            FormatSpec("JPEG", "jpg", "image/jpeg", Bitmap.CompressFormat.JPEG, 85),
            FormatSpec("PNG", "png", "image/png", Bitmap.CompressFormat.PNG, 100),
            FormatSpec(
                "WebP", "webp", "image/webp",
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
                else Bitmap.CompressFormat.WEBP,
                80
            )
        )
    }
}
