package app.kalbukas.platform.update

import app.kalbukas.domain.update.AppVersion
import app.kalbukas.domain.update.ReleaseAssetCandidate
import app.kalbukas.domain.update.ReleaseInfo
import app.kalbukas.domain.update.ReleaseUpdatePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import java.io.IOException

sealed interface LatestReleaseResult {
    data object NoRelease : LatestReleaseResult

    data object NoApkAsset : LatestReleaseResult

    data class Found(val release: ReleaseInfo) : LatestReleaseResult
}

/** Fetches and validates the latest published GitHub Release for the configured repository. */
class GitHubReleaseClient(
    private val repo: String,
    private val httpClient: UpdateHttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchLatestRelease(): LatestReleaseResult {
        val url = "https://api.github.com/repos/$repo/releases/latest"
        val raw =
            try {
                httpClient.getText(url)
            } catch (e: HttpStatusException) {
                if (e.code == HTTP_NOT_FOUND) return LatestReleaseResult.NoRelease
                throw e
            }
        val dto = json.decodeFromString<GitHubReleaseDto>(raw)
        if (dto.draft || dto.prerelease) return LatestReleaseResult.NoRelease

        val parsedVersion = AppVersion.parse(dto.tagName) ?: return LatestReleaseResult.NoRelease
        val candidates =
            dto.assets.map { asset ->
                ReleaseAssetCandidate(
                    name = asset.name,
                    sizeBytes = asset.size,
                    downloadUrl = asset.browserDownloadUrl,
                )
            }
        val (apk, sha256Asset) = ReleaseUpdatePolicy.selectApkAsset(candidates) ?: return LatestReleaseResult.NoApkAsset
        if (!ReleaseUpdatePolicy.isTrustedDownloadUrl(apk.downloadUrl)) {
            throw IOException("Untrusted APK download URL")
        }

        val sidecarHash =
            sha256Asset
                ?.takeIf { ReleaseUpdatePolicy.isTrustedDownloadUrl(it.downloadUrl) }
                ?.let { asset ->
                    try {
                        val text = httpClient.getText(asset.downloadUrl)
                        ReleaseUpdatePolicy.parseSha256Checksum(text, apk.name)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: IOException) {
                        null
                    }
                }
        val bodyHash = dto.body?.let { ReleaseUpdatePolicy.parseSha256Checksum(it, apk.name) }

        return LatestReleaseResult.Found(
            ReleaseInfo(
                versionName = parsedVersion.toString(),
                version = parsedVersion,
                tagName = dto.tagName,
                releaseNotes = dto.body.orEmpty().trim(),
                apkUrl = apk.downloadUrl,
                apkFileName = apk.name,
                apkSizeBytes = apk.sizeBytes,
                sha256Url = sha256Asset?.downloadUrl,
                expectedSha256 = sidecarHash ?: bodyHash,
                htmlUrl = dto.htmlUrl.ifBlank { "https://github.com/$repo/releases/tag/${dto.tagName}" },
            ),
        )
    }

    private companion object {
        const val HTTP_NOT_FOUND = 404
    }
}
