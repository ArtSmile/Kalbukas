package app.kalbukas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.ui.theme.KalbukasTheme

/**
 * Rounded Baltic badge with the 3-letter case code (`NOM`..`VOC`) in the case's color,
 * so all seven cases are visually distinct even without relying on color alone (SPEC.md §3.1, §6.4).
 */
@Composable
fun CaseAvatar(
    case: GrammaticalCase,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val accent = KalbukasTheme.colors.case(case)
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = case.code,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Non-clickable color-coded pill for a grammatical case (dot + text label so color is never the sole cue).
 */
@Composable
fun CaseTagPill(
    case: GrammaticalCase,
    label: String,
    modifier: Modifier = Modifier,
) {
    val accent = KalbukasTheme.colors.case(case)
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Box(Modifier.size(8.dp).background(accent, CircleShape))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
        }
    }
}

/** Compact 7-case color spectrum strip used on the mixed Case Lab drill card. */
@Composable
fun CaseSpectrumDots(
    modifier: Modifier = Modifier,
    dotSize: Dp = 7.dp,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        GrammaticalCase.entries.forEach { case ->
            Box(Modifier.size(dotSize).background(KalbukasTheme.colors.case(case), CircleShape))
        }
    }
}

/** Parses a grammarTag like `"LOC"` or `"ACC.SG"` into its [GrammaticalCase], or null. */
fun grammaticalCaseFromTag(tag: String?): GrammaticalCase? {
    val code = tag?.substringBefore('.')?.uppercase() ?: return null
    return GrammaticalCase.fromCode(code)
}

/** Lithuanian display name of each grammatical case (SPEC.md §3.1). */
fun GrammaticalCase.lithuanianName(): String =
    when (this) {
        GrammaticalCase.NOMINATIVE -> "Vardininkas"
        GrammaticalCase.GENITIVE -> "Kilmininkas"
        GrammaticalCase.DATIVE -> "Naudininkas"
        GrammaticalCase.ACCUSATIVE -> "Galininkas"
        GrammaticalCase.INSTRUMENTAL -> "Įnagininkas"
        GrammaticalCase.LOCATIVE -> "Vietininkas"
        GrammaticalCase.VOCATIVE -> "Šauksmininkas"
    }

/** Soft tinted pill for non-case grammar metadata or questions. */
@Composable
fun TintedPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color? = null,
) {
    val modern = KalbukasTheme.isModern
    val resolvedBorder = borderColor ?: if (modern) contentColor.copy(alpha = 0.25f) else null
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        border = resolvedBorder?.let { BorderStroke(1.dp, it) },
    ) {
        Text(
            text = if (modern) text.uppercase() else text,
            style =
                if (modern) {
                    MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                    )
                } else {
                    MaterialTheme.typography.labelMedium
                },
            color = contentColor,
            modifier =
                Modifier.padding(
                    horizontal = if (modern) 12.dp else 10.dp,
                    vertical = if (modern) 5.dp else 5.dp,
                ),
        )
    }
}
