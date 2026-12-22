package com.codesun.sungrab.core.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.codesun.sungrab.core.security.DiagnosticLogger
import com.codesun.sungrab.domain.model.AppUpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class GitHubApkAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

data class AppReleaseResult(
    val tagName: String,
    val releaseTitle: String,
    val publishedDate: String,
    val changelog: String,
    val htmlUrl: String,
    val apkAsset: GitHubApkAsset?
)

/**
 * Checks GitHub Releases for newer SunGrab APK builds, downloads the selected APK into
 * app cache with live byte progress, and launches Android's in-place package installer via
 * FileProvider so users can upgrade without uninstalling the previous version (assuming the
 * release APK is signed with the same keystore and uses a higher versionCode).
 */
class AppUpdateManager(
    private val context: Context?,
    private val client: OkHttpClient
) {

    suspend fun checkLatestRelease(
        repoSlug: String,
        currentVersion: String
    ): Result<AppReleaseResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanRepo = sanitizeRepoSlug(repoSlug)
                ?: error("Enter a valid GitHub repository (owner/repo).")

            val req = Request.Builder()
                .url("https://api.github.com/repos/$cleanRepo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SunGrab-Android/$currentVersion (CodeSun)")
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    error("No published GitHub release found for $cleanRepo.")
                }
                if (!resp.isSuccessful) {
                    error("GitHub API returned HTTP ${resp.code}.")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val tag = json.optString("tag_name").ifBlank { error("Missing release tag.") }
                val title = json.optString("name").ifBlank { "SunGrab $tag" }
                val published = json.optString("published_at").take(10).ifBlank { "Unknown" }
                val body = json.optString("body").ifBlank { "Bug fixes and improvements." }.take(2400)
                val htmlUrl = json.optString("html_url", "https://github.com/$cleanRepo/releases/latest")
                val apkAsset = pickBestApkAsset(json.optJSONArray("assets"))

                DiagnosticLogger.log("APP_UPDATE", "Checked $cleanRepo latest=$tag current=$currentVersion asset=${apkAsset?.name}")
                AppReleaseResult(
                    tagName = tag,
                    releaseTitle = title,
                    publishedDate = published,
                    changelog = body,
                    htmlUrl = htmlUrl,
                    apkAsset = apkAsset
                )
            }
        }
    }

    suspend fun downloadUpdateApk(
        info: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long, progress: Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = context ?: error("Android context unavailable.")
            val url = info.apkDownloadUrl ?: error("No APK download link available for this release.")
            if (!url.startsWith("https://", ignoreCase = true)) {
                error("Refusing to download APK over insecure connection.")
            }

            val updatesDir = File(ctx.cacheDir, "updates").apply { mkdirs() }
            // Remove stale APKs to keep cache lean
            updatesDir.listFiles()?.forEach { f ->
                if (f.name.endsWith(".apk") || f.name.endsWith(".part")) {
                    f.delete()
                }
            }
            val safeName = (info.apkAssetName ?: "sungrab-update.apk")
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
            val partFile = File(updatesDir, "$safeName.part")
            val finalFile = File(updatesDir, safeName)

            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "SunGrab-Android/${info.currentVersion} (CodeSun)")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("APK download failed (HTTP ${resp.code}).")
                }
                val body = resp.body ?: error("Empty APK response body.")
                val total = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                var downloaded = 0L
                var lastEmit = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 180L) {
                                val pct = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.99f) else 0f
                                onProgress(downloaded, total, pct)
                                lastEmit = now
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(downloaded, total.coerceAtLeast(downloaded), 1f)
            }

            if (partFile.length() < 100_000L) {
                partFile.delete()
                error("Downloaded file looks incomplete or corrupted.")
            }
            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            DiagnosticLogger.log("APP_UPDATE", "Downloaded update APK: ${finalFile.name} (${finalFile.length()} B)")
            finalFile
        }
    }

    /**
     * Checks whether this app can prompt Android's package installer on API 26+.
     */
    fun canInstallPackages(): Boolean {
        val ctx = context ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(): Boolean {
        val ctx = context ?: return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${ctx.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Launches Android's native in-place APK installer using FileProvider.
     */
    fun launchInPlaceInstaller(apkFile: File): Result<Unit> = runCatching {
        val ctx = context ?: error("Android context unavailable.")
        require(apkFile.exists()) { "Downloaded APK file not found." }

        val uri = FileProvider.getUriForFile(
            ctx,
            "${ctx.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    companion object {
        fun sanitizeRepoSlug(raw: String): String? {
            val trimmed = raw.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .removePrefix("github.com/")
                .trim('/')
                .removeSuffix(".git")
            val parts = trimmed.split('/')
            if (parts.size != 2) return null
            val owner = parts[0]
            val repo = parts[1]
            val validPattern = Regex("^[A-Za-z0-9._-]+$")
            if (!validPattern.matches(owner) || !validPattern.matches(repo)) return null
            return "$owner/$repo"
        }

        fun isNewerRelease(installedVersion: String, remoteTag: String): Boolean {
            val cleanInst = installedVersion.trim().removePrefix("v").removePrefix("V")
                .substringBefore('-').substringBefore('+')
            val cleanRem = remoteTag.trim().removePrefix("v").removePrefix("V")
                .substringBefore('-').substringBefore('+')
            val instParts = cleanInst.split('.').map { it.toIntOrNull() }
            val remParts = cleanRem.split('.').map { it.toIntOrNull() }
            if (instParts.any { it == null } || remParts.any { it == null }) {
                return cleanInst.isNotBlank() && cleanRem.isNotBlank() && !cleanInst.equals(cleanRem, true)
            }
            val maxLen = maxOf(instParts.size, remParts.size)
            for (i in 0 until maxLen) {
                val a = instParts.getOrElse(i) { 0 } ?: 0
                val b = remParts.getOrElse(i) { 0 } ?: 0
                if (b > a) return true
                if (b < a) return false
            }
            return false
        }

        fun pickBestApkAsset(assets: JSONArray?): GitHubApkAsset? {
            if (assets == null || assets.length() == 0) return null
            val candidates = mutableListOf<GitHubApkAsset>()
            for (i in 0 until assets.length()) {
                val obj = assets.optJSONObject(i) ?: continue
                val name = obj.optString("name")
                val url = obj.optString("browser_download_url")
                val size = obj.optLong("size", 0L)
                if (name.isNotBlank() && url.isNotBlank()) {
                    candidates.add(GitHubApkAsset(name = name, downloadUrl = url, sizeBytes = size))
                }
            }
            return pickBestApkAsset(candidates)
        }

        fun pickBestApkAsset(candidates: List<GitHubApkAsset>): GitHubApkAsset? {
            val validApks = candidates.filter {
                it.name.endsWith(".apk", ignoreCase = true) &&
                    it.downloadUrl.startsWith("https://", ignoreCase = true)
            }
            if (validApks.isEmpty()) return null
            return validApks.firstOrNull { it.name.contains("universal", ignoreCase = true) }
                ?: validApks.firstOrNull { it.name.contains("sungrab", ignoreCase = true) }
                ?: validApks.first()
        }
    }
}
