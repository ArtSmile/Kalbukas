package app.kalbukas.platform.update

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import app.kalbukas.BuildConfig
import app.kalbukas.di.IoDispatcher
import app.kalbukas.di.SettingsPrefs
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.update.AppUpdateManager
import app.kalbukas.domain.update.ReleaseInfo
import app.kalbukas.domain.update.ReleaseUpdatePolicy
import app.kalbukas.domain.update.UpdateError
import app.kalbukas.domain.update.UpdateState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Checks GitHub Releases, downloads verified APKs into cacheDir/updates, and tracks banner dismissal. */
@Singleton
class AppUpdateManagerImpl(
    private val releaseClient: GitHubReleaseClient,
    private val httpClient: UpdateHttpClient,
    private val settingsRepo: SettingsRepository,
    private val prefs: DataStore<Preferences>,
    private val clock: Clock,
    private val io: CoroutineDispatcher,
    override val currentVersionName: String,
    private val updatesDir: File,
) : AppUpdateManager {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        releaseClient: GitHubReleaseClient,
        httpClient: UpdateHttpClient,
        settingsRepo: SettingsRepository,
        @SettingsPrefs prefs: DataStore<Preferences>,
        clock: Clock,
        @IoDispatcher io: CoroutineDispatcher,
    ) : this(
        releaseClient = releaseClient,
        httpClient = httpClient,
        settingsRepo = settingsRepo,
        prefs = prefs,
        clock = clock,
        io = io,
        currentVersionName = BuildConfig.VERSION_NAME,
        updatesDir = File(context.cacheDir, UPDATES_DIR_NAME),
    )

    private val mutex = Mutex()

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    override val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _dismissedTag = MutableStateFlow<String?>(null)
    override val dismissedTag: StateFlow<String?> = _dismissedTag.asStateFlow()

    override suspend fun checkForUpdates(manual: Boolean): UpdateState =
        mutex.withLock {
            val nowMs = clock.instant().toEpochMilli()
            if (!manual) {
                val settings = settingsRepo.settings.first()
                val lastCheckMs = prefs.data.first()[KEY_LAST_CHECK_MS] ?: 0L
                if (!ReleaseUpdatePolicy.shouldAutoCheck(settings.autoCheckUpdates, lastCheckMs, nowMs)) {
                    return@withLock _state.value
                }
            } else {
                _state.value = UpdateState.Checking
            }

            val nextState =
                try {
                    when (val result = releaseClient.fetchLatestRelease()) {
                        LatestReleaseResult.NoRelease -> {
                            saveLastCheckMs(nowMs)
                            cleanupUpdatesDir(keepFile = null)
                            if (manual) UpdateState.UpToDate(currentVersionName) else UpdateState.Idle
                        }

                        LatestReleaseResult.NoApkAsset -> {
                            saveLastCheckMs(nowMs)
                            if (manual) UpdateState.Error(UpdateError.NO_APK_ASSET) else UpdateState.Idle
                        }

                        is LatestReleaseResult.Found -> {
                            saveLastCheckMs(nowMs)
                            resolveFoundRelease(result.release, manual)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    logWarning("Update check failed (IO)", e)
                    if (manual) UpdateState.Error(UpdateError.NETWORK, e.message) else _state.value
                } catch (e: SerializationException) {
                    logWarning("Update check failed (JSON)", e)
                    if (manual) UpdateState.Error(UpdateError.NETWORK, e.message) else _state.value
                }

            _state.value = nextState
            nextState
        }

    override suspend fun downloadUpdate(release: ReleaseInfo): UpdateState =
        mutex.withLock {
            val targetFile = targetFileFor(release)
            val nextState =
                try {
                    withContext(io) {
                        if (!updatesDir.exists()) updatesDir.mkdirs()
                        cleanupUpdatesDir(keepFile = targetFile)
                    }

                    if (isCachedApkValid(targetFile, release)) {
                        return@withLock UpdateState.ReadyToInstall(release, targetFile.absolutePath).also {
                            _state.value = it
                        }
                    }

                    _state.value = UpdateState.Downloading(release, 0L, release.apkSizeBytes)
                    val downloaded =
                        httpClient.downloadFile(release.apkUrl, targetFile) { bytes, total ->
                            val resolvedTotal = if (total > 0L) total else release.apkSizeBytes
                            _state.value = UpdateState.Downloading(release, bytes, resolvedTotal)
                        }

                    val expectedHash = release.expectedSha256
                    if (expectedHash != null) {
                        val actualHash = withContext(io) { sha256Hex(downloaded) }
                        if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                            withContext(io) { downloaded.delete() }
                            UpdateState.Error(UpdateError.CHECKSUM_MISMATCH)
                        } else {
                            UpdateState.ReadyToInstall(release, downloaded.absolutePath)
                        }
                    } else {
                        UpdateState.ReadyToInstall(release, downloaded.absolutePath)
                    }
                } catch (e: CancellationException) {
                    withContext(io) { File(updatesDir, "${targetFile.name}.part").delete() }
                    throw e
                } catch (e: IOException) {
                    logWarning("Update download failed", e)
                    withContext(io) {
                        targetFile.delete()
                        File(updatesDir, "${targetFile.name}.part").delete()
                    }
                    val reason =
                        if (
                            e is HttpStatusException ||
                            e is UnknownHostException ||
                            e is SocketTimeoutException
                        ) {
                            UpdateError.NETWORK
                        } else {
                            UpdateError.IO
                        }
                    UpdateState.Error(reason, e.message)
                }

            _state.value = nextState
            nextState
        }

    override fun dismissBanner(tagName: String) {
        _dismissedTag.value = tagName
    }

    override fun resetError() {
        if (_state.value is UpdateState.Error) {
            _state.value = UpdateState.Idle
        }
    }

    private suspend fun resolveFoundRelease(
        release: ReleaseInfo,
        manual: Boolean,
    ): UpdateState {
        if (!ReleaseUpdatePolicy.isNewerVersion(currentVersionName, release.versionName)) {
            cleanupUpdatesDir(keepFile = null)
            return if (manual) UpdateState.UpToDate(currentVersionName) else UpdateState.Idle
        }
        val targetFile = targetFileFor(release)
        cleanupUpdatesDir(keepFile = targetFile)
        return if (isCachedApkValid(targetFile, release)) {
            UpdateState.ReadyToInstall(release, targetFile.absolutePath)
        } else {
            UpdateState.Available(release)
        }
    }

    private suspend fun isCachedApkValid(
        file: File,
        release: ReleaseInfo,
    ): Boolean =
        withContext(io) {
            if (!file.exists() || !file.isFile || file.length() <= 0L) return@withContext false
            val expectedHash = release.expectedSha256
            if (expectedHash != null) {
                val actualHash = runCatching { sha256Hex(file) }.getOrNull() ?: return@withContext false
                actualHash.equals(expectedHash, ignoreCase = true)
            } else {
                release.apkSizeBytes > 0L && file.length() == release.apkSizeBytes
            }
        }

    private suspend fun cleanupUpdatesDir(keepFile: File?) {
        withContext(io) {
            val files = updatesDir.listFiles() ?: return@withContext
            val keepPath = keepFile?.canonicalPath
            for (file in files) {
                val path = runCatching { file.canonicalPath }.getOrNull()
                if (keepPath == null || path != keepPath) {
                    file.delete()
                }
            }
        }
    }

    private suspend fun saveLastCheckMs(nowMs: Long) {
        prefs.edit { it[KEY_LAST_CHECK_MS] = nowMs }
    }

    private fun targetFileFor(release: ReleaseInfo): File {
        val safeTag =
            buildString(release.tagName.length) {
                for (ch in release.tagName) {
                    if (ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '.' || ch == '-' || ch == '_') {
                        append(ch)
                    } else {
                        append('_')
                    }
                }
            }.ifBlank { release.versionName }
        return File(updatesDir, "kalbukas-$safeTag.apk")
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(HASH_BUFFER_SIZE)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun logWarning(
        message: String,
        error: Throwable,
    ) {
        runCatching { Log.w(TAG, message, error) }
    }

    companion object {
        const val UPDATES_DIR_NAME = "updates"
        val KEY_LAST_CHECK_MS = longPreferencesKey("last_update_check_ms")
        private const val TAG = "KalbukasUpdater"
        private const val HASH_BUFFER_SIZE = 16 * 1024
    }
}
