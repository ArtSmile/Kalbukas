package app.kalbukas.domain.update

import kotlinx.coroutines.flow.StateFlow

/** Semantic version used to compare the installed app against a GitHub Release tag. */
data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        /** Parses `v1.2.3`, `1.2.3`, `1.2`, or `1.2.3-rc1` without regex flags unsupported on Android ICU4C. */
        fun parse(raw: String): AppVersion? {
            val cleaned =
                raw
                    .trim()
                    .removePrefix("v")
                    .removePrefix("V")
                    .substringBefore('-')
                    .substringBefore('+')
            if (cleaned.isEmpty()) return null
            val parts = cleaned.split('.')
            if (parts.size !in 2..3) return null
            val numbers =
                parts.map { part ->
                    if (part.isEmpty() || !part.all { it in '0'..'9' }) return null
                    part.toIntOrNull() ?: return null
                }
            return AppVersion(
                major = numbers[0],
                minor = numbers[1],
                patch = numbers.getOrElse(2) { 0 },
            )
        }
    }
}

/** Minimal representation of a downloadable asset attached to a release. */
data class ReleaseAssetCandidate(
    val name: String,
    val sizeBytes: Long,
    val downloadUrl: String,
)

/** Verified metadata about an available app update from GitHub Releases. */
data class ReleaseInfo(
    val versionName: String,
    val version: AppVersion,
    val tagName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val sha256Url: String?,
    val expectedSha256: String?,
    val htmlUrl: String,
)

enum class UpdateError {
    NETWORK,
    NO_APK_ASSET,
    CHECKSUM_MISMATCH,
    IO,
    INSTALL_FAILED,
}

sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    data class UpToDate(val currentVersion: String) : UpdateState

    data class Available(val release: ReleaseInfo) : UpdateState

    data class Downloading(
        val release: ReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateState {
        val progress: Float?
            get() =
                if (totalBytes > 0L) {
                    (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    null
                }
    }

    data class ReadyToInstall(
        val release: ReleaseInfo,
        val filePath: String,
    ) : UpdateState

    data class Error(
        val reason: UpdateError,
        val detail: String? = null,
    ) : UpdateState
}

/** Platform boundary for checking and downloading app updates from GitHub Releases. */
interface AppUpdateManager {
    val state: StateFlow<UpdateState>
    val dismissedTag: StateFlow<String?>
    val currentVersionName: String

    suspend fun checkForUpdates(manual: Boolean): UpdateState

    suspend fun downloadUpdate(release: ReleaseInfo): UpdateState

    fun dismissBanner(tagName: String)

    fun resetError()
}
