package app.kalbukas.domain.update

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ReleaseUpdatePolicyTest {
    @Test
    fun `parses semver variants and compares numerically`() {
        assertThat(AppVersion.parse("v0.2.0")).isEqualTo(AppVersion(0, 2, 0))
        assertThat(AppVersion.parse("V1.10.3")).isEqualTo(AppVersion(1, 10, 3))
        assertThat(AppVersion.parse("2.4")).isEqualTo(AppVersion(2, 4, 0))
        assertThat(AppVersion.parse("1.2.3-beta.1+45")).isEqualTo(AppVersion(1, 2, 3))
        assertThat(AppVersion.parse("invalid")).isNull()
        assertThat(AppVersion.parse("v1.2.3.4")).isNull()
        assertThat(AppVersion.parse("v1.-2.0")).isNull()

        assertThat(ReleaseUpdatePolicy.isNewerVersion("0.2.0", "v0.2.1")).isTrue()
        assertThat(ReleaseUpdatePolicy.isNewerVersion("0.2.0", "v0.10.0")).isTrue()
        assertThat(ReleaseUpdatePolicy.isNewerVersion("0.2.0", "v0.2.0")).isFalse()
        assertThat(ReleaseUpdatePolicy.isNewerVersion("0.3.0", "v0.2.9")).isFalse()
        assertThat(ReleaseUpdatePolicy.isNewerVersion("0.2.0", "bad")).isFalse()
    }

    @Test
    fun `shouldAutoCheck honors opt-out, cooldown, and clock rollback`() {
        val t0 = 1_000_000_000L
        assertThat(ReleaseUpdatePolicy.shouldAutoCheck(false, 0L, t0)).isFalse()
        assertThat(ReleaseUpdatePolicy.shouldAutoCheck(true, 0L, t0)).isTrue()
        assertThat(ReleaseUpdatePolicy.shouldAutoCheck(true, t0, t0 + ReleaseUpdatePolicy.AUTO_CHECK_INTERVAL_MS - 1))
            .isFalse()
        assertThat(ReleaseUpdatePolicy.shouldAutoCheck(true, t0, t0 + ReleaseUpdatePolicy.AUTO_CHECK_INTERVAL_MS))
            .isTrue()
        assertThat(ReleaseUpdatePolicy.shouldAutoCheck(true, t0, t0 - 1_000L)).isTrue()
    }

    @Test
    fun `selectApkAsset prefers release apk and pairs exact sha256 sidecar`() {
        val assets =
            listOf(
                ReleaseAssetCandidate("app-debug.apk", 10L, "https://github.com/a/app-debug.apk"),
                ReleaseAssetCandidate("app-androidTest.apk", 11L, "https://github.com/a/app-androidTest.apk"),
                ReleaseAssetCandidate("kalbukas-v0.3.0.apk", 20L, "https://github.com/a/kalbukas-v0.3.0.apk"),
                ReleaseAssetCandidate(
                    "kalbukas-v0.3.0.apk.sha256",
                    64L,
                    "https://github.com/a/kalbukas-v0.3.0.apk.sha256",
                ),
            )
        val selected = ReleaseUpdatePolicy.selectApkAsset(assets)
        assertThat(selected).isNotNull()
        assertThat(selected?.first?.name).isEqualTo("kalbukas-v0.3.0.apk")
        assertThat(selected?.second?.name).isEqualTo("kalbukas-v0.3.0.apk.sha256")
        assertThat(
            ReleaseUpdatePolicy.selectApkAsset(
                listOf(ReleaseAssetCandidate("notes.txt", 1L, "https://github.com/a/notes.txt")),
            ),
        ).isNull()
    }

    @Test
    fun `parseSha256Checksum supports bare hash, sha256sum, and release notes`() {
        val h1 = "A".repeat(64)
        val h2 = "b".repeat(64)
        assertThat(ReleaseUpdatePolicy.parseSha256Checksum(h1)).isEqualTo(h1.lowercase())
        assertThat(
            ReleaseUpdatePolicy.parseSha256Checksum(
                "$h1  other.apk\n$h2 *kalbukas-v0.3.0.apk\n",
                expectedFileName = "kalbukas-v0.3.0.apk",
            ),
        ).isEqualTo(h2)
        assertThat(
            ReleaseUpdatePolicy.parseSha256Checksum(
                "$h1  other.apk\n$h2  another.apk\n",
                expectedFileName = "kalbukas-v0.3.0.apk",
            ),
        ).isNull()
        assertThat(
            ReleaseUpdatePolicy.parseSha256Checksum("Changes:\nSHA256: $h1\nEnjoy!"),
        ).isEqualTo(h1.lowercase())
        assertThat(ReleaseUpdatePolicy.parseSha256Checksum("not-a-hash")).isNull()
    }

    @Test
    fun `isTrustedDownloadUrl allows only credential-free GitHub https hosts`() {
        assertThat(ReleaseUpdatePolicy.isTrustedDownloadUrl("https://api.github.com/repos/ArtSmile/Kalbukas")).isTrue()
        assertThat(
            ReleaseUpdatePolicy.isTrustedDownloadUrl(
                "https://github.com/ArtSmile/Kalbukas/releases/download/v0.3.0/app.apk",
            ),
        ).isTrue()
        assertThat(
            ReleaseUpdatePolicy.isTrustedDownloadUrl(
                "https://objects.githubusercontent.com:443/github-production-release-asset-123/app.apk",
            ),
        ).isTrue()
        assertThat(
            ReleaseUpdatePolicy.isTrustedDownloadUrl("http://github.com/ArtSmile/Kalbukas/app.apk"),
        ).isFalse()
        assertThat(
            ReleaseUpdatePolicy.isTrustedDownloadUrl("https://evil.example.com/app.apk"),
        ).isFalse()
        assertThat(
            ReleaseUpdatePolicy.isTrustedDownloadUrl("https://github.com@evil.example.com/app.apk"),
        ).isFalse()
        assertThat(
            ReleaseUpdatePolicy.isTrustedDownloadUrl("https://github.com:8443/app.apk"),
        ).isFalse()
    }
}
