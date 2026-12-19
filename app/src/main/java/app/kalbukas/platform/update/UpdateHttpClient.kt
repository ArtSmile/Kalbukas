package app.kalbukas.platform.update

import app.kalbukas.domain.update.ReleaseUpdatePolicy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class HttpStatusException(
    val code: Int,
    message: String,
) : IOException(message)

interface UpdateHttpClient {
    suspend fun getText(url: String): String

    suspend fun downloadFile(
        url: String,
        destination: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File
}

/** Minimal HTTPS-only client with manual redirect validation against [ReleaseUpdatePolicy.isTrustedDownloadUrl]. */
class HttpUrlConnectionUpdateClient(
    private val userAgent: String,
    private val io: CoroutineDispatcher,
) : UpdateHttpClient {
    override suspend fun getText(url: String): String =
        withContext(io) {
            withTrustedConnection(url) { connection ->
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        }

    override suspend fun downloadFile(
        url: String,
        destination: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File =
        withContext(io) {
            val parent = destination.parentFile ?: error("Missing parent directory for ${destination.path}")
            if (!parent.exists() && !parent.mkdirs()) {
                throw IOException("Cannot create update directory: ${parent.path}")
            }
            val partFile = File(parent, "${destination.name}.part")
            if (partFile.exists()) partFile.delete()

            val coroutineCtx = currentCoroutineContext()
            try {
                withTrustedConnection(url) { connection ->
                    val totalBytes = connection.contentLengthLong
                    val buffer = ByteArray(BUFFER_SIZE)
                    var downloaded = 0L
                    var lastReportedBytes = 0L
                    var lastReportedMs = 0L

                    connection.inputStream.use { input ->
                        FileOutputStream(partFile).use { output ->
                            while (true) {
                                coroutineCtx.ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val nowMs = System.currentTimeMillis()
                                if (
                                    downloaded - lastReportedBytes >= PROGRESS_STEP_BYTES ||
                                    nowMs - lastReportedMs >= PROGRESS_STEP_MS
                                ) {
                                    onProgress(downloaded, totalBytes)
                                    lastReportedBytes = downloaded
                                    lastReportedMs = nowMs
                                }
                            }
                            output.flush()
                        }
                    }
                    onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
                }

                if (destination.exists()) destination.delete()
                if (!partFile.renameTo(destination)) {
                    partFile.copyTo(destination, overwrite = true)
                    partFile.delete()
                }
                destination
            } catch (e: Throwable) {
                partFile.delete()
                throw e
            }
        }

    private fun <T> withTrustedConnection(
        initialUrl: String,
        block: (HttpURLConnection) -> T,
    ): T {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS + 1) { hop ->
            if (!ReleaseUpdatePolicy.isTrustedDownloadUrl(currentUrl)) {
                throw IOException("Untrusted update URL rejected")
            }
            val parsedUrl = URL(currentUrl)
            val connection =
                (parsedUrl.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", userAgent)
                    if (parsedUrl.host.equals("api.github.com", ignoreCase = true)) {
                        setRequestProperty("Accept", "application/vnd.github+json")
                    }
                }
            val code =
                try {
                    connection.responseCode
                } catch (e: IOException) {
                    connection.disconnect()
                    throw e
                }
            if (code in REDIRECT_CODES) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw HttpStatusException(code, "Redirect without Location header")
                }
                if (hop >= MAX_REDIRECTS) {
                    throw IOException("Too many redirects while fetching update")
                }
                currentUrl = URL(parsedUrl, location).toString()
                return@repeat
            }
            if (code !in 200..299) {
                connection.disconnect()
                throw HttpStatusException(code, "HTTP $code while fetching update")
            }
            return try {
                block(connection)
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects while fetching update")
    }

    private companion object {
        const val MAX_REDIRECTS = 5
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER_SIZE = 16 * 1024
        const val PROGRESS_STEP_BYTES = 64L * 1024L
        const val PROGRESS_STEP_MS = 100L
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
