package com.example.process

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import com.example.data.db.AudioQueueTrackEntity
import com.example.model.ExecutionMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

enum class AudioRepeatMode(val label: String) {
    Off("Off"),
    All("All"),
    One("One")
}

data class AudioPlaybackState(
    val currentTrack: AudioQueueTrackEntity? = null,
    val isPlaying: Boolean = false,
    val isPrepared: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: AudioRepeatMode = AudioRepeatMode.Off,
    val audioFocusLost: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Native offline AudioPlaybackEngine with AudioManager focus handling,
 * ExecutionMode.PlayingMedia lease, MediaMetadataRetriever extraction,
 * and graceful corrupt/codec/permission fallback logging.
 */
class AudioPlaybackEngine(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var mediaPlayer: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var onTrackEndedCallback: (() -> Unit)? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                pauseInternal(focusLost = true)
                RuntimeGuard.log("AudioFocus", "Paused playback due to audio focus loss ($focusChange)")
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                try { mediaPlayer?.setVolume(0.25f, 0.25f) } catch (_: Throwable) {}
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                try { mediaPlayer?.setVolume(1f, 1f) } catch (_: Throwable) {}
                _state.value = _state.value.copy(audioFocusLost = false)
            }
        }
    }

    fun setOnTrackEnded(callback: () -> Unit) {
        onTrackEndedCallback = callback
    }

    fun playTrack(track: AudioQueueTrackEntity) {
        releasePlayer()
        val hasFocus = requestAudioFocus()
        if (!hasFocus) {
            _state.value = _state.value.copy(
                currentTrack = track,
                isPlaying = false,
                audioFocusLost = true,
                errorMessage = "Audio focus unavailable"
            )
            RuntimeGuard.log("AudioPlayer", "Audio focus denied for ${track.title}")
            return
        }

        _state.value = _state.value.copy(
            currentTrack = track,
            isPlaying = false,
            isPrepared = false,
            positionMs = 0L,
            durationMs = track.durationMs,
            audioFocusLost = false,
            errorMessage = null
        )

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val file = File(track.filePath)
                when {
                    file.exists() && file.canRead() -> setDataSource(track.filePath)
                    track.uriString.isNotBlank() -> setDataSource(context, Uri.parse(track.uriString))
                    else -> throw IllegalStateException("File inaccessible or permission denied")
                }
                setOnPreparedListener { player ->
                    val dur = player.duration.coerceAtLeast(0).toLong()
                    player.start()
                    RuntimeGuard.enterMode(ExecutionMode.PlayingMedia)
                    _state.value = _state.value.copy(
                        isPrepared = true,
                        isPlaying = true,
                        durationMs = dur,
                        errorMessage = null
                    )
                    RuntimeGuard.log("AudioPlayer", "Playing: ${track.title} (${dur / 1000L}s)")
                }
                setOnCompletionListener {
                    RuntimeGuard.exitMode(ExecutionMode.PlayingMedia)
                    _state.value = _state.value.copy(isPlaying = false, positionMs = _state.value.durationMs)
                    onTrackEndedCallback?.invoke()
                }
                setOnErrorListener { _, what, extra ->
                    RuntimeGuard.exitMode(ExecutionMode.PlayingMedia)
                    val msg = "Unsupported codec or corrupt audio ($what/$extra)"
                    _state.value = _state.value.copy(isPlaying = false, isPrepared = false, errorMessage = msg)
                    RuntimeGuard.log("AudioPlayer", "$msg — ${track.title}")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (t: Throwable) {
            RuntimeGuard.exitMode(ExecutionMode.PlayingMedia)
            val msg = t.message ?: "Unable to open audio track"
            _state.value = _state.value.copy(isPlaying = false, isPrepared = false, errorMessage = msg)
            RuntimeGuard.log("AudioPlayer", "Open error: $msg (${track.title})")
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        val current = _state.value
        if (!current.isPrepared) return
        try {
            if (current.isPlaying) {
                pauseInternal(focusLost = false)
            } else {
                if (requestAudioFocus()) {
                    mp.start()
                    RuntimeGuard.enterMode(ExecutionMode.PlayingMedia)
                    _state.value = current.copy(isPlaying = true, audioFocusLost = false, errorMessage = null)
                }
            }
        } catch (t: Throwable) {
            RuntimeGuard.log("AudioPlayer", "Toggle error: ${t.message}")
        }
    }

    private fun pauseInternal(focusLost: Boolean) {
        try {
            mediaPlayer?.pause()
        } catch (_: Throwable) {}
        RuntimeGuard.exitMode(ExecutionMode.PlayingMedia)
        _state.value = _state.value.copy(
            isPlaying = false,
            audioFocusLost = focusLost
        )
    }

    fun pause() = pauseInternal(focusLost = false)

    fun seekTo(targetMs: Long) {
        val mp = mediaPlayer ?: return
        if (!_state.value.isPrepared) return
        val clamped = targetMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        try {
            mp.seekTo(clamped.toInt())
            _state.value = _state.value.copy(positionMs = clamped)
        } catch (_: Throwable) {}
    }

    fun pollPosition() {
        val mp = mediaPlayer ?: return
        val current = _state.value
        if (current.isPrepared && current.isPlaying) {
            try {
                _state.value = current.copy(positionMs = mp.currentPosition.coerceAtLeast(0).toLong())
            } catch (_: Throwable) {}
        }
    }

    fun toggleShuffle() {
        _state.value = _state.value.copy(shuffleEnabled = !_state.value.shuffleEnabled)
    }

    fun cycleRepeat() {
        val next = when (_state.value.repeatMode) {
            AudioRepeatMode.Off -> AudioRepeatMode.All
            AudioRepeatMode.All -> AudioRepeatMode.One
            AudioRepeatMode.One -> AudioRepeatMode.Off
        }
        _state.value = _state.value.copy(repeatMode = next)
    }

    suspend fun extractMetadata(path: String, uriString: String, fallbackTitle: String): Triple<String, Long, Int> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                val file = File(path)
                if (file.exists() && file.canRead()) {
                    retriever.setDataSource(path)
                } else if (uriString.isNotBlank()) {
                    retriever.setDataSource(context, Uri.parse(uriString))
                } else {
                    return@withContext Triple("Unknown Artist", 0L, 0)
                }
                val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull()?.div(1000) ?: 0
                Triple(artist, duration, bitrate)
            } catch (t: Throwable) {
                RuntimeGuard.log("AudioMeta", "Metadata read skipped for $fallbackTitle: ${t.message}")
                Triple("Unknown Artist", 0L, 0)
            } finally {
                try { retriever.release() } catch (_: Throwable) {}
            }
        }

    private fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
            focusRequest = req
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) ==
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
            }
        } catch (_: Throwable) {}
    }

    fun releasePlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Throwable) {}
        try {
            mediaPlayer?.release()
        } catch (_: Throwable) {}
        mediaPlayer = null
        RuntimeGuard.exitMode(ExecutionMode.PlayingMedia)
        abandonAudioFocus()
    }
}
