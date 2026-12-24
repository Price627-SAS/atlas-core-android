package com.atlascore.android.core.system

import com.atlascore.android.core.model.UpdateChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("body") val body: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("prerelease") val prerelease: Boolean = false
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val latestVersion: String,
        val releaseName: String,
        val releaseUrl: String,
        val publishedAt: String,
        val notesPreview: String
    ) : UpdateCheckResult()

    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val releaseUrl: String
    ) : UpdateCheckResult()

    data class NoReleasesPublished(val repoUrl: String) : UpdateCheckResult()

    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Checks GitHub Releases for Price627-SAS/atlas-core-android on explicit user action.
 * Never downloads or installs APKs silently.
 */
object UpdateChecker {

    const val REPO_RELEASES_API =
        "https://api.github.com/repos/Price627-SAS/atlas-core-android/releases?per_page=30"
    const val REPO_RELEASES_PAGE =
        "https://github.com/Price627-SAS/atlas-core-android/releases"

    private val json = Json { ignoreUnknownKeys = true }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore("-").substringBefore("+")

    fun isNewerVersion(candidate: String, current: String): Boolean {
        val cParts = normalizeVersion(candidate).split(".").map { it.toIntOrNull() ?: 0 }
        val curParts = normalizeVersion(current).split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(cParts.size, curParts.size)
        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val cur = curParts.getOrElse(i) { 0 }
            if (c != cur) return c > cur
        }
        return false
    }

    fun isEligibleForChannel(tagName: String, name: String, prerelease: Boolean, channel: UpdateChannel): Boolean {
        val label = "$tagName $name".lowercase()
        val isPreview = prerelease || Regex("""(canary|alpha|alfa|beta|rc)""").containsMatchIn(label)
        return when (channel) {
            UpdateChannel.CANARY -> true
            UpdateChannel.ALFA -> Regex("""(alpha|alfa)""").containsMatchIn(label) || !isPreview
            UpdateChannel.BETA -> Regex("""beta""").containsMatchIn(label) || !isPreview
            UpdateChannel.ESTABLE -> !isPreview
        }
    }

    suspend fun checkLatestRelease(
        currentVersion: String,
        channel: UpdateChannel = UpdateChannel.ESTABLE
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(REPO_RELEASES_API)
            if (!url.protocol.equals("https", ignoreCase = true) ||
                !url.host.equals("api.github.com", ignoreCase = true)
            ) {
                return@withContext UpdateCheckResult.Error("Origen de actualización no permitido.")
            }
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "AtlasCore-Android/$currentVersion")
            }
            val code = conn.responseCode
            when (code) {
                200 -> {
                    val bodyText = conn.inputStream.bufferedReader().use { it.readText() }
                    val releases = json.decodeFromString<List<GitHubReleaseDto>>(bodyText)
                    val dto = releases.firstOrNull {
                        isEligibleForChannel(it.tagName, it.name, it.prerelease, channel)
                    }
                        ?: return@withContext UpdateCheckResult.NoReleasesPublished(REPO_RELEASES_PAGE)
                    val latest = normalizeVersion(dto.tagName.ifBlank { dto.name })
                    if (latest.isBlank()) {
                        return@withContext UpdateCheckResult.NoReleasesPublished(REPO_RELEASES_PAGE)
                    }
                    val safeUrl = if (dto.htmlUrl.startsWith("https://github.com/")) {
                        dto.htmlUrl
                    } else {
                        REPO_RELEASES_PAGE
                    }
                    if (isNewerVersion(latest, currentVersion)) {
                        UpdateCheckResult.UpdateAvailable(
                            latestVersion = latest,
                            releaseName = dto.name.ifBlank { "v$latest" },
                            releaseUrl = safeUrl,
                            publishedAt = dto.publishedAt,
                            notesPreview = dto.body.trim().take(280)
                        )
                    } else {
                        UpdateCheckResult.UpToDate(
                            currentVersion = normalizeVersion(currentVersion),
                            latestVersion = latest,
                            releaseUrl = safeUrl
                        )
                    }
                }
                404 -> UpdateCheckResult.NoReleasesPublished(REPO_RELEASES_PAGE)
                403, 429 -> UpdateCheckResult.Error("Límite temporal de API de GitHub alcanzado. Intenta más tarde.")
                else -> UpdateCheckResult.Error("No se pudo comprobar versión (HTTP $code).")
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("Sin conexión o error de red (${e.javaClass.simpleName}).")
        } finally {
            conn?.disconnect()
        }
    }
}
