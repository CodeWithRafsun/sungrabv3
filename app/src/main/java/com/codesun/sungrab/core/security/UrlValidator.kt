package com.codesun.sungrab.core.security

import com.codesun.sungrab.domain.model.FilenamePolicy
import com.codesun.sungrab.domain.model.SupportedSource
import com.codesun.sungrab.domain.model.UrlValidationResult
import java.net.URI
import java.util.Locale

object UrlValidator {

    private val DIRECT_MEDIA_EXTENSIONS = setOf(
        "mp4", "m4v", "webm", "mkv", "mov", "avi",
        "mp3", "m4a", "opus", "ogg", "wav", "flac", "aac", "m3u8"
    )

    private val FORBIDDEN_HOSTS = setOf("localhost", "127.0.0.1", "0.0.0.0", "::1")

    private val URL_REGEX = Regex("https?://[^\\s<>\"'\\]\\)]+", RegexOption.IGNORE_CASE)

    fun validate(rawInput: String): UrlValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Invalid("Paste a video, audio, playlist, or direct media URL.")
        }

        // Social apps (TikTok, Facebook, Instagram, X) often append captions around the copied link.
        val extracted = URL_REGEX.find(trimmed)?.value?.trimEnd('.', ',', ';', '!', '?')
        val candidate = extracted ?: trimmed

        val withScheme = if (!candidate.contains("://")) {
            "https://$candidate"
        } else {
            candidate
        }

        val uri = runCatching { URI(withScheme) }.getOrNull()
            ?: return UrlValidationResult.Invalid("The URL format looks malformed. Check for typos or extra spaces.")

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "https" && scheme != "http") {
            return UrlValidationResult.Invalid("Only standard HTTP and HTTPS media links are supported.")
        }

        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.")
            ?: return UrlValidationResult.Invalid("The URL is missing a valid domain name.")

        if (host in FORBIDDEN_HOSTS || host.startsWith("10.") || host.startsWith("192.168.") || host.endsWith(".local")) {
            return UrlValidationResult.Invalid("Local or private network addresses are blocked for security.")
        }

        if (!host.contains('.')) {
            return UrlValidationResult.Invalid("Enter a complete web address including its domain.")
        }

        val normalized = uri.toString()
        val source = detectSource(host, uri.path ?: "")
        return UrlValidationResult.Valid(normalized, source)
    }

    fun detectSource(host: String, path: String): SupportedSource {
        val lowerHost = host.lowercase(Locale.ROOT)
            .removePrefix("www.")
            .removePrefix("m.")
            .removePrefix("mobile.")
            .removePrefix("web.")
            .removePrefix("mbasic.")
            .removePrefix("old.")
        val ext = path.substringAfterLast('.', "").substringBefore('?').lowercase(Locale.ROOT)
        if (ext in DIRECT_MEDIA_EXTENSIONS) {
            return SupportedSource.DIRECT_MEDIA
        }
        return SupportedSource.entries.firstOrNull { source ->
            source.hostHints.any { hint -> lowerHost == hint || lowerHost.endsWith(".$hint") }
        } ?: SupportedSource.GENERIC_WEB
    }

    fun isShortOrShareUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("vt.tiktok.com") ||
            lower.contains("vm.tiktok.com") ||
            lower.contains("tiktok.com/t/") ||
            lower.contains("fb.watch") ||
            lower.contains("fb.com/") ||
            lower.contains("facebook.com/share/") ||
            lower.contains("l.facebook.com/l.php") ||
            lower.contains("instagram.com/share/") ||
            lower.contains("instagr.am/") ||
            lower.contains("ig.me/") ||
            lower.contains("t.co/") ||
            lower.contains("redd.it/") ||
            (lower.contains("reddit.com/") && lower.contains("/s/")) ||
            lower.contains("pin.it/") ||
            lower.contains("dai.ly/")
    }

    fun isDirectMediaUrl(url: String): Boolean {
        val path = runCatching { URI(url).path ?: "" }.getOrDefault("")
        val ext = path.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in DIRECT_MEDIA_EXTENSIONS
    }

    fun isPlaylistUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("list=") ||
            lower.contains("/playlist") ||
            lower.contains("/sets/") ||
            lower.contains("/channel/") ||
            lower.contains("/@") && lower.contains("/videos")
    }

    fun extractYouTubeVideoId(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.")?.removePrefix("m.") ?: return null
        val path = uri.path ?: ""
        return when {
            host == "youtu.be" -> path.trim('/').substringBefore('/').takeIf { it.length >= 6 }
            host.contains("youtube.com") -> {
                val query = uri.rawQuery ?: ""
                val vParam = query.split('&')
                    .mapNotNull { pair ->
                        val parts = pair.split('=', limit = 2)
                        if (parts.size == 2 && parts[0] == "v") parts[1] else null
                    }
                    .firstOrNull()
                vParam ?: when {
                    path.startsWith("/shorts/") -> path.removePrefix("/shorts/").substringBefore('/')
                    path.startsWith("/embed/") -> path.removePrefix("/embed/").substringBefore('/')
                    path.startsWith("/live/") -> path.removePrefix("/live/").substringBefore('/')
                    else -> null
                }?.takeIf { it.length >= 6 }
            }
            else -> null
        }
    }

    fun extractYouTubePlaylistId(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val query = uri.rawQuery ?: return null
        return query.split('&')
            .mapNotNull { pair ->
                val parts = pair.split('=', limit = 2)
                if (parts.size == 2 && parts[0] == "list") parts[1] else null
            }
            .firstOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * Extracts multiple valid URLs from a multi-line bulk paste box.
     */
    fun extractMultipleUrls(bulkText: String): List<String> {
        return bulkText.lines()
            .flatMap { it.split(" ", "\t", ",") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapNotNull { token ->
                val result = validate(token)
                (result as? UrlValidationResult.Valid)?.normalizedUrl
            }
            .distinct()
    }

    /**
     * Prevents path traversal and illegal filesystem characters across Android storage providers.
     */
    fun sanitizeFilename(raw: String, maxLength: Int = 96): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
            .replace("..", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('.')
            .take(maxLength)
            .trim()
        return cleaned.ifBlank { "sungrab_media" }
    }

    fun buildFilename(
        policy: FilenamePolicy,
        title: String,
        uploader: String,
        quality: String,
        date: String?,
        ext: String
    ): String {
        val safeTitle = sanitizeFilename(title, 72)
        val safeUploader = sanitizeFilename(uploader, 32)
        val safeQuality = sanitizeFilename(quality, 16)
        val safeDate = sanitizeFilename(date ?: "unknown", 16)
        val safeExt = ext.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }.ifBlank { "mp4" }

        val stem = policy.template
            .replace("{title}", safeTitle)
            .replace("{uploader}", safeUploader)
            .replace("{quality}", safeQuality)
            .replace("{date}", safeDate)
        return "${sanitizeFilename(stem, 96)}.$safeExt"
    }
}
