package app.kalbukas.platform.update

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.update.ReleaseUpdatePolicy
import app.kalbukas.domain.update.UpdateError
import app.kalbukas.domain.update.UpdateState
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class AppUpdateManagerTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `manual check treats 404 as up to date`() =
        runTest {
            val http =
                FakeHttpClient(
                    onGetText = { throw HttpStatusException(404, "Not Found") },
                )
            val manager = createManager(http, backgroundScope)

            val result = manager.checkForUpdates(manual = true)
            assertThat(result).isEqualTo(UpdateState.UpToDate("0.2.0"))
        }

    @Test
    fun `auto check runs on every launch, resets dismissal, respects opt-out, and stays idle when offline`() =
        runTest {
            var calls = 0
            val http =
                FakeHttpClient(
                    onGetText = {
                        calls++
                        throw IOException("offline")
                    },
                )
            val clock = MutableClock(Instant.parse("2026-12-20T10:00:00Z"))
            val prefsFile = tmp.newFile("prefs.preferences_pb").also { it.delete() }
            val prefs = PreferenceDataStoreFactory.create(scope = backgroundScope) { prefsFile }
            val manager = createManager(http, backgroundScope, prefs = prefs, clock = clock)

            // First auto-check fails silently and stays Idle.
            assertThat(manager.checkForUpdates(manual = false)).isEqualTo(UpdateState.Idle)
            assertThat(calls).isEqualTo(1)

            // Dismissing a tag in a previous session gets cleared on the next launch auto-check.
            manager.dismissBanner("v0.3.0")
            assertThat(manager.dismissedTag.value).isEqualTo("v0.3.0")

            http.onGetText = {
                calls++
                throw HttpStatusException(404, "Not Found")
            }
            assertThat(manager.checkForUpdates(manual = false)).isEqualTo(UpdateState.Idle)
            assertThat(manager.dismissedTag.value).isNull()
            assertThat(calls).isEqualTo(2)

            // Immediate subsequent launch check still runs (no 24h cooldown).
            assertThat(manager.checkForUpdates(manual = false)).isEqualTo(UpdateState.Idle)
            assertThat(calls).isEqualTo(3)

            // Disabled auto-check skips network call.
            val disabledManager =
                AppUpdateManagerImpl(
                    releaseClient = GitHubReleaseClient("ArtSmile/Kalbukas", http),
                    httpClient = http,
                    settingsRepo = FakeSettings(UserSettings(autoCheckUpdates = false)),
                    prefs = prefs,
                    clock = clock,
                    io = Dispatchers.Unconfined,
                    currentVersionName = "0.2.0",
                    updatesDir = tmp.newFolder("u_disabled_${System.nanoTime()}"),
                )
            assertThat(disabledManager.checkForUpdates(manual = false)).isEqualTo(UpdateState.Idle)
            assertThat(calls).isEqualTo(3)
        }

    @Test
    fun `download verifies sha256, reuses valid cached apk, and deletes mismatched file`() =
        runTest {
            val payload = "kalbukas-apk-bytes".toByteArray()
            val goodHash = sha256(payload)
            val releaseJson = releaseJson(tag = "v0.3.0", size = payload.size.toLong())

            val http =
                FakeHttpClient(
                    onGetText = { url ->
                        if (url.endsWith(".sha256")) "$goodHash  kalbukas-v0.3.0.apk" else releaseJson
                    },
                    onDownload = { _, dest, progress ->
                        dest.writeBytes(payload)
                        progress(payload.size.toLong(), payload.size.toLong())
                        dest
                    },
                )
            val updatesDir = tmp.newFolder("updates")
            val manager = createManager(http, backgroundScope, updatesDir = updatesDir)

            val check = manager.checkForUpdates(manual = true)
            assertThat(check).isInstanceOf(UpdateState.Available::class.java)
            val release = (check as UpdateState.Available).release
            assertThat(release.expectedSha256).isEqualTo(goodHash)

            val downloaded = manager.downloadUpdate(release)
            assertThat(downloaded).isInstanceOf(UpdateState.ReadyToInstall::class.java)
            assertThat(http.downloadCount).isEqualTo(1)

            // Subsequent check reuses the already verified cached APK.
            val recheck = manager.checkForUpdates(manual = true)
            assertThat(recheck).isInstanceOf(UpdateState.ReadyToInstall::class.java)

            // Subsequent download also reuses the valid cached APK.
            val redownload = manager.downloadUpdate(release)
            assertThat(redownload).isInstanceOf(UpdateState.ReadyToInstall::class.java)
            assertThat(http.downloadCount).isEqualTo(1)

            // Corrupted download with mismatching checksum fails and deletes the file.
            File((downloaded as UpdateState.ReadyToInstall).filePath).delete()
            http.onDownload = { _, dest, progress ->
                val bad = "corrupted".toByteArray()
                dest.writeBytes(bad)
                progress(bad.size.toLong(), bad.size.toLong())
                dest
            }
            val badResult = manager.downloadUpdate(release)
            assertThat(badResult).isEqualTo(UpdateState.Error(UpdateError.CHECKSUM_MISMATCH))
            assertThat(updatesDir.listFiles().orEmpty()).isEmpty()
        }

    private fun createManager(
        http: FakeHttpClient,
        scope: kotlinx.coroutines.CoroutineScope,
        prefs: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> =
            PreferenceDataStoreFactory.create(scope = scope) {
                tmp.newFile("p_${System.nanoTime()}.preferences_pb").also { it.delete() }
            },
        clock: Clock = MutableClock(Instant.parse("2026-12-20T10:00:00Z")),
        updatesDir: File = tmp.newFolder("u_${System.nanoTime()}"),
    ): AppUpdateManagerImpl =
        AppUpdateManagerImpl(
            releaseClient = GitHubReleaseClient("ArtSmile/Kalbukas", http),
            httpClient = http,
            settingsRepo = FakeSettings(UserSettings(autoCheckUpdates = true)),
            prefs = prefs,
            clock = clock,
            io = Dispatchers.Unconfined,
            currentVersionName = "0.2.0",
            updatesDir = updatesDir,
        )

    private fun releaseJson(
        tag: String,
        size: Long,
    ): String =
        """
        {
          "tag_name": "$tag",
          "name": "Kalbukas $tag",
          "body": "Bug fixes",
          "draft": false,
          "prerelease": false,
          "html_url": "https://github.com/ArtSmile/Kalbukas/releases/tag/$tag",
          "assets": [
            {
              "name": "kalbukas-$tag.apk",
              "size": $size,
              "browser_download_url": "https://github.com/ArtSmile/Kalbukas/releases/download/$tag/kalbukas-$tag.apk"
            },
            {
              "name": "kalbukas-$tag.apk.sha256",
              "size": 86,
              "browser_download_url": "https://github.com/ArtSmile/Kalbukas/releases/download/$tag/kalbukas-$tag.apk.sha256"
            }
          ]
        }
        """.trimIndent()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    private class FakeHttpClient(
        var onGetText: suspend (String) -> String,
        var onDownload: suspend (String, File, (Long, Long) -> Unit) -> File = { _, dest, _ -> dest },
    ) : UpdateHttpClient {
        var downloadCount: Int = 0

        override suspend fun getText(url: String): String = onGetText(url)

        override suspend fun downloadFile(
            url: String,
            destination: File,
            onProgress: (Long, Long) -> Unit,
        ): File {
            downloadCount++
            return onDownload(url, destination, onProgress)
        }
    }

    private class FakeSettings(initial: UserSettings) : SettingsRepository {
        private val flow = MutableStateFlow(initial)
        override val settings = flow

        override suspend fun update(transform: (UserSettings) -> UserSettings) {
            flow.value = transform(flow.value)
        }
    }

    private class MutableClock(var instant: Instant) : Clock() {
        override fun getZone() = ZoneOffset.UTC

        override fun withZone(zone: java.time.ZoneId?) = this

        override fun instant() = instant
    }
}
