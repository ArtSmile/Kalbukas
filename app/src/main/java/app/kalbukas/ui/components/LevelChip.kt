package app.kalbukas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kalbukas.domain.model.CefrLevel
import app.kalbukas.ui.theme.KalbukasTheme

@Composable
fun LevelChip(
    level: CefrLevel,
    modifier: Modifier = Modifier,
) {
    val modern = KalbukasTheme.isModern
    val tokens = KalbukasTheme.colors
    val (bg, fg) =
        if (modern) {
            when (level) {
                CefrLevel.A1 -> tokens.pillYellowBg to tokens.pillYellowFg
                CefrLevel.A2 -> tokens.pillOrangeBg to tokens.pillOrangeFg
                CefrLevel.B1 -> tokens.pillBlueBg to tokens.pillBlueFg
            }
        } else {
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        }
    Text(
        text = level.name.uppercase(),
        style =
            if (modern) {
                MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
            } else {
                MaterialTheme.typography.labelMedium
            },
        color = fg,
        modifier =
            modifier
                .background(bg, if (modern) CircleShape else MaterialTheme.shapes.extraSmall)
                .padding(horizontal = if (modern) 10.dp else 8.dp, vertical = if (modern) 4.dp else 2.dp),
    )
}
