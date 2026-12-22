package com.codesun.sungrab.core.engine

import com.codesun.sungrab.core.security.DiagnosticLogger
import com.codesun.sungrab.domain.model.EngineInfo
import com.codesun.sungrab.domain.model.UpdateChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class RemoteReleaseInfo(
    val versionTag: String,
    val publishedDate: String,
    val changelog: String,
    val htmlUrl: String,
    val hasChecksumsAsset: Boolean
)

/**
 * Checks official yt-dlp GitHub release metadata over HTTPS and caches version info locally.
 * Respects Play & Android security policies: never downloads or executes unverified binaries.
 */
class EngineUpdateManager(private val client: OkHttpClient) {

    suspend fun checkLatestRelease(
        installedVersion: String,
        channel: UpdateChannel
    ): Result<RemoteReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val repo = if (channel == UpdateChannel.NIGHTLY) {
                "yt-dlp/yt-dlp-nightly-builds"
            } else {
                "yt-dlp/yt-dlp"
            }
            val request = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SunGrab-Android/1.0 (CodeSun)")
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("GitHub Releases API returned HTTP ${resp.code}.")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val tag = json.optString("tag_name").ifBlank { error("Missing release version tag") }
                val published = json.optString("published_at").take(10).ifBlank { "Unknown" }
                val body = json.optString("body").ifBlank { "No release notes provided." }.take(1800)
                val htmlUrl = json.optString("html_url", "https://github.com/$repo/releases/latest")
                val assets = json.optJSONArray("assets")
                var hasSha256 = false
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val name = assets.optJSONObject(i)?.optString("name").orEmpty()
                        if (name.contains("SHA2-256", ignoreCase = true) || name.contains("sha256", ignoreCase = true)) {
                            hasSha256 = true
                            break
                        }
                    }
                }
                DiagnosticLogger.log("ENGINE", "Checked $repo latest: $tag (installed: $installedVersion)")
                RemoteReleaseInfo(
                    versionTag = tag,
                    publishedDate = published,
                    changelog = body,
                    htmlUrl = htmlUrl,
                    hasChecksumsAsset = hasSha256
                )
            }
        }
    }

    fun isNewerVersion(installed: String, candidate: String): Boolean {
        val cleanInst = installed.replace(Regex("[^0-9.]"), "")
        val cleanCand = candidate.replace(Regex("[^0-9.]"), "")
        if (cleanInst.isBlank() || cleanCand.isBlank()) return installed != candidate
        val instParts = cleanInst.split('.').map { it.toIntOrNull() ?: 0 }
        val candParts = cleanCand.split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(instParts.size, candParts.size)
        for (i in 0 until maxLen) {
            val a = instParts.getOrElse(i) { 0 }
            val b = candParts.getOrElse(i) { 0 }
            if (b > a) return true
            if (b < a) return false
        }
        return false
    }

    fun buildEngineInfo(
        installedVersion: String,
        latestVersion: String?,
        lastCheckedAt: Long,
        changelog: String,
        isChecking: Boolean,
        shaVerified: Boolean = false
    ): EngineInfo {
        val updateAvail = latestVersion != null && isNewerVersion(installedVersion, latestVersion)
        return EngineInfo(
            installedVersion = installedVersion,
            latestVersion = latestVersion,
            statusMessage = when {
                isChecking -> "Checking official yt-dlp releases…"
                updateAvail -> "Compatible update $latestVersion available"
                lastCheckedAt > 0L -> "Up to date · Verified local profile"
                else -> "Ready · Local On-Device Engine"
            },
            lastCheckedAt = lastCheckedAt.takeIf { it > 0L },
            updateAvailable = updateAvail,
            changelog = changelog.ifBlank { null },
            releaseUrl = "https://github.com/yt-dlp/yt-dlp/releases",
            sha256Verified = shaVerified,
            isChecking = isChecking
        )
    }
}
