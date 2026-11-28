package au.edu.jcu.assessment.studyflow.ui.lofi

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.edu.jcu.assessment.studyflow.domain.repository.LofiPlayerState
import au.edu.jcu.assessment.studyflow.domain.repository.LofiStatus
import au.edu.jcu.assessment.studyflow.ui.components.ErrorState
import au.edu.jcu.assessment.studyflow.ui.components.InfoBanner
import au.edu.jcu.assessment.studyflow.ui.components.LoadingState
import au.edu.jcu.assessment.studyflow.ui.components.ScreenColumn
import au.edu.jcu.assessment.studyflow.ui.components.ScreenHeader
import au.edu.jcu.assessment.studyflow.ui.components.StudyCard

@Composable
fun LofiScreen(viewModel: LofiViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LofiContent(state, viewModel::togglePlayPause, viewModel::next, viewModel::previous, viewModel::retryLoad, onBack)
}

@Composable
fun LofiContent(
    state: LofiPlayerState,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    when (state.status) {
        LofiStatus.LOADING_LIST -> LoadingState("Finding lofi tracks...")
        LofiStatus.NOT_CONFIGURED -> ScreenColumn {
            ScreenHeader("Lofi Music", onBack = onBack)
            InfoBanner(
                "Lofi music needs a free Jamendo client ID. Add JAMENDO_CLIENT_ID=your_id to local.properties and rebuild. " +
                    "The README explains how. Nothing else in StudyFlow needs it."
            )
            Text(
                "StudyFlow streams existing Creative Commons lofi tracks. It does not generate music with AI.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LofiStatus.NO_TRACKS -> ErrorState("No lofi tracks were found right now.", onRetry = onRetry, secondaryLabel = "Back", onSecondary = onBack)
        LofiStatus.NETWORK_ERROR -> ErrorState("Could not load music. Check your internet connection.", onRetry = onRetry, secondaryLabel = "Back", onSecondary = onBack)
        else -> ScreenColumn {
            ScreenHeader("Lofi Music", subtitle = "Optional background music for studying", onBack = onBack)
            val track = state.currentTrack
            StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(40.dp))
                    Column {
                        Text(track?.title ?: "No track", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(track?.artist ?: "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Text(
                    when (state.status) {
                        LofiStatus.PREPARING -> "Preparing..."
                        LofiStatus.PLAYING -> "Playing"
                        LofiStatus.PAUSED -> "Paused"
                        LofiStatus.PLAYBACK_ERROR -> "This track could not be played. Try the next one."
                        else -> "Press play to start"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track", modifier = Modifier.size(32.dp))
                }
                Row(modifier = Modifier.width(24.dp)) {}
                FilledIconButton(onClick = onToggle, modifier = Modifier.size(72.dp), colors = IconButtonDefaults.filledIconButtonColors()) {
                    if (state.isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(
                            if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause music" else "Play music",
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Row(modifier = Modifier.width(24.dp)) {}
                IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Next track", modifier = Modifier.size(32.dp))
                }
            }

            track?.let { t ->
                StudyCard {
                    Text("Credits", style = MaterialTheme.typography.titleSmall)
                    Text("\"${t.title}\" by ${t.artist}, from the Jamendo catalogue (Creative Commons).", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        t.pageUrl?.let { url ->
                            OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) { Text("Track page") }
                        }
                        t.licenseUrl?.let { url ->
                            OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) { Text("Licence") }
                        }
                    }
                }
            }
            Text(
                "Music never starts by itself and pauses when you leave StudyFlow.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
