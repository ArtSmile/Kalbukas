package app.kalbukas.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.theme.KalbukasTheme
import java.util.Locale

/** Lithuanian letters that most keyboards hide (SPEC.md §6.3). */
val LithuanianLetters = listOf('ą', 'č', 'ę', 'ė', 'į', 'š', 'ų', 'ū', 'ž')

/** Inserts [text] at the cursor of [value], replacing the selection. */
fun TextFieldValue.insert(text: String): TextFieldValue {
    val start = minOf(selection.start, selection.end)
    val end = maxOf(selection.start, selection.end)
    val updated = this.text.replaceRange(start, end, text)
    return copy(text = updated, selection = TextRange(start + text.length))
}

/** Quick-letter bar above the keyboard: tap inserts the letter, long press the capital. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DiacriticBar(
    onInsert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Surface(modifier = modifier.fillMaxWidth(), tonalElevation = 3.dp) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            LithuanianLetters.forEach { letter ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .combinedClickable(
                                role = Role.Button,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onInsert(letter.toString())
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onInsert(letter.toString().uppercase(Locale.forLanguageTag("lt")))
                                },
                            ),
                ) {
                    Text(
                        letter.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Preview(name = "Light")
@Composable
private fun DiacriticBarLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { DiacriticBar(onInsert = {}) }
}

@Preview(name = "Dark")
@Composable
private fun DiacriticBarDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { DiacriticBar(onInsert = {}) }
}
