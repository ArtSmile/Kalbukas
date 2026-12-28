package app.kalbukas.ui.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.kalbukas.BuildConfig
import app.kalbukas.R
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.update.AppVersion
import app.kalbukas.domain.update.ReleaseInfo
import app.kalbukas.domain.update.UpdateError
import app.kalbukas.domain.update.UpdateState
import app.kalbukas.platform.update.ApkInstaller
import app.kalbukas.ui.theme.KalbukasTheme
import java.io.File
import java.util.Locale

/**
 * Returns a callback that hands [File] to Android's package installer, prompting once for the
 * "Install unknown apps" permission when required.
 */
@Composable
fun rememberApkInstallLauncher(onInstallError: (String) -> Unit): (File) -> Unit {
    val context = LocalContext.current
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var showPermissionDialog by remember { mutableStateOf(false) }

    val settingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val file = pendingFile
            if (file != null && ApkInstaller.canRequestPackageInstalls(context)) {
                pendingFile = null
                ApkInstaller.installApk(context, file).onFailure {
                    onInstallError(it.message ?: it::class.java.simpleName)
                }
            }
        }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text(stringResource(R.string.update_perm_title)) },
            text = { Text(stringResource(R.string.update_perm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPermissionDialog = false
                        runCatching {
                            settingsLauncher.launch(ApkInstaller.unknownSourcesIntent(context))
                        }.onFailure {
                            onInstallError(it.message ?: it::class.java.simpleName)
                        }
                    },
                ) { Text(stringResource(R.string.update_perm_open_settings)) }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text(stringResource(R.string.update_perm_cancel))
                }
            },
        )
    }

    return remember(context, settingsLauncher, onInstallError) {
        { file: File ->
            if (!ApkInstaller.canRequestPackageInstalls(context)) {
                pendingFile = file
                showPermissionDialog = true
            } else {
                ApkInstaller.installApk(context, file).onFailure {
                    onInstallError(it.message ?: it::class.java.simpleName)
                }
            }
        }
    }
}

/** Compact banner shown above top-level tabs when a newer GitHub Release is available or downloaded. */
@Composable
fun UpdateAvailableBanner(
    state: UpdateState,
    onActionClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label =
        when (state) {
            is UpdateState.Available -> {
                stringResource(R.string.update_banner_title, state.release.versionName)
            }

            is UpdateState.Downloading -> {
                val p = state.progress
                if (p != null) {
                    stringResource(R.string.settings_updates_downloading, (p * 100f).toInt())
                } else {
                    stringResource(R.string.settings_updates_downloading_unknown)
                }
            }

            is UpdateState.ReadyToInstall -> {
                stringResource(R.string.update_banner_ready, state.release.versionName)
            }

            else -> {
                return
            }
        }
    val actionLabel =
        if (state is UpdateState.ReadyToInstall) {
            stringResource(R.string.settings_updates_install)
        } else {
            stringResource(R.string.update_banner_action)
        }

    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onActionClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(actionLabel)
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.update_banner_dismiss),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            if (state is UpdateState.Downloading) {
                val progress = state.progress
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().padding(end = 10.dp, bottom = 4.dp),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(end = 10.dp, bottom = 4.dp),
                    )
                }
            }
        }
    }
}

/** Modal dialog with release notes, APK size, download progress, and install action. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateDetailsDialog(
    state: UpdateState,
    onDownload: (ReleaseInfo) -> Unit,
    onInstall: (File) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    currentVersionName: String = BuildConfig.VERSION_NAME,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    val release =
        when (state) {
            is UpdateState.Available -> state.release
            is UpdateState.Downloading -> state.release
            is UpdateState.ReadyToInstall -> state.release
            else -> null
        }
    val title =
        if (release != null) {
            stringResource(R.string.update_dialog_title, release.versionName)
        } else {
            stringResource(R.string.settings_section_updates)
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = MaterialTheme.shapes.large,
        icon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp).background(tokens.unitBanner, CircleShape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up),
                    contentDescription = null,
                    tint = tokens.onUnitBanner,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (release != null) {
                    Text(
                        text = stringResource(R.string.update_dialog_subtitle, currentVersionName),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (release.apkSizeBytes > 0L || release.expectedSha256 != null) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (release.apkSizeBytes > 0L) {
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.grayCardBg,
                                    border = BorderStroke(1.dp, scheme.outlineVariant),
                                ) {
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.settings_updates_size,
                                                formatMegabytes(release.apkSizeBytes),
                                            ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            if (release.expectedSha256 != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.successContainer,
                                    border = BorderStroke(1.dp, tokens.success.copy(alpha = 0.35f)),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_updates_checksum_ok),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.onSuccessContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.update_dialog_whats_new),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface,
                            )
                            Text(
                                text =
                                    release.releaseNotes.ifBlank {
                                        stringResource(
                                            R.string.settings_updates_no_notes,
                                        )
                                    },
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                when (state) {
                    is UpdateState.Downloading -> {
                        val p = state.progress
                        Text(
                            if (p != null) {
                                stringResource(R.string.settings_updates_downloading, (p * 100f).toInt())
                            } else {
                                stringResource(R.string.settings_updates_downloading_unknown)
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (p != null) {
                            LinearProgressIndicator(
                                progress = { p },
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                            )
                        } else {
                            LinearProgressIndicator(
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                            )
                        }
                    }

                    is UpdateState.ReadyToInstall -> {
                        Text(
                            stringResource(R.string.settings_updates_ready, state.release.versionName),
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.success,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is UpdateState.Error -> {
                        Text(
                            updateErrorMessage(state.reason, state.detail),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.error,
                        )
                    }

                    else -> {}
                }
            }
        },
        confirmButton = {
            when (state) {
                is UpdateState.Available -> {
                    Button(
                        onClick = { onDownload(state.release) },
                        shape = CircleShape,
                    ) {
                        Text(stringResource(R.string.settings_updates_download))
                    }
                }

                is UpdateState.ReadyToInstall -> {
                    Button(
                        onClick = { onInstall(File(state.filePath)) },
                        shape = CircleShape,
                    ) {
                        Text(stringResource(R.string.settings_updates_install))
                    }
                }

                is UpdateState.Error -> {
                    Button(
                        onClick = onRetry,
                        shape = CircleShape,
                    ) {
                        Text(stringResource(R.string.settings_updates_retry))
                    }
                }

                else -> {}
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_updates_later))
            }
        },
    )
}

@Composable
fun updateErrorMessage(
    error: UpdateError,
    detail: String?,
): String =
    when (error) {
        UpdateError.NETWORK -> stringResource(R.string.update_err_network)
        UpdateError.NO_APK_ASSET -> stringResource(R.string.update_err_no_apk)
        UpdateError.CHECKSUM_MISMATCH -> stringResource(R.string.update_err_checksum)
        UpdateError.IO -> stringResource(R.string.update_err_io)
        UpdateError.INSTALL_FAILED -> stringResource(R.string.update_err_install, detail.orEmpty())
    }

fun formatMegabytes(bytes: Long): String =
    String.format(Locale.forLanguageTag("ru"), "%.1f", bytes / (1024.0 * 1024.0))

private val previewRelease =
    ReleaseInfo(
        versionName = "0.3.0",
        version = AppVersion(0, 3, 0),
        tagName = "v0.3.0",
        releaseNotes = "• Новые диалоги уровня A2+\n• Улучшено произношение чисел",
        apkUrl = "https://github.com/ArtSmile/Kalbukas/releases/download/v0.3.0/kalbukas-v0.3.0.apk",
        apkFileName = "kalbukas-v0.3.0.apk",
        apkSizeBytes = 24L * 1024L * 1024L,
        sha256Url = null,
        expectedSha256 = "0".repeat(64),
        htmlUrl = "https://github.com/ArtSmile/Kalbukas/releases/tag/v0.3.0",
    )

@Preview(name = "Banner Light")
@Composable
private fun UpdateBannerLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        UpdateAvailableBanner(
            state = UpdateState.Available(previewRelease),
            onActionClick = {},
            onDismiss = {},
        )
    }
}

@Preview(name = "Banner Dark")
@Composable
private fun UpdateBannerDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        UpdateAvailableBanner(
            state = UpdateState.Downloading(previewRelease, 12L * 1024L * 1024L, 24L * 1024L * 1024L),
            onActionClick = {},
            onDismiss = {},
        )
    }
}
