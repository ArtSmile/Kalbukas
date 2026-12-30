package app.kalbukas.ui.about

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.BuildConfig
import app.kalbukas.R
import app.kalbukas.data.content.AssetSource
import app.kalbukas.di.IoDispatcher
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.update.AppUpdateManager
import app.kalbukas.domain.update.ReleaseInfo
import app.kalbukas.domain.update.UpdateState
import app.kalbukas.ui.components.BannerActionButton
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.StageCompactPill
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.rememberStageCollapseFraction
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.update.UpdateDetailsDialog
import app.kalbukas.ui.update.rememberApkInstallLauncher
import app.kalbukas.ui.update.updateErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.inject.Inject

data class AboutUiState(
    val attribution: String = "",
    val voiceLicense: String = "",
    val supertonicLicense: String = "",
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val updateState: UpdateState = UpdateState.Idle,
)

private data class AboutDocs(
    val attribution: String = "",
    val voiceLicense: String = "",
    val supertonicLicense: String = "",
)

/** Shows app info, OTA update check, and voice licences required by NewGenLTU Open RAIL-D (SPEC.md ADR-3). */
@HiltViewModel
class AboutViewModel
    @Inject
    constructor(
        assets: AssetSource,
        private val appUpdateManager: AppUpdateManager,
        @IoDispatcher io: CoroutineDispatcher,
    ) : ViewModel() {
        private val docs = MutableStateFlow(AboutDocs())
        private val resolvedVersion = appUpdateManager.currentVersionName.ifBlank { BuildConfig.VERSION_NAME }

        val state: StateFlow<AboutUiState> =
            combine(docs, appUpdateManager.state) { content, update ->
                AboutUiState(
                    attribution = content.attribution,
                    voiceLicense = content.voiceLicense,
                    supertonicLicense = content.supertonicLicense,
                    currentVersion = resolvedVersion,
                    updateState = update,
                )
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AboutUiState(currentVersion = resolvedVersion),
            )

        init {
            viewModelScope.launch {
                docs.value =
                    withContext(io) {
                        AboutDocs(
                            attribution = runCatching { assets.readText("licenses/ATTRIBUTION.md") }.getOrDefault(""),
                            voiceLicense = runCatching { assets.readText("licenses/LICENSE-VOICE") }.getOrDefault(""),
                            supertonicLicense =
                                runCatching { assets.readText("licenses/LICENSE-SUPERTONIC") }.getOrDefault(""),
                        )
                    }
            }
        }

        fun checkForUpdates() {
            viewModelScope.launch { appUpdateManager.checkForUpdates(manual = true) }
        }

        fun downloadUpdate(release: ReleaseInfo) {
            viewModelScope.launch { appUpdateManager.downloadUpdate(release) }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }

@Composable
fun AboutRoute(
    onBack: () -> Unit,
    viewModel: AboutViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = rememberKalbukasHaptics()
    val installErrorFmt = stringResource(R.string.update_err_install)
    var updateDialogOpen by remember { mutableStateOf(false) }
    var pendingManualOpen by remember { mutableStateOf(false) }
    var autoInstallAfterDownload by remember { mutableStateOf(false) }

    val installLauncher =
        rememberApkInstallLauncher { reason ->
            haptics.reject()
            scope.launch {
                snackbarHostState.showSnackbar(String.format(Locale.ROOT, installErrorFmt, reason))
            }
        }

    LaunchedEffect(state.updateState, pendingManualOpen, autoInstallAfterDownload) {
        val update = state.updateState
        if (pendingManualOpen && update !is UpdateState.Checking) {
            pendingManualOpen = false
            if (update is UpdateState.Available || update is UpdateState.ReadyToInstall) {
                updateDialogOpen = true
            }
        }
        if (autoInstallAfterDownload && update is UpdateState.ReadyToInstall) {
            autoInstallAfterDownload = false
            updateDialogOpen = false
            installLauncher(File(update.filePath))
        } else if (update is UpdateState.Error) {
            autoInstallAfterDownload = false
        }
    }

    AboutScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onCheckUpdates = {
            haptics.tap()
            when (val update = state.updateState) {
                is UpdateState.Available -> {
                    updateDialogOpen = true
                }

                is UpdateState.ReadyToInstall -> {
                    installLauncher(File(update.filePath))
                }

                is UpdateState.Checking, is UpdateState.Downloading -> {}

                UpdateState.Idle, is UpdateState.UpToDate, is UpdateState.Error -> {
                    pendingManualOpen = true
                    viewModel.checkForUpdates()
                }
            }
        },
    )

    if (
        updateDialogOpen &&
        (
            state.updateState is UpdateState.Available ||
                state.updateState is UpdateState.Downloading ||
                state.updateState is UpdateState.ReadyToInstall ||
                state.updateState is UpdateState.Error
        )
    ) {
        UpdateDetailsDialog(
            state = state.updateState,
            currentVersionName = state.currentVersion,
            onDownload = { release ->
                autoInstallAfterDownload = true
                viewModel.downloadUpdate(release)
            },
            onInstall = { file ->
                updateDialogOpen = false
                installLauncher(file)
            },
            onRetry = {
                pendingManualOpen = true
                viewModel.checkForUpdates()
            },
            onDismiss = { updateDialogOpen = false },
        )
    }
}

@Composable
fun AboutScreen(
    state: AboutUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onCheckUpdates: () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val scrollState = rememberScrollState()
    val collapseFraction by rememberStageCollapseFraction(scrollState)
    var headerHeight by remember { mutableStateOf(208.dp) }
    var licenseExpanded by rememberSaveable { mutableStateOf(true) }
    var supertonicExpanded by rememberSaveable { mutableStateOf(false) }

    val update = state.updateState
    val statusText =
        when (update) {
            is UpdateState.UpToDate -> {
                stringResource(R.string.settings_updates_up_to_date, update.currentVersion)
            }

            is UpdateState.Available -> {
                stringResource(R.string.settings_updates_available, update.release.versionName)
            }

            is UpdateState.Downloading -> {
                val p = update.progress
                if (p != null) {
                    stringResource(R.string.settings_updates_downloading, (p * 100f).toInt())
                } else {
                    stringResource(R.string.settings_updates_downloading_unknown)
                }
            }

            is UpdateState.ReadyToInstall -> {
                stringResource(R.string.settings_updates_ready, update.release.versionName)
            }

            is UpdateState.Error -> {
                updateErrorMessage(update.reason, update.detail)
            }

            UpdateState.Idle, UpdateState.Checking -> {
                null
            }
        }

    Scaffold(
        modifier = modifier,
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Spacer(Modifier.height((headerHeight - 12.dp).coerceAtLeast(0.dp)))

                KalbukasCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TintedPill(
                            text = stringResource(R.string.about_offline_badge),
                            containerColor = baltic.successContainer,
                            contentColor = baltic.onSuccessContainer,
                        )
                        Text(
                            stringResource(R.string.about_body),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                // Prominent AI-synthesized voice notice required by NewGenLTU Open RAIL-D 1.0 Attachment A c.
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = baltic.warningContainer,
                    border = BorderStroke(1.dp, baltic.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_volume),
                            contentDescription = null,
                            tint = baltic.warning,
                            modifier = Modifier.size(22.dp).padding(top = 2.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(R.string.about_ai_disclosure_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = baltic.onWarningContainer,
                            )
                            Text(
                                stringResource(R.string.about_ai_disclosure_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = baltic.onWarningContainer,
                            )
                        }
                    }
                }

                Heading(stringResource(R.string.about_attribution))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        state.attribution,
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Heading(stringResource(R.string.about_voice_license))
                OutlinedButton(
                    onClick = {
                        haptics.tap()
                        licenseExpanded = !licenseExpanded
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            if (licenseExpanded) {
                                R.string.about_license_toggle_hide
                            } else {
                                R.string.about_license_toggle_show
                            },
                        ),
                    )
                }
                AnimatedVisibility(
                    visible = licenseExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically(),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            state.voiceLicense,
                            Modifier.horizontalScroll(rememberScrollState()).padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                if (state.supertonicLicense.isNotBlank()) {
                    Heading(stringResource(R.string.about_supertonic_license))
                    OutlinedButton(
                        onClick = {
                            haptics.tap()
                            supertonicExpanded = !supertonicExpanded
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(
                                if (supertonicExpanded) {
                                    R.string.about_license_toggle_hide
                                } else {
                                    R.string.about_license_toggle_show
                                },
                            ),
                        )
                    }
                    AnimatedVisibility(
                        visible = supertonicExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically(),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = scheme.surface,
                            border = BorderStroke(1.dp, scheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                state.supertonicLicense,
                                Modifier.horizontalScroll(rememberScrollState()).padding(16.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp).navigationBarsPadding())
            }

            KalbukasStageHeader(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.about_version, state.currentVersion),
                collapseFraction = collapseFraction,
                onExpandedHeightMeasured = { if (it > headerHeight || collapseFraction == 0f) headerHeight = it },
                navigationIcon = {
                    StageIconButton(
                        iconRes = R.drawable.ic_back,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = {
                            haptics.tap()
                            onBack()
                        },
                    )
                },
                topTrailingCompact = {
                    StageCompactPill(text = "v${state.currentVersion}")
                },
                titleTrailing = {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                modifier = Modifier.size(42.dp),
                            )
                        }
                    }
                },
                expandedBody = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (statusText != null) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color =
                                    if (update is UpdateState.Available || update is UpdateState.ReadyToInstall) {
                                        baltic.bannerAccent
                                    } else {
                                        Color.White.copy(alpha = 0.88f)
                                    },
                            )
                        }
                        BannerActionButton(
                            onClick = onCheckUpdates,
                            enabled = update !is UpdateState.Checking && update !is UpdateState.Downloading,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            when (update) {
                                UpdateState.Checking -> {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = LocalContentColor.current,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.settings_updates_checking),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }

                                is UpdateState.ReadyToInstall -> {
                                    Icon(
                                        painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.settings_updates_install),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }

                                else -> {
                                    Icon(
                                        painterResource(R.drawable.ic_tab_review),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.settings_updates_check),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
    )
}

private val previewAbout =
    AboutUiState(
        attribution =
            "Ingutė (lt_LT-ingute-medium), Robertas & Claude, grown from Reginutė.\n" +
                "LIEPA corpus (CC BY 4.0).",
        voiceLicense =
            "NewGenLTU Open RAIL-D License 1.0\n" +
                "Full license text shipped in assets/licenses/LICENSE-VOICE.",
        supertonicLicense =
            "BigScience Open RAIL-M License\n" +
                "Full license text shipped in assets/licenses/LICENSE-SUPERTONIC.",
        currentVersion = "1.5.8",
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun AboutLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { AboutScreen(previewAbout, {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun AboutDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { AboutScreen(previewAbout, {}) }
}
