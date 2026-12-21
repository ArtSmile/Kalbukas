package app.kalbukas.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.kalbukas.R
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

/** First-launch welcome screen with daily goal, AI voice disclosure, and optional notification permission. */
@Composable
fun OnboardingScreen(
    onFinish: (dailyGoalXp: Int, notificationsEnabled: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberKalbukasHaptics()
    var goal by remember { mutableIntStateOf(20) }
    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notificationsGranted = granted
            if (granted) haptics.confirm()
        }

    OnboardingContent(
        selectedGoal = goal,
        notificationsEnabled = notificationsGranted,
        showNotificationButton = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        onSelectGoal = {
            haptics.tap()
            goal = it
        },
        onRequestNotifications = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onStart = {
            haptics.confirm()
            onFinish(goal, notificationsGranted)
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingContent(
    selectedGoal: Int,
    notificationsEnabled: Boolean,
    showNotificationButton: Boolean,
    onSelectGoal: (Int) -> Unit,
    onRequestNotifications: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(KalbukasMotion.LONG_MS, easing = KalbukasMotion.EmphasizedDecel))
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(scheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Surface(
            shape = CircleShape,
            color = scheme.surface,
            border = BorderStroke(2.dp, scheme.primary.copy(alpha = 0.35f)),
            modifier =
                Modifier
                    .scale(0.85f + entrance.value * 0.15f)
                    .size(124.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(108.dp),
                )
            }
        }

        Column(
            modifier = Modifier.alpha(entrance.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TintedPill(
                text = stringResource(R.string.about_offline_badge),
                containerColor = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer,
            )
            Text(
                stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.onboarding_body),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.onboarding_goal_title), style = MaterialTheme.typography.titleMedium)
                val goals = UserSettings.DAILY_GOAL_OPTIONS
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    goals.forEachIndexed { idx, value ->
                        SegmentedButton(
                            selected = selectedGoal == value,
                            onClick = { onSelectGoal(value) },
                            shape = SegmentedButtonDefaults.itemShape(idx, goals.size),
                        ) {
                            Text(stringResource(R.string.onboarding_goal_option, value), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Mandatory AI-synthesized voice disclosure (SPEC.md ADR-3 Attachment A c).
        Surface(
            shape = MaterialTheme.shapes.large,
            color = baltic.warningContainer,
            border = BorderStroke(1.dp, baltic.warning.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_volume),
                    contentDescription = null,
                    tint = baltic.warning,
                    modifier = Modifier.size(20.dp).padding(top = 2.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.onboarding_ai_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = baltic.onWarningContainer,
                    )
                    Text(
                        stringResource(R.string.onboarding_ai_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = baltic.onWarningContainer,
                    )
                }
            }
        }

        if (showNotificationButton) {
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                OutlinedButton(
                    onClick = onRequestNotifications,
                    enabled = !notificationsEnabled,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(
                        painterResource(if (notificationsEnabled) R.drawable.ic_check else R.drawable.ic_flame),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        stringResource(
                            if (notificationsEnabled) {
                                R.string.onboarding_notifications_on
                            } else {
                                R.string.onboarding_notifications
                            },
                        ),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onStart,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        ) {
            Text(stringResource(R.string.onboarding_start), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun OnboardingLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        OnboardingContent(20, false, true, {}, {}, {})
    }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun OnboardingDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        OnboardingContent(30, true, true, {}, {}, {})
    }
}
