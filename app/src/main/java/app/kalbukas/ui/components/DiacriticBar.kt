package app.kalbukas.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import java.util.Locale

/** Lithuanian letters that most keyboards hide (SPEC.md §6.3). */
val LithuanianLetters = listOf('ą', 'č', 'ę', 'ė', 'į', 'š', 'ų', 'ū', 'ž')

private val LithuanianLocale: Locale = Locale.forLanguageTag("lt")
private val KeycapShape = RoundedCornerShape(10.dp)
private val MinFullFitWidth = 320.dp
private const val MAX_FULL_FIT_FONT_SCALE = 1.35f

/** Inserts [text] at the cursor of [value], replacing the selection. */
fun TextFieldValue.insert(text: String): TextFieldValue {
    val start = minOf(selection.start, selection.end)
    val end = maxOf(selection.start, selection.end)
    val updated = this.text.replaceRange(start, end, text)
    return copy(text = updated, selection = TextRange(start + text.length))
}

/**
 * Quick-letter bar above the keyboard (SPEC.md §6.3): tap inserts the lowercase letter, long press inserts uppercase.
 * Fits all 9 letters side-by-side on standard phones, falling back to horizontal scroll at large accessibility scales.
 */
@Composable
fun DiacriticBar(
    onInsert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberKalbukasHaptics()
    val fontScale = LocalDensity.current.fontScale
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                val fitAll = maxWidth >= MinFullFitWidth && fontScale <= MAX_FULL_FIT_FONT_SCALE
                if (fitAll) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LithuanianLetters.forEach { letter ->
                            DiacriticKey(
                                letter = letter,
                                haptics = haptics,
                                onInsert = onInsert,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LithuanianLetters.forEach { letter ->
                            DiacriticKey(
                                letter = letter,
                                haptics = haptics,
                                onInsert = onInsert,
                                modifier = Modifier.widthIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiacriticKey(
    letter: Char,
    haptics: KalbukasHaptics,
    onInsert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lower = letter.toString()
    val upper = lower.uppercase(LithuanianLocale)
    val label = stringResource(R.string.diacritic_letter_description, lower, upper)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "key-scale-$letter",
    )
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (pressed) scheme.primaryContainer else scheme.surfaceContainerLowest,
        animationSpec = tween(KalbukasMotion.FAST_MS),
        label = "key-bg-$letter",
    )
    val border by animateColorAsState(
        targetValue = if (pressed) scheme.primary else scheme.outlineVariant,
        animationSpec = tween(KalbukasMotion.FAST_MS),
        label = "key-border-$letter",
    )
    val content by animateColorAsState(
        targetValue = if (pressed) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = tween(KalbukasMotion.FAST_MS),
        label = "key-fg-$letter",
    )

    Surface(
        shape = KeycapShape,
        color = background,
        border = BorderStroke(1.dp, border),
        shadowElevation = if (pressed) 0.dp else 1.dp,
        modifier = modifier.scale(scale).heightIn(min = 48.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .clip(KeycapShape)
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = {
                            haptics.tap()
                            onInsert(lower)
                        },
                        onLongClick = {
                            haptics.longPress()
                            onInsert(upper)
                        },
                    ).semantics { contentDescription = label }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
        ) {
            Text(
                text = lower,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = content,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Preview(name = "Light 360dp", widthDp = 360)
@Composable
private fun DiacriticBarLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { DiacriticBar(onInsert = {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360)
@Composable
private fun DiacriticBarDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { DiacriticBar(onInsert = {}) }
}
