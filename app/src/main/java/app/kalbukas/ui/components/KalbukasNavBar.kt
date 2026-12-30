package app.kalbukas.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kalbukas.ui.navigation.TopLevelDestination
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

/** Bottom inset reserved for the floating navigation bar when tab content renders edge-to-edge behind it. */
val LocalBottomBarPadding = compositionLocalOf { 0.dp }

/**
 * Floating full-capsule navigation bar. Unselected tabs show a centered icon;
 * the active tab expands into a solid ink pill with label.
 */
@Composable
fun KalbukasFloatingNavBar(
    isSelected: (TopLevelDestination) -> Boolean,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TopLevelDestination.entries.forEach { destination ->
                    val selectedNow = isSelected(destination)
                    val label = stringResource(destination.label)
                    val bgColor by animateColorAsState(
                        targetValue = if (selectedNow) tokens.pillInkBg else Color.Transparent,
                        animationSpec = tween(KalbukasMotion.SHORT_MS),
                        label = "nav-pill-bg-${destination.name}",
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (selectedNow) tokens.pillInkFg else scheme.onSurfaceVariant,
                        animationSpec = tween(KalbukasMotion.SHORT_MS),
                        label = "nav-pill-fg-${destination.name}",
                    )
                    Surface(
                        shape = CircleShape,
                        color = bgColor,
                        modifier =
                            Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Tab,
                                    onClick = { onSelect(destination) },
                                ).semantics {
                                    selected = selectedNow
                                    contentDescription = label
                                }.animateContentSize(animationSpec = tween(KalbukasMotion.SHORT_MS)),
                    ) {
                        Row(
                            modifier =
                                Modifier.padding(
                                    horizontal = if (selectedNow) 14.dp else 12.dp,
                                    vertical = 10.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                painter = painterResource(destination.icon),
                                contentDescription = null,
                                tint = fgColor,
                                modifier = Modifier.size(21.dp),
                            )
                            if (selectedNow) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fgColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
