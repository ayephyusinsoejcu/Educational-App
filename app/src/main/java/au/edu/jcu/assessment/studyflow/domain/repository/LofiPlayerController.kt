package au.edu.jcu.assessment.studyflow.domain.repository

import au.edu.jcu.assessment.studyflow.domain.model.LofiTrack
import kotlinx.coroutines.flow.StateFlow

enum class LofiStatus { IDLE, LOADING_LIST, PREPARING, PLAYING, PAUSED, NOT_CONFIGURED, NO_TRACKS, NETWORK_ERROR, PLAYBACK_ERROR }

data class LofiPlayerState(
    val status: LofiStatus = LofiStatus.IDLE,
    val tracks: List<LofiTrack> = emptyList(),
    val currentIndex: Int = 0
) {
    val currentTrack: LofiTrack? get() = tracks.getOrNull(currentIndex)
    val isPlaying: Boolean get() = status == LofiStatus.PLAYING
    val isBusy: Boolean get() = status == LofiStatus.LOADING_LIST || status == LofiStatus.PREPARING
}

/**
 * App-wide music controller (so music keeps playing while the student moves between screens).
 * Nothing plays until the student presses play, and playback pauses when the app leaves the foreground.
 */
interface LofiPlayerController {
    val state: StateFlow<LofiPlayerState>
    fun loadPlaylist()
    fun togglePlayPause()
    fun next()
    fun previous()
    fun pause()
    fun onAppBackgrounded()
}
