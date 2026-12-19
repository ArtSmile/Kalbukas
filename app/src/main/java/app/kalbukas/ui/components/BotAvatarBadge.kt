package app.kalbukas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.ui.theme.KalbukasTheme

/** Deterministic Baltic-tinted avatar monogram for league bots and duel opponents. */
@Composable
fun BotAvatarBadge(
    name: String,
    avatarKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val paletteCases = GrammaticalCase.entries
    val hash = (avatarKey.hashCode() and 0x7FFFFFFF)
    val accent = KalbukasTheme.colors.case(paletteCases[hash % paletteCases.size])
    val initial =
        name
            .trim()
            .firstOrNull()
            ?.uppercaseChar()
            ?.toString() ?: "?"

    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = accent.copy(alpha = 0.18f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.5f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
