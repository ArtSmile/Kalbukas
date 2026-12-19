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
    val tokens = KalbukasTheme.colors
    val (bg, fg) =
        when (level) {
            CefrLevel.A1 -> tokens.pillYellowBg to tokens.pillYellowFg
            CefrLevel.A2 -> tokens.pillOrangeBg to tokens.pillOrangeFg
            CefrLevel.B1 -> tokens.pillBlueBg to tokens.pillBlueFg
        }
    Text(
        text = level.name.uppercase(),
        style =
            MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            ),
        color = fg,
        modifier =
            modifier
                .background(bg, CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
