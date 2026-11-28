package au.edu.jcu.assessment.studyflow.ui.revision

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.edu.jcu.assessment.studyflow.domain.model.RevisionCardWithQuestion
import au.edu.jcu.assessment.studyflow.domain.model.RevisionSummary
import au.edu.jcu.assessment.studyflow.domain.repository.RevisionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RevisionUiState(
    val isLoading: Boolean = true,
    val currentCard: RevisionCardWithQuestion? = null,
    val isRevealed: Boolean = false,
    val summary: RevisionSummary = RevisionSummary(0, 0, 0, 0),
    val reviewedThisSession: Int = 0
) {
    /** The student has no flashcards at all yet (nothing missed so far). */
    val hasNoCards: Boolean get() = !isLoading && summary.totalCards == 0
    /** Cards exist, but none are due right now. */
    val allCaughtUp: Boolean get() = !isLoading && summary.totalCards > 0 && currentCard == null
}

/**
 * The due-card list is a Flow from Room. When a card is reviewed it gets a new due date, Room re-emits,
 * and the next card appears automatically: the UI never has to manage a queue by hand.
 */
class RevisionViewModel(private val repository: RevisionRepository) : ViewModel() {

    private val revealed = MutableStateFlow(false)
    private val reviewedThisSession = MutableStateFlow(0)
    private var reviewInFlight = false

    val uiState: StateFlow<RevisionUiState> = combine(
        repository.observeDueCards(),
        repository.observeSummary(),
        revealed,
        reviewedThisSession
    ) { due, summary, isRevealed, reviewed ->
        RevisionUiState(
            isLoading = false,
            currentCard = due.firstOrNull(),
            isRevealed = isRevealed,
            summary = summary,
            reviewedThisSession = reviewed
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RevisionUiState())

    fun reveal() {
        if (uiState.value.currentCard != null) revealed.value = true
    }

    /** [knewIt] true = "I Know This", false = "Review Again". Ignored while a previous tap is still being saved. */
    fun review(knewIt: Boolean) {
        val card = uiState.value.currentCard ?: return
        if (reviewInFlight) return
        reviewInFlight = true
        viewModelScope.launch {
            try {
                repository.review(card.card.id, knewIt)
                revealed.value = false
                reviewedThisSession.update { it + 1 }
            } finally {
                reviewInFlight = false
            }
        }
    }
}
