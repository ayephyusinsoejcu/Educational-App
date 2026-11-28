package au.edu.jcu.assessment.studyflow.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Lavender + white palette. Contrast ratios were calculated with the WCAG formula:
 * all text pairs are >= 4.5:1 and outline colours are >= 3:1 (see docs/UI_UX_DESIGN.md).
 */

// ---- Light ----
val LavenderBackground = Color(0xFFF7F4FF)
val LavenderSurface = Color(0xFFFFFFFF)
val LavenderSurfaceVariant = Color(0xFFEFE9FF)
val LavenderPrimary = Color(0xFF6B54B8)
val LavenderOnPrimary = Color(0xFFFFFFFF)
val LavenderPrimaryContainer = Color(0xFFE6DEFF)
val LavenderOnPrimaryContainer = Color(0xFF2B1B66)
val LavenderSecondary = Color(0xFF5A5670)
val LavenderTertiary = Color(0xFF8B6FD6)
val LavenderOnSurface = Color(0xFF1D1B26)
val LavenderOnSurfaceVariant = Color(0xFF5A5670)
val LavenderOutline = Color(0xFF7B7690)
val LavenderOutlineVariant = Color(0xFFD8D0EE)
val LavenderError = Color(0xFFB3261E)

// ---- Dark ----
val DarkBackground = Color(0xFF14111C)
val DarkSurface = Color(0xFF1C1826)
val DarkSurfaceVariant = Color(0xFF2A2438)
val DarkPrimary = Color(0xFFCDBFFF)
val DarkOnPrimary = Color(0xFF2F1D6B)
val DarkPrimaryContainer = Color(0xFF473A80)
val DarkOnPrimaryContainer = Color(0xFFE8DEFF)
val DarkSecondary = Color(0xFFC7C0D8)
val DarkTertiary = Color(0xFFB9A4F5)
val DarkOnSurface = Color(0xFFE8E3F2)
val DarkOnSurfaceVariant = Color(0xFFC7C0D8)
val DarkOutline = Color(0xFF948DAA)
val DarkOutlineVariant = Color(0xFF3B3450)
val DarkError = Color(0xFFF2B8B5)

// ---- Semantic colours (feedback). Always paired with an icon + text, never colour alone. ----
val CorrectContainerLight = Color(0xFFDFF4E4)
val OnCorrectLight = Color(0xFF0F5132)
val IncorrectContainerLight = Color(0xFFFBE4E4)
val OnIncorrectLight = Color(0xFF8A1C1C)
val CorrectContainerDark = Color(0xFF1E4D33)
val OnCorrectDark = Color(0xFFBDF0CE)
val IncorrectContainerDark = Color(0xFF5C2222)
val OnIncorrectDark = Color(0xFFFFC9C9)
