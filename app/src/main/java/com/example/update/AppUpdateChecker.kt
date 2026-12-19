package com.example.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val versionName: String,
    val releaseUrl: String,
    val notes: String,
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val latestVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Checks GitHub Releases (public repositories) for newer versions of RelaySMS.
 * Strictly pins API requests to api.github.com and validates returned URLs to https://github.com/.
 */
object AppUpdateChecker {

    private val SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    private const val MAX_RESPONSE_BYTES = 65_536
    private const val TIMEOUT_MS = 10_000

    fun normalizeRepoSlug(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trim('/')
            .removeSuffix(".git")
        val parts = trimmed.split('/')
        if (parts.size < 2) return null
        val slug = "${parts[0]}/${parts[1]}"
        return if (SLUG_REGEX.matches(slug)) slug else null
    }

    fun isSafeGitHubReleaseUrl(url: String): Boolean =
        url.startsWith("https://github.com/") && !url.contains('\n') && !url.contains('\r')

    fun isNewerVersion(currentVersion: String, candidateVersion: String): Boolean {
        val currentParts = parseNumericParts(currentVersion)
        val candidateParts = parseNumericParts(candidateVersion)
        val maxLen = maxOf(currentParts.size, candidateParts.size)
        for (i in 0 until maxLen) {
            val cur = currentParts.getOrElse(i) { 0 }
            val cand = candidateParts.getOrElse(i) { 0 }
            if (cand != cur) return cand > cur
        }
        return false
    }

    private fun parseNumericParts(version: String): List<Int> {
        val clean = version.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return clean.split('.')
            .mapNotNull { it.trim().toIntOrNull() }
            .ifEmpty { listOf(0) }
    }

    suspend fun checkForUpdate(
        repoInput: String,
        currentVersion: String,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val slug = normalizeRepoSlug(repoInput)
            ?: return@withContext UpdateCheckResult.Error(
                "Enter a valid GitHub repo like username/relaysms.",
            )

        var connection: HttpURLConnection? = null
        try {
            val endpoint = URL("https://api.github.com/repos/$slug/releases/latest")
            connection = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "RelaySMS-Android/$currentVersion")
            }

            val code = connection.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val body = readBounded(connection)
                    val json = JSONObject(body)
                    val tagName = json.optString("tag_name").trim()
                    val htmlUrl = json.optString("html_url").trim()
                    val notes = json.optString("body").trim().take(600)

                    if (tagName.isEmpty()) {
                        return@withContext UpdateCheckResult.Error("Latest release is missing a version tag.")
                    }

                    val safeUrl = if (isSafeGitHubReleaseUrl(htmlUrl)) {
                        htmlUrl
                    } else {
                        "https://github.com/$slug/releases/latest"
                    }

                    val cleanVersion = tagName.removePrefix("v").removePrefix("V")
                    if (isNewerVersion(currentVersion, cleanVersion)) {
                        UpdateCheckResult.UpdateAvailable(
                            ReleaseInfo(
                                versionName = cleanVersion,
                                releaseUrl = safeUrl,
                                notes = notes,
                            ),
                        )
                    } else {
                        UpdateCheckResult.UpToDate(latestVersion = cleanVersion)
                    }
                }

                HttpURLConnection.HTTP_NOT_FOUND -> UpdateCheckResult.Error(
                    "No public release found for $slug yet. Push a build or make the repo public.",
                )

                HttpURLConnection.HTTP_FORBIDDEN -> UpdateCheckResult.Error(
                    "GitHub rate limit reached. Try again in a few minutes.",
                )

                else -> UpdateCheckResult.Error("Update check failed (HTTP $code).")
            }
        } catch (_: java.net.UnknownHostException) {
            UpdateCheckResult.Error("No internet connection or GitHub is unreachable.")
        } catch (_: java.net.SocketTimeoutException) {
            UpdateCheckResult.Error("Timed out checking GitHub for updates.")
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message?.take(120) ?: "Could not check for updates.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBounded(connection: HttpURLConnection): String {
        connection.inputStream.use { stream ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val read = stream.read(buf)
                if (read == -1) break
                total += read
                if (total > MAX_RESPONSE_BYTES) {
                    break
                }
                out.write(buf, 0, read)
            }
            return out.toString("UTF-8")
        }
    }
}
