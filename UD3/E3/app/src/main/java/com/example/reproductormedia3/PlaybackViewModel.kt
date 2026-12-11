package com.example.reproductormedia3

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class PlaybackViewModel(application: Application) : AndroidViewModel(application) {
    val player: ExoPlayer = ExoPlayer.Builder(application).build()

    private val _status = MutableStateFlow("")
    val status = _status.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()

    private val _trackTitle = MutableStateFlow("")
    val trackTitle = _trackTitle.asStateFlow()

    private var resumeAfterBackground = false

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> updateStatus("Cargando…")
                Player.STATE_READY -> updateStatus("Listo")
                Player.STATE_ENDED -> updateStatus("Terminado")
                Player.STATE_IDLE -> if (_errorMessage.value == null) updateStatus("Cargando…")
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _trackTitle.value = when (player.currentMediaItemIndex) {
                LOCAL_TRACK -> "Vídeo local (con subtítulos)"
                NETWORK_TRACK -> "Vídeo de Internet"
                else -> mediaItem?.mediaMetadata?.title?.toString().orEmpty()
            }
            _errorMessage.value = null
        }

        override fun onPlayerError(error: PlaybackException) {
            val hint = when (error.errorCodeName) {
                "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED",
                "ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT",
                "ERROR_CODE_IO_BAD_HTTP_STATUS" ->
                    "Revisa la conexión a Internet y vuelve a intentarlo."
                "ERROR_CODE_IO_FILE_NOT_FOUND" ->
                    "No se encontró el archivo de vídeo."
                else ->
                    "Comprueba la conexión o el formato del vídeo y vuelve a intentarlo."
            }
            _errorMessage.value =
                "No se pudo reproducir «${_trackTitle.value}». $hint (código: ${error.errorCodeName})"
            updateStatus("Error")
            Log.e(TAG, "Error de reproducción: ${error.errorCodeName}", error)
        }
    }

    init {
        player.addListener(listener)
        player.setMediaItems(
            listOf(
                MediaItem.Builder()
                    .setMediaId("video-local")
                    .setUri("asset:///video_prueba.mp4")
                    .setSubtitleConfigurations(
                        listOf(
                            MediaItem.SubtitleConfiguration.Builder(
                                Uri.parse("asset:///subtitulos_es.vtt")
                            )
                                .setMimeType(MimeTypes.TEXT_VTT)
                                .setLanguage("es")
                                .setLabel("Español")
                                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                .build()
                        )
                    )
                    .build(),
                MediaItem.Builder()
                    .setMediaId("video-internet")
                    .setUri(NETWORK_VIDEO_URL)
                    .build()
            )
        )
        player.prepare()
        player.playWhenReady = true
        updateStatus("Cargando…")
        _trackTitle.value = "Vídeo local (con subtítulos)"
    }

    fun moveTrack(offset: Int) {
        val count = player.mediaItemCount
        if (count == 0) return
        val nextIndex = (player.currentMediaItemIndex + offset + count) % count
        _errorMessage.value = null
        player.seekTo(nextIndex, 0L)
        player.playWhenReady = true
    }

    fun retry() {
        val index = player.currentMediaItemIndex.takeIf { it >= 0 } ?: LOCAL_TRACK
        val position = player.currentPosition.coerceAtLeast(0L)
        _errorMessage.value = null
        updateStatus("Cargando…")
        player.seekTo(index, position)
        player.prepare()
        player.playWhenReady = true
    }

    fun onAppBackgrounded() {
        resumeAfterBackground = player.playWhenReady
        player.pause()
    }

    fun onAppForegrounded() {
        if (resumeAfterBackground && _errorMessage.value == null) {
            player.play()
        }
        resumeAfterBackground = false
    }

    private fun updateStatus(value: String) {
        if (_status.value == value) return
        _status.value = value
        Log.d(TAG, "Estado: $value")
    }

    override fun onCleared() {
        player.removeListener(listener)
        player.release()
        super.onCleared()
    }

    private companion object {
        const val TAG = "Media3Player"
        const val LOCAL_TRACK = 0
        const val NETWORK_TRACK = 1
        const val NETWORK_VIDEO_URL =
            "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4"
    }
}
