package au.edu.jcu.assessment.studyflow.ui.lofi

import androidx.lifecycle.ViewModel
import au.edu.jcu.assessment.studyflow.domain.repository.LofiPlayerController
import au.edu.jcu.assessment.studyflow.domain.repository.LofiPlayerState
import kotlinx.coroutines.flow.StateFlow

/** Thin wrapper: the app-wide player controller owns playback, so music survives leaving this screen. */
class LofiViewModel(private val controller: LofiPlayerController) : ViewModel() {
    val uiState: StateFlow<LofiPlayerState> = controller.state

    init {
        controller.loadPlaylist() // loads the list only; nothing plays until the student presses play
    }

    fun retryLoad() = controller.loadPlaylist()
    fun togglePlayPause() = controller.togglePlayPause()
    fun next() = controller.next()
    fun previous() = controller.previous()
}
