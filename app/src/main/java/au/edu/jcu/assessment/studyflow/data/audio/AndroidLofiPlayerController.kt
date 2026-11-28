package au.edu.jcu.assessment.studyflow.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import au.edu.jcu.assessment.studyflow.domain.repository.LofiLoadResult
import au.edu.jcu.assessment.studyflow.domain.repository.LofiPlayerController
import au.edu.jcu.assessment.studyflow.domain.repository.LofiPlayerState
import au.edu.jcu.assessment.studyflow.domain.repository.LofiRepository
import au.edu.jcu.assessment.studyflow.domain.repository.LofiStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Streams lofi tracks with the built-in MediaPlayer (no extra library).
 * Design choices, all about the student's control:
 *  - never autoplays; the student must press play
 *  - requests audio focus and pauses when another app needs the speaker
 *  - pauses when StudyFlow goes to the background (background playback would need a foreground service)
 * Everything runs on the main thread, as MediaPlayer expects.
 */
class AndroidLofiPlayerController(
    context: Context,
    private val repository: LofiRepository
) : LofiPlayerController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _state = MutableStateFlow(LofiPlayerState())
    override val state: StateFlow<LofiPlayerState> = _state.asStateFlow()

    private var player: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> player?.setVolume(0.3f, 0.3f)
            AudioManager.AUDIOFOCUS_GAIN -> player?.setVolume(1f, 1f)
        }
    }

    override fun loadPlaylist() {
        val current = _state.value
        if (current.tracks.isNotEmpty() || current.status == LofiStatus.LOADING_LIST) return
        _state.update { it.copy(status = LofiStatus.LOADING_LIST) }
        scope.launch {
            when (val result = repository.loadTracks()) {
                is LofiLoadResult.Success -> _state.update { it.copy(status = LofiStatus.IDLE, tracks = result.tracks, currentIndex = 0) }
                LofiLoadResult.NotConfigured -> _state.update { it.copy(status = LofiStatus.NOT_CONFIGURED) }
                LofiLoadResult.NoTracks -> _state.update { it.copy(status = LofiStatus.NO_TRACKS) }
                LofiLoadResult.NetworkError -> _state.update { it.copy(status = LofiStatus.NETWORK_ERROR) }
            }
        }
    }

    override fun togglePlayPause() {
        val s = _state.value
        when {
            s.isBusy || s.tracks.isEmpty() -> Unit
            s.status == LofiStatus.PLAYING -> pause()
            s.status == LofiStatus.PAUSED && player != null -> resume()
            else -> play(s.currentIndex)
        }
    }

    override fun next() {
        val s = _state.value
        if (s.tracks.isNotEmpty()) play((s.currentIndex + 1) % s.tracks.size)
    }

    override fun previous() {
        val s = _state.value
        if (s.tracks.isNotEmpty()) play((s.currentIndex - 1 + s.tracks.size) % s.tracks.size)
    }

    override fun pause() {
        val p = player ?: return
        if (_state.value.status == LofiStatus.PLAYING) {
            runCatching { p.pause() }
            _state.update { it.copy(status = LofiStatus.PAUSED) }
        }
    }

    override fun onAppBackgrounded() = pause()

    private fun resume() {
        if (requestFocus()) {
            runCatching { player?.start() }
            _state.update { it.copy(status = LofiStatus.PLAYING) }
        }
    }

    private fun play(index: Int) {
        val track = _state.value.tracks.getOrNull(index) ?: return
        releasePlayer()
        _state.update { it.copy(currentIndex = index, status = LofiStatus.PREPARING) }
        if (!requestFocus()) {
            _state.update { it.copy(status = LofiStatus.PLAYBACK_ERROR) }
            return
        }
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(track.audioUrl)
                setOnPreparedListener { it.start(); _state.update { s -> s.copy(status = LofiStatus.PLAYING) } }
                setOnCompletionListener { next() }
                setOnErrorListener { _, _, _ ->
                    releasePlayer()
                    _state.update { s -> s.copy(status = LofiStatus.PLAYBACK_ERROR) }
                    true
                }
                prepareAsync()
            }
        } catch (e: IOException) {
            releasePlayer()
            _state.update { it.copy(status = LofiStatus.PLAYBACK_ERROR) }
        } catch (e: IllegalStateException) {
            releasePlayer()
            _state.update { it.copy(status = LofiStatus.PLAYBACK_ERROR) }
        }
    }

    private fun requestFocus(): Boolean {
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
            .also { focusRequest = it }
        return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun releasePlayer() {
        player?.let { runCatching { it.release() } }
        player = null
    }
}
