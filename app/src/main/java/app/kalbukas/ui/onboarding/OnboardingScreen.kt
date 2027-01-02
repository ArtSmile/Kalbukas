package app.kalbukas.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.kalbukas.R
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.BalticCapsuleProgressBar
import app.kalbukas.ui.components.KalbukasBottomActionBar
import app.kalbukas.ui.components.PrimaryPillButton
import app.kalbukas.ui.components.StageCompactPill
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.StatusBarAppearanceEffect
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.bannerWaveAccents
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Step-by-step welcome & preference setup shown on first launch, after progress reset,
 * and after upgrading from an older version without this onboarding flow.
 */
@Composable
fun OnboardingScreen(
    initialSettings: UserSettings,
    speakingText: String?,
    onPlaySample: (text: String, speed: Float) -> Unit,
    onStopAudio: () -> Unit,
    onFinish: (
        answerStrictness: AnswerStrictness,
        showStress: Boolean,
        notificationsEnabled: Boolean,
        reminderMinuteOfDay: Int,
        ttsSpeed: Float,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberKalbukasHaptics()
    val sampleText = stringResource(R.string.voice_sample_text)

    var step by rememberSaveable { mutableIntStateOf(STEP_WELCOME) }
    var strictnessName by rememberSaveable { mutableStateOf(initialSettings.answerStrictness.name) }
    val strictness = AnswerStrictness.entries.firstOrNull { it.name == strictnessName } ?: AnswerStrictness.SOFT
    var showStress by rememberSaveable { mutableStateOf(initialSettings.showStress) }
    var reminderEnabled by rememberSaveable { mutableStateOf(initialSettings.notificationsEnabled) }
    var reminderMinute by rememberSaveable { mutableIntStateOf(initialSettings.reminderMinuteOfDay) }
    var ttsSpeed by rememberSaveable { mutableFloatStateOf(initialSettings.ttsSpeed.coerceIn(SPEED_RANGE)) }
    var sampleSlow by remember { mutableStateOf(false) }

    val hasNotificationPermission = {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    var advanceAfterPermission by remember { mutableStateOf(false) }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            reminderEnabled = granted
            if (granted) haptics.confirm()
            if (advanceAfterPermission) {
                advanceAfterPermission = false
                step = STEP_VOICE
            }
        }

    BackHandler(enabled = step > STEP_WELCOME) {
        onStopAudio()
        haptics.tap()
        step--
    }

    OnboardingContent(
        step = step,
        strictness = strictness,
        showStress = showStress,
        reminderEnabled = reminderEnabled,
        reminderMinute = reminderMinute,
        ttsSpeed = ttsSpeed,
        samplePlaying = speakingText == sampleText && !sampleSlow,
        slowSamplePlaying = speakingText == sampleText && sampleSlow,
        onBack = {
            onStopAudio()
            haptics.tap()
            step = (step - 1).coerceAtLeast(STEP_WELCOME)
        },
        onSelectStrictness = {
            haptics.tap()
            strictnessName = it.name
        },
        onSelectStress = {
            haptics.tap()
            showStress = it
        },
        onSelectReminderEnabled = { enabled ->
            haptics.tap()
            if (enabled && !hasNotificationPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                reminderEnabled = true
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                reminderEnabled = enabled
            }
        },
        onSelectReminderMinute = {
            haptics.tap()
            reminderMinute = it
        },
        onSpeedChange = { ttsSpeed = it },
        onPlaySample = { slow ->
            haptics.tap()
            sampleSlow = slow
            onPlaySample(sampleText, if (slow) initialSettings.slowSpeed else ttsSpeed)
        },
        onPrimaryClick = {
            onStopAudio()
            when (step) {
                STEP_REMINDER -> {
                    if (reminderEnabled && !hasNotificationPermission() &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        advanceAfterPermission = true
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        haptics.tap()
                        step++
                    }
                }

                STEP_VOICE -> {
                    haptics.confirm()
                    onFinish(strictness, showStress, reminderEnabled, reminderMinute, ttsSpeed)
                }

                else -> {
                    haptics.tap()
                    step++
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun OnboardingContent(
    step: Int,
    strictness: AnswerStrictness,
    showStress: Boolean,
    reminderEnabled: Boolean,
    reminderMinute: Int,
    ttsSpeed: Float,
    samplePlaying: Boolean,
    slowSamplePlaying: Boolean,
    onBack: () -> Unit,
    onSelectStrictness: (AnswerStrictness) -> Unit,
    onSelectStress: (Boolean) -> Unit,
    onSelectReminderEnabled: (Boolean) -> Unit,
    onSelectReminderMinute: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPlaySample: (slow: Boolean) -> Unit,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBarAppearanceEffect(lightIcons = true)
    val tokens = KalbukasTheme.colors
    val scheme = MaterialTheme.colorScheme
    val (title, subtitle) = stepHeaderCopy(step)

    Column(
        modifier = modifier.fillMaxSize().background(scheme.background),
    ) {
        Surface(
            color = tokens.unitBanner,
            contentColor = tokens.onUnitBanner,
            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .bannerWaveAccents(
                            color1 = tokens.onUnitBanner.copy(alpha = 0.06f),
                            color2 = tokens.bannerAccent.copy(alpha = 0.14f),
                            color3 = tokens.cvPurple.copy(alpha = 0.12f),
                        ).statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (step > STEP_WELCOME) {
                        StageIconButton(
                            iconRes = R.drawable.ic_back,
                            contentDescription = stringResource(R.string.action_back),
                            onClick = onBack,
                        )
                    } else {
                        Spacer(Modifier.size(40.dp))
                    }
                    BalticCapsuleProgressBar(
                        progress = (step + 1).toFloat() / TOTAL_STEPS.toFloat(),
                        modifier = Modifier.weight(1f),
                    )
                    StageCompactPill(
                        text = stringResource(R.string.onboarding_step_label, step + 1, TOTAL_STEPS),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.onUnitBanner,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onUnitBanner.copy(alpha = 0.86f),
                    )
                }
            }
        }

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState >= initialState
                val enter =
                    slideInHorizontally(
                        tween(KalbukasMotion.MEDIUM_MS, easing = KalbukasMotion.EmphasizedDecel),
                    ) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(KalbukasMotion.MEDIUM_MS))
                val exit =
                    slideOutHorizontally(
                        tween(KalbukasMotion.SHORT_MS, easing = KalbukasMotion.EmphasizedAccel),
                    ) { if (forward) -it / 5 else it / 5 } + fadeOut(tween(KalbukasMotion.SHORT_MS))
                (enter togetherWith exit).using(SizeTransform(clip = false))
            },
            label = "onboarding-step",
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { currentStep ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (currentStep) {
                    STEP_WELCOME -> {
                        WelcomeStep()
                    }

                    STEP_DIACRITICS -> {
                        DiacriticsStep(
                            selected = strictness,
                            onSelect = onSelectStrictness,
                        )
                    }

                    STEP_STRESS -> {
                        StressStep(
                            showStress = showStress,
                            onSelect = onSelectStress,
                        )
                    }

                    STEP_REMINDER -> {
                        ReminderStep(
                            enabled = reminderEnabled,
                            minuteOfDay = reminderMinute,
                            onSelectEnabled = onSelectReminderEnabled,
                            onSelectMinute = onSelectReminderMinute,
                        )
                    }

                    STEP_VOICE -> {
                        VoiceSpeedStep(
                            speed = ttsSpeed,
                            samplePlaying = samplePlaying,
                            slowSamplePlaying = slowSamplePlaying,
                            onSpeedChange = onSpeedChange,
                            onPlaySample = onPlaySample,
                        )
                    }
                }
            }
        }

        KalbukasBottomActionBar {
            PrimaryPillButton(
                onClick = onPrimaryClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text =
                        stringResource(
                            when (step) {
                                STEP_WELCOME -> R.string.onboarding_start_setup
                                STEP_VOICE -> R.string.onboarding_start
                                else -> R.string.onboarding_next
                            },
                        ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun stepHeaderCopy(step: Int): Pair<String, String> =
    when (step) {
        STEP_WELCOME -> {
            stringResource(R.string.onboarding_title) to stringResource(R.string.onboarding_body)
        }

        STEP_DIACRITICS -> {
            stringResource(R.string.onboarding_diacritics_title) to
                stringResource(R.string.onboarding_diacritics_subtitle)
        }

        STEP_STRESS -> {
            stringResource(R.string.onboarding_stress_title) to stringResource(R.string.onboarding_stress_subtitle)
        }

        STEP_REMINDER -> {
            stringResource(R.string.onboarding_reminder_title) to stringResource(R.string.onboarding_reminder_subtitle)
        }

        else -> {
            stringResource(R.string.onboarding_voice_title) to stringResource(R.string.onboarding_voice_subtitle)
        }
    }

@Composable
private fun WelcomeStep() {
    val scheme = MaterialTheme.colorScheme
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(KalbukasMotion.LONG_MS, easing = KalbukasMotion.EmphasizedDecel))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        Surface(
            shape = CircleShape,
            color = scheme.surface,
            border = BorderStroke(2.dp, scheme.primary.copy(alpha = 0.32f)),
            modifier =
                Modifier
                    .size(116.dp)
                    .scale(0.86f + entrance.value * 0.14f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(100.dp),
                )
            }
        }
        TintedPill(
            text = stringResource(R.string.about_offline_badge),
            containerColor = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer,
        )
        Column(
            modifier = Modifier.fillMaxWidth().alpha(entrance.value),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FeatureRow(R.drawable.ic_tab_learn, stringResource(R.string.onboarding_welcome_feature_course))
            FeatureRow(R.drawable.ic_tab_review, stringResource(R.string.onboarding_welcome_feature_cases))
            FeatureRow(R.drawable.ic_check, stringResource(R.string.onboarding_welcome_feature_exam))
        }
    }
}

@Composable
private fun FeatureRow(
    iconRes: Int,
    text: String,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(38.dp).background(scheme.primaryContainer, CircleShape),
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DiacriticsStep(
    selected: AnswerStrictness,
    onSelect: (AnswerStrictness) -> Unit,
) {
    OptionCard(
        title = stringResource(R.string.onboarding_diacritics_soft_title),
        body = stringResource(R.string.onboarding_diacritics_soft_body),
        example = stringResource(R.string.onboarding_diacritics_soft_example),
        selected = selected == AnswerStrictness.SOFT,
        onClick = { onSelect(AnswerStrictness.SOFT) },
    )
    OptionCard(
        title = stringResource(R.string.onboarding_diacritics_strict_title),
        body = stringResource(R.string.onboarding_diacritics_strict_body),
        example = stringResource(R.string.onboarding_diacritics_strict_example),
        selected = selected == AnswerStrictness.STRICT,
        onClick = { onSelect(AnswerStrictness.STRICT) },
    )
}

@Composable
private fun StressStep(
    showStress: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_stress_preview_label),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
            Text(
                text =
                    stringResource(
                        if (showStress) {
                            R.string.onboarding_stress_preview_marked
                        } else {
                            R.string.onboarding_stress_preview_plain
                        },
                    ),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
    OptionCard(
        title = stringResource(R.string.onboarding_stress_off_title),
        body = stringResource(R.string.onboarding_stress_off_body),
        example = null,
        selected = !showStress,
        onClick = { onSelect(false) },
    )
    OptionCard(
        title = stringResource(R.string.onboarding_stress_on_title),
        body = stringResource(R.string.onboarding_stress_on_body),
        example = null,
        selected = showStress,
        onClick = { onSelect(true) },
    )
}

@Composable
private fun ReminderStep(
    enabled: Boolean,
    minuteOfDay: Int,
    onSelectEnabled: (Boolean) -> Unit,
    onSelectMinute: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    OptionCard(
        title = stringResource(R.string.onboarding_reminder_on_title),
        body = stringResource(R.string.onboarding_reminder_on_body),
        example = null,
        selected = enabled,
        onClick = { onSelectEnabled(true) },
    )
    AnimatedVisibility(
        visible = enabled,
        enter = expandVertically(KalbukasMotion.gentleSpring()) + fadeIn(tween(KalbukasMotion.SHORT_MS)),
        exit = shrinkVertically(KalbukasMotion.gentleSpring()) + fadeOut(tween(KalbukasMotion.FAST_MS)),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.onboarding_reminder_time_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    REMINDER_PRESETS.forEachIndexed { idx, minutes ->
                        SegmentedButton(
                            selected = minuteOfDay == minutes,
                            onClick = { onSelectMinute(minutes) },
                            shape = SegmentedButtonDefaults.itemShape(idx, REMINDER_PRESETS.size),
                        ) {
                            Text(formatReminderTime(minutes), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
    OptionCard(
        title = stringResource(R.string.onboarding_reminder_off_title),
        body = stringResource(R.string.onboarding_reminder_off_body),
        example = null,
        selected = !enabled,
        onClick = { onSelectEnabled(false) },
    )
}

@Composable
private fun VoiceSpeedStep(
    speed: Float,
    samplePlaying: Boolean,
    slowSamplePlaying: Boolean,
    onSpeedChange: (Float) -> Unit,
    onPlaySample: (slow: Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val formatted = String.format(Locale.ROOT, "%.2f", speed).replace('.', ',')

    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AudioButton(
                    onClick = { onPlaySample(false) },
                    playing = samplePlaying,
                    size = 56.dp,
                    contentDescription = stringResource(R.string.onboarding_voice_play),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.voice_sample_text),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_voice_speed_value, formatted),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SPEED_PRESETS.forEachIndexed { idx, preset ->
                    val active = kotlin.math.abs(speed - preset) < 0.025f
                    val label = String.format(Locale.ROOT, "%.2f×", preset).replace('.', ',')
                    SegmentedButton(
                        selected = active,
                        onClick = { onSpeedChange(preset) },
                        shape = SegmentedButtonDefaults.itemShape(idx, SPEED_PRESETS.size),
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            val steps = ((SPEED_RANGE.endInclusive - SPEED_RANGE.start) / SPEED_STEP).roundToInt() - 1
            val coerced = speed.coerceIn(SPEED_RANGE)
            val sliderState = rememberSliderState(value = coerced, steps = steps, trackRange = SPEED_RANGE)
            SideEffect {
                if (kotlin.math.abs(sliderState.value - coerced) > 0.001f) {
                    sliderState.value = coerced
                }
            }
            Slider(
                state = sliderState,
                onValueChange = { raw ->
                    val snapped = (raw / SPEED_STEP).roundToInt() * SPEED_STEP
                    sliderState.value = snapped
                    onSpeedChange(snapped)
                },
            )

            OutlinedButton(
                onClick = { onPlaySample(true) },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_volume_slow),
                    contentDescription = null,
                    tint = if (slowSamplePlaying) scheme.primary else scheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.onboarding_voice_speed_slow),
                    modifier = Modifier.padding(start = 8.dp),
                )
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
}

@Composable
private fun OptionCard(
    title: String,
    body: String,
    example: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (selected) scheme.primaryContainer else scheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics {
                    role = Role.RadioButton
                    this.selected = selected
                },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.86f) else scheme.onSurfaceVariant,
                )
                if (example != null) {
                    Text(
                        text = example,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(26.dp)
                        .background(
                            if (selected) scheme.primary else scheme.surfaceContainerHighest,
                            CircleShape,
                        ),
            ) {
                if (selected) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

private fun formatReminderTime(minuteOfDay: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60)

private const val STEP_WELCOME = 0
private const val STEP_DIACRITICS = 1
private const val STEP_STRESS = 2
private const val STEP_REMINDER = 3
private const val STEP_VOICE = 4
private const val TOTAL_STEPS = 5
private val REMINDER_PRESETS = listOf(9 * 60, 13 * 60, 19 * 60, 21 * 60)
private val SPEED_PRESETS = listOf(0.85f, 1.0f, 1.15f)
private val SPEED_RANGE = 0.6f..1.25f
private const val SPEED_STEP = 0.05f

@Preview(name = "Light Welcome", widthDp = 360, showBackground = true)
@Composable
private fun OnboardingLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        OnboardingContent(
            step = STEP_WELCOME,
            strictness = AnswerStrictness.SOFT,
            showStress = false,
            reminderEnabled = true,
            reminderMinute = 19 * 60,
            ttsSpeed = 1.0f,
            samplePlaying = false,
            slowSamplePlaying = false,
            onBack = {},
            onSelectStrictness = {},
            onSelectStress = {},
            onSelectReminderEnabled = {},
            onSelectReminderMinute = {},
            onSpeedChange = {},
            onPlaySample = {},
            onPrimaryClick = {},
        )
    }
}

@Preview(name = "Dark Voice", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
@Composable
private fun OnboardingDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        OnboardingContent(
            step = STEP_VOICE,
            strictness = AnswerStrictness.STRICT,
            showStress = true,
            reminderEnabled = true,
            reminderMinute = 19 * 60,
            ttsSpeed = 0.9f,
            samplePlaying = true,
            slowSamplePlaying = false,
            onBack = {},
            onSelectStrictness = {},
            onSelectStress = {},
            onSelectReminderEnabled = {},
            onSelectReminderMinute = {},
            onSpeedChange = {},
            onPlaySample = {},
            onPrimaryClick = {},
        )
    }
}
