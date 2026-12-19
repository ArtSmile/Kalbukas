package app.kalbukas.domain.update

/** Pure policy rules for selecting, validating, and throttling GitHub Release updates. */
object ReleaseUpdatePolicy {
    const val AUTO_CHECK_INTERVAL_MS: Long = 24L * 60L * 60L * 1000L

    private val TRUSTED_HOSTS =
        setOf(
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "github-releases.githubusercontent.com",
        )

    fun isNewerVersion(
        currentVersionName: String,
        candidateVersionName: String,
    ): Boolean {
        val current = AppVersion.parse(currentVersionName) ?: return false
        val candidate = AppVersion.parse(candidateVersionName) ?: return false
        return candidate > current
    }

    fun shouldAutoCheck(
        autoCheckEnabled: Boolean,
        lastCheckedAtMs: Long,
        nowMs: Long,
        minIntervalMs: Long = AUTO_CHECK_INTERVAL_MS,
    ): Boolean {
        if (!autoCheckEnabled) return false
        if (lastCheckedAtMs <= 0L) return true
        if (nowMs < lastCheckedAtMs) return true
        return nowMs - lastCheckedAtMs >= minIntervalMs
    }

    /** Picks the best installable APK asset and an optional matching `.sha256` sidecar file. */
    fun selectApkAsset(
        assets: List<ReleaseAssetCandidate>,
    ): Pair<ReleaseAssetCandidate, ReleaseAssetCandidate?>? {
        val apkCandidates =
            assets.filter { asset ->
                val lower = asset.name.lowercase()
                lower.endsWith(".apk") && !lower.contains("androidtest")
            }
        if (apkCandidates.isEmpty()) return null

        val apk =
            apkCandidates
                .sortedWith(
                    compareByDescending<ReleaseAssetCandidate> { !it.name.lowercase().contains("debug") }
                        .thenByDescending { it.name.lowercase().contains("release") }
                        .thenBy { it.name.lowercase() },
                ).first()

        val exactSidecarName = "${apk.name}.sha256".lowercase()
        val sha256Asset =
            assets.firstOrNull { it.name.lowercase() == exactSidecarName }
                ?: assets.firstOrNull { it.name.lowercase().endsWith(".sha256") }
                ?: assets.firstOrNull { it.name.lowercase().contains("sha256sums") }

        return apk to sha256Asset
    }

    /** Extracts a lowercase 64-char SHA-256 hex digest from a sidecar file or release notes body. */
    fun parseSha256Checksum(
        content: String,
        expectedFileName: String? = null,
    ): String? {
        val normalizedTarget = expectedFileName?.substringAfterLast('/')?.substringAfterLast('\\')?.lowercase()
        val lines =
            content
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()
        if (lines.isEmpty()) return null

        var fallbackHash: String? = null
        var matchedHash: String? = null
        var namedEntries = 0

        for (line in lines) {
            if (line.length >= 6 && line.substring(0, 6).equals("sha256", ignoreCase = true)) {
                val afterPrefix = line.substring(6).trimStart()
                if (afterPrefix.startsWith(':')) {
                    val token = afterPrefix.substring(1).trim().takeWhile { !it.isWhitespace() }
                    val valid = normalizeSha256Hex(token)
                    if (valid != null) {
                        if (fallbackHash == null) fallbackHash = valid
                        continue
                    }
                }
            }

            val parts = splitOnAsciiWhitespace(line)
            if (parts.isEmpty()) continue
            val validHash = normalizeSha256Hex(parts[0]) ?: continue
            if (parts.size == 1) {
                if (fallbackHash == null) fallbackHash = validHash
            } else {
                namedEntries++
                val rawFile = parts[1].removePrefix("*")
                val baseName = rawFile.substringAfterLast('/').substringAfterLast('\\').lowercase()
                if (normalizedTarget != null && baseName == normalizedTarget) {
                    matchedHash = validHash
                    break
                }
                if (fallbackHash == null) fallbackHash = validHash
            }
        }

        return matchedHash ?: if (normalizedTarget == null || namedEntries <= 1) fallbackHash else null
    }

    /** Allows only HTTPS URLs without userinfo targeting GitHub's API and release asset hosts. */
    fun isTrustedDownloadUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val afterScheme = trimmed.substring(8)
        val authority =
            afterScheme
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
        if (authority.isEmpty() || authority.contains('@')) return false
        val host =
            if (authority.endsWith(":443")) {
                authority.removeSuffix(":443").lowercase()
            } else if (authority.contains(':')) {
                return false
            } else {
                authority.lowercase()
            }
        return host in TRUSTED_HOSTS
    }

    private fun normalizeSha256Hex(raw: String): String? {
        if (raw.length != 64) return null
        val ok = raw.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        return if (ok) raw.lowercase() else null
    }

    private fun splitOnAsciiWhitespace(value: String): List<String> {
        val result = ArrayList<String>(2)
        var start = -1
        for (i in value.indices) {
            val isWs = value[i] <= ' '
            if (!isWs && start == -1) {
                start = i
            } else if (isWs && start != -1) {
                result.add(value.substring(start, i))
                start = -1
            }
        }
        if (start != -1) result.add(value.substring(start))
        return result
    }
}
