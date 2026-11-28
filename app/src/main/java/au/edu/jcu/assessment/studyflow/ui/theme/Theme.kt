package au.edu.jcu.assessment.studyflow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import au.edu.jcu.assessment.studyflow.domain.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = LavenderPrimary, onPrimary = LavenderOnPrimary,
    primaryContainer = LavenderPrimaryContainer, onPrimaryContainer = LavenderOnPrimaryContainer,
    secondary = LavenderSecondary, tertiary = LavenderTertiary,
    background = LavenderBackground, onBackground = LavenderOnSurface,
    surface = LavenderSurface, onSurface = LavenderOnSurface,
    surfaceVariant = LavenderSurfaceVariant, onSurfaceVariant = LavenderOnSurfaceVariant,
    outline = LavenderOutline, outlineVariant = LavenderOutlineVariant,
    error = LavenderError
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary, onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer, onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary, tertiary = DarkTertiary,
    background = DarkBackground, onBackground = DarkOnSurface,
    surface = DarkSurface, onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant, onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline, outlineVariant = DarkOutlineVariant,
    error = DarkError
)

/** Colours Material 3 has no slot for: correct / incorrect feedback. */
@Immutable
data class FeedbackColors(
    val correctContainer: Color, val onCorrect: Color,
    val incorrectContainer: Color, val onIncorrect: Color
)

private val LightFeedback = FeedbackColors(CorrectContainerLight, OnCorrectLight, IncorrectContainerLight, OnIncorrectLight)
private val DarkFeedback = FeedbackColors(CorrectContainerDark, OnCorrectDark, IncorrectContainerDark, OnIncorrectDark)

private val LocalFeedbackColors = staticCompositionLocalOf { LightFeedback }

object StudyFlowTheme {
    val feedback: FeedbackColors
        @Composable @ReadOnlyComposable get() = LocalFeedbackColors.current
}

@Composable
fun StudyFlowTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalFeedbackColors provides if (dark) DarkFeedback else LightFeedback) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = Typography,
            content = content
        )
    }
}
