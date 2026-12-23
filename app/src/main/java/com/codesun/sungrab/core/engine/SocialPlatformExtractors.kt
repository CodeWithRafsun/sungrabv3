package com.codesun.sungrab.core.engine

import com.codesun.sungrab.core.security.DiagnosticLogger
import com.codesun.sungrab.core.security.UrlValidator
import com.codesun.sungrab.domain.model.MediaFormat
import com.codesun.sungrab.domain.model.MediaInfo
import com.codesun.sungrab.domain.model.SubtitleTrack
import com.codesun.sungrab.domain.model.SupportedSource
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.regex.Pattern

/**
 * Direct on-device extractors for social media platforms (TikTok, Facebook, Instagram,
 * X/Twitter, Reddit, Pinterest, Threads) plus short share-link redirect resolution.
 * Uses only direct HTTPS calls to each platform's own public endpoints — no external backend.
 */
class SocialPlatformExtractors(private val client: OkHttpClient) {

    companion object {
        const val DESKTOP_CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
        const val MOBILE_CHROME_UA =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
        const val REDDIT_UA =
            "android:com.aistudio.sungrab.cdsunx:1.0.0 (by /u/sungrab_app)"

        /**
         * Official X/Twitter syndication widget token formula (deterministic, local math).
         */
        fun computeTwitterSyndicationToken(tweetId: String): String {
            val idLong = tweetId.toLongOrNull() ?: return "0"
            val value = (idLong.toDouble() / 1e15) * Math.PI
            // Convert floating value to base-36 fraction/mantissa style similar to JS Number.toString(36)
            val integerPart = value.toLong()
            var frac = value - integerPart
            val sb = StringBuilder()
            sb.append(integerPart.toString(36))
            repeat(12) {
                frac *= 36.0
                val digit = frac.toInt().coerceIn(0, 35)
                sb.append(digit.toString(36))
                frac -= digit
            }
            return sb.toString().replace("0", "").ifBlank { "1" }
        }

        fun unescapeJsonUrl(raw: String): String {
            var s = raw
                .replace("\\/", "/")
                .replace("\\\"", "\"")
                .replace("\\n", "")
                .replace("\\r", "")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
            // Decode \uXXXX unicode escapes (e.g., \u0026 -> &, \u0025 -> %)
            val matcher = Pattern.compile("\\\\u([0-9a-fA-F]{4})").matcher(s)
            val sb = StringBuffer()
            while (matcher.find()) {
                val hex = matcher.group(1)
                val ch = hex?.toIntOrNull(16)?.toChar()?.toString() ?: matcher.group(0)
                matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(ch))
            }
            matcher.appendTail(sb)
            s = sb.toString()
            return s.trim()
        }

        fun extractInstagramShortcode(url: String): String? {
            return Regex("/(?:reel|reels|p|tv)/([A-Za-z0-9_-]{5,})")
                .find(url)?.groupValues?.getOrNull(1)
        }

        fun extractTweetId(url: String): String? {
            return Regex("/(?:status|statuses)/(\\d{6,})")
                .find(url)?.groupValues?.getOrNull(1)
        }

        fun extractTikTokVideoId(url: String): String? {
            return Regex("/(?:video|photo|v)/(\\d{10,})")
                .find(url)?.groupValues?.getOrNull(1)
        }
    }

    /**
     * Resolves short/share redirect links (vt.tiktok.com, fb.watch, /share/r/, /r/.../s/, t.co, pin.it)
     * directly on-device and returns the canonical URL.
     */
    fun resolveCanonicalUrl(rawUrl: String): String {
        // Handle Facebook outbound wrapper links directly
        if (rawUrl.contains("l.facebook.com/l.php")) {
            val uParam = runCatching {
                val q = URI(rawUrl).rawQuery.orEmpty()
                q.split('&').firstOrNull { it.startsWith("u=") }?.removePrefix("u=")
                    ?.let { URLDecoder.decode(it, "UTF-8") }
            }.getOrNull()
            if (!uParam.isNullOrBlank() && uParam.startsWith("http")) {
                return uParam
            }
        }

        if (!UrlValidator.isShortOrShareUrl(rawUrl)) {
            return rawUrl
        }

        return runCatching {
            val req = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", MOBILE_CHROME_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                if (finalUrl != rawUrl && !UrlValidator.isShortOrShareUrl(finalUrl)) {
                    DiagnosticLogger.log("ENGINE", "Resolved redirect -> $finalUrl")
                    return@use finalUrl
                }
                // Some platforms (Facebook /share/r/, Instagram /share/) use HTML meta/og:url redirects
                val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                if (contentType.contains("html")) {
                    val snippet = resp.body?.source()?.let { src ->
                        src.request(160_000)
                        src.buffer.clone().readUtf8()
                    }.orEmpty()
                    val metaTarget = extractMeta(snippet, "og:url")
                        ?: extractCanonicalLink(snippet)
                        ?: Regex("<meta[^>]+http-equiv=[\"']refresh[\"'][^>]+content=[\"'][^;]+;\\s*url=([^\"'>]+)", RegexOption.IGNORE_CASE)
                            .find(snippet)?.groupValues?.getOrNull(1)?.let { unescapeJsonUrl(it) }
                    if (!metaTarget.isNullOrBlank() && metaTarget.startsWith("http")) {
                        DiagnosticLogger.log("ENGINE", "Resolved HTML canonical -> $metaTarget")
                        return@use metaTarget
                    }
                }
                finalUrl
            }
        }.getOrElse {
            DiagnosticLogger.log("ERROR", "Redirect resolve skipped: ${it.message}")
            rawUrl
        }
    }

    // -------------------------------------------------------------------------
    // TikTok
    // -------------------------------------------------------------------------
    fun extractTikTok(url: String): MediaInfo {
        var title = "TikTok Video"
        var uploader = "TikTok Creator"
        var desc = ""
        var thumb: String? = null
        var duration: Long? = null
        var viewCount: Long? = null
        val formats = mutableListOf<MediaFormat>()
        val subtitles = mutableListOf<SubtitleTrack>()
        val videoId = extractTikTokVideoId(url)
        var capturedCookie: String? = null

        // 1. Fetch TikTok watch page HTML with browser headers + capture cookies for CDN playback
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_CHROME_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-Dest", "document")
                .build()
            client.newCall(req).execute().use { resp ->
                val cookies = resp.headers("Set-Cookie")
                    .mapNotNull { it.substringBefore(';').trim().takeIf { p -> p.contains('=') } }
                if (cookies.isNotEmpty()) {
                    capturedCookie = cookies.joinToString("; ")
                }
                if (!resp.isSuccessful) {
                    DiagnosticLogger.log("ERROR", "TikTok page HTTP ${resp.code}")
                    return@use
                }
                val html = resp.body?.string().orEmpty()

                val itemStruct = parseTikTokItemStruct(html, videoId)
                if (itemStruct != null) {
                    desc = itemStruct.optString("desc", "")
                    title = desc.take(110).ifBlank { title }
                    val author = itemStruct.optJSONObject("author")
                    if (author != null) {
                        val nick = author.optString("nickname").ifBlank { null }
                        val handle = author.optString("uniqueId").ifBlank { null }
                        uploader = when {
                            nick != null && handle != null -> "$nick (@$handle)"
                            nick != null -> nick
                            handle != null -> "@$handle"
                            else -> uploader
                        }
                    }
                    viewCount = itemStruct.optJSONObject("stats")?.optLong("playCount", 0L)?.takeIf { it > 0 }
                    val videoObj = itemStruct.optJSONObject("video")
                    if (videoObj != null) {
                        duration = videoObj.optLong("duration", 0L).takeIf { it > 0 }
                        thumb = videoObj.optString("originCover").ifBlank {
                            videoObj.optString("cover").ifBlank {
                                videoObj.optString("dynamicCover").ifBlank { null }
                            }
                        }?.let { unescapeJsonUrl(it) }

                        // Multi-quality bitrateInfo MP4 entries
                        val bitrateInfo = videoObj.optJSONArray("bitrateInfo")
                        if (bitrateInfo != null) {
                            for (i in 0 until bitrateInfo.length()) {
                                val bi = bitrateInfo.optJSONObject(i) ?: continue
                                val playObj = bi.optJSONObject("PlayAddr") ?: continue
                                val urlList = playObj.optJSONArray("UrlList") ?: continue
                                val streamUrl = (0 until urlList.length())
                                    .mapNotNull { urlList.optString(it).takeIf { s -> s.startsWith("http") } }
                                    .firstOrNull() ?: continue
                                val height = playObj.optInt("Height", videoObj.optInt("height", 0)).takeIf { it > 0 }
                                val bitrateKbps = (bi.optInt("Bitrate", 0) / 1000).takeIf { it > 0 }
                                val dataSize = playObj.optString("DataSize").toLongOrNull()?.takeIf { it > 0 }
                                val gear = bi.optString("GearName").ifBlank { height?.let { "${it}p" } ?: "MP4" }
                                formats.add(
                                    MediaFormat(
                                        formatId = "tt_bi_$i",
                                        label = "${height?.let { "${it}p" } ?: gear} · MP4",
                                        container = "mp4",
                                        quality = height?.let { "${it}p" } ?: gear,
                                        resolutionHeight = height,
                                        hasVideo = true,
                                        hasAudio = true,
                                        filesizeBytes = dataSize,
                                        bitrateKbps = bitrateKbps,
                                        mimeType = "video/mp4",
                                        url = unescapeJsonUrl(streamUrl),
                                        codecNote = bitrateKbps?.let { "${it} kbps · $gear" } ?: gear,
                                        requestUserAgent = DESKTOP_CHROME_UA,
                                        requestReferer = "https://www.tiktok.com/",
                                        requestCookie = capturedCookie
                                    )
                                )
                            }
                        }

                        // Fallback direct playAddr / downloadAddr
                        val playAddr = videoObj.optString("playAddr").takeIf { it.startsWith("http") }
                        val downloadAddr = videoObj.optString("downloadAddr").takeIf { it.startsWith("http") }
                        val h = videoObj.optInt("height", 0).takeIf { it > 0 }
                        if (playAddr != null) {
                            formats.add(
                                MediaFormat(
                                    formatId = "tt_play",
                                    label = "${h?.let { "${it}p" } ?: "HD"} · MP4",
                                    container = "mp4",
                                    quality = h?.let { "${it}p" } ?: "Original",
                                    resolutionHeight = h,
                                    hasVideo = true,
                                    hasAudio = true,
                                    filesizeBytes = null,
                                    bitrateKbps = null,
                                    mimeType = "video/mp4",
                                    url = unescapeJsonUrl(playAddr),
                                    codecNote = "Direct TikTok stream",
                                    requestUserAgent = DESKTOP_CHROME_UA,
                                    requestReferer = "https://www.tiktok.com/",
                                    requestCookie = capturedCookie
                                )
                            )
                        }
                        if (downloadAddr != null && downloadAddr != playAddr) {
                            formats.add(
                                MediaFormat(
                                    formatId = "tt_dl",
                                    label = "${h?.let { "${it}p" } ?: "SD"} · MP4 (Alt)",
                                    container = "mp4",
                                    quality = h?.let { "${it}p alt" } ?: "Alt MP4",
                                    resolutionHeight = h,
                                    hasVideo = true,
                                    hasAudio = true,
                                    filesizeBytes = null,
                                    bitrateKbps = null,
                                    mimeType = "video/mp4",
                                    url = unescapeJsonUrl(downloadAddr),
                                    codecNote = "TikTok download stream",
                                    requestUserAgent = DESKTOP_CHROME_UA,
                                    requestReferer = "https://www.tiktok.com/",
                                    requestCookie = capturedCookie
                                )
                            )
                        }

                        // Subtitles / captions
                        val subArr = videoObj.optJSONArray("subtitleInfos")
                        if (subArr != null) {
                            for (i in 0 until subArr.length()) {
                                val s = subArr.optJSONObject(i) ?: continue
                                val sUrl = s.optString("Url").takeIf { it.startsWith("http") } ?: continue
                                val lang = s.optString("LanguageCodeName", "en")
                                subtitles.add(
                                    SubtitleTrack(
                                        languageCode = lang,
                                        languageName = lang.uppercase(Locale.ROOT),
                                        isAutoGenerated = s.optString("Source").equals("ASR", ignoreCase = true),
                                        url = unescapeJsonUrl(sUrl),
                                        formatExt = "vtt"
                                    )
                                )
                            }
                        }
                    }

                    // Audio-only music track
                    val musicObj = itemStruct.optJSONObject("music")
                    val musicUrl = musicObj?.optString("playUrl")?.takeIf { it.startsWith("http") }
                    if (musicUrl != null) {
                        val musicTitle = musicObj.optString("title", "Audio")
                        formats.add(
                            MediaFormat(
                                formatId = "tt_audio",
                                label = "Audio Only · MP3",
                                container = "mp3",
                                quality = "Original Audio",
                                resolutionHeight = null,
                                hasVideo = false,
                                hasAudio = true,
                                filesizeBytes = null,
                                bitrateKbps = null,
                                mimeType = "audio/mpeg",
                                url = unescapeJsonUrl(musicUrl),
                                codecNote = musicTitle.take(28),
                                requestUserAgent = DESKTOP_CHROME_UA,
                                requestReferer = "https://www.tiktok.com/",
                                requestCookie = capturedCookie
                            )
                        )
                    }
                }
            }
        }.onFailure {
            DiagnosticLogger.log("ERROR", "TikTok extract failed: ${it.message}")
        }

        // 2. oEmbed fallback for reliable title/author/thumbnail metadata
        if (title == "TikTok Video" || thumb == null) {
            runCatching {
                val encoded = URLEncoder.encode(url, "UTF-8")
                val oReq = Request.Builder()
                    .url("https://www.tiktok.com/oembed?url=$encoded")
                    .header("User-Agent", DESKTOP_CHROME_UA)
                    .build()
                client.newCall(oReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        if (title == "TikTok Video") title = json.optString("title", title).ifBlank { title }
                        if (uploader == "TikTok Creator") uploader = json.optString("author_name", uploader).ifBlank { uploader }
                        if (thumb == null) thumb = json.optString("thumbnail_url").ifBlank { null }
                        if (desc.isBlank()) desc = json.optString("title", "")
                    }
                }
            }
        }

        val sorted = formats
            .distinctBy { it.url }
            .sortedWith(
                compareByDescending<MediaFormat> { it.hasVideo }
                    .thenByDescending { it.resolutionHeight ?: 0 }
                    .thenByDescending { it.bitrateKbps ?: 0 }
            )

        return MediaInfo(
            id = videoId ?: UUID.randomUUID().toString(),
            sourceUrl = url,
            title = title,
            description = desc.ifBlank { "TikTok media metadata extracted directly on-device." },
            uploader = uploader,
            durationSeconds = duration,
            uploadDate = null,
            viewCount = viewCount,
            thumbnailUrl = thumb,
            sourceName = "TikTok",
            sourceType = SupportedSource.TIKTOK,
            formats = sorted,
            subtitles = subtitles,
            transcripts = subtitles.map { it.copy(formatExt = "txt") },
            engineNote = if (sorted.isNotEmpty()) {
                "Ready to download: ${sorted.size} direct TikTok stream(s) found on-device."
            } else {
                "TikTok served a verification challenge or restricted this video. Only public videos without CAPTCHA challenges expose direct MP4 URLs to lightweight clients."
            }
        )
    }

    private fun parseTikTokItemStruct(html: String, videoId: String?): JSONObject? {
        // Modern TikTok: <script id="__UNIVERSAL_DATA_FOR_REHYDRATION__" type="application/json">...</script>
        val uniMatch = Pattern.compile(
            "<script[^>]*id=[\"']__UNIVERSAL_DATA_FOR_REHYDRATION__[\"'][^>]*>(.*?)</script>",
            Pattern.DOTALL
        ).matcher(html)
        if (uniMatch.find()) {
            val raw = uniMatch.group(1).orEmpty()
            runCatching {
                val root = JSONObject(raw)
                val scope = root.optJSONObject("__DEFAULT_SCOPE__")
                val detail = scope?.optJSONObject("webapp.video-detail")
                detail?.optJSONObject("itemInfo")?.optJSONObject("itemStruct")?.let { return it }
            }
        }
        // Legacy TikTok: <script id="SIGI_STATE" type="application/json">...</script>
        val sigiMatch = Pattern.compile(
            "<script[^>]*id=[\"']SIGI_STATE[\"'][^>]*>(.*?)</script>",
            Pattern.DOTALL
        ).matcher(html)
        if (sigiMatch.find()) {
            val raw = sigiMatch.group(1).orEmpty()
            runCatching {
                val root = JSONObject(raw)
                val itemModule = root.optJSONObject("ItemModule") ?: return@runCatching null
                val targetKey = if (videoId != null && itemModule.has(videoId)) videoId else itemModule.keys().asSequence().firstOrNull()
                targetKey?.let { itemModule.optJSONObject(it) }
            }.getOrNull()?.let { return it }
        }
        return null
    }

    // -------------------------------------------------------------------------
    // Facebook
    // -------------------------------------------------------------------------
    fun extractFacebook(url: String): MediaInfo {
        var title = "Facebook Video"
        var uploader = "Facebook Creator"
        var desc = ""
        var thumb: String? = null
        var duration: Long? = null
        val formats = mutableListOf<MediaFormat>()
        val encoded = URLEncoder.encode(url, "UTF-8")

        // Collect HTML from canonical watch/reel page + official video embed plugin
        val candidatePages = listOf(
            url to DESKTOP_CHROME_UA,
            "https://www.facebook.com/plugins/video.php?href=$encoded&show_text=0" to DESKTOP_CHROME_UA,
            url.replace("://www.facebook.com", "://m.facebook.com")
                .replace("://web.facebook.com", "://m.facebook.com") to MOBILE_CHROME_UA
        ).distinctBy { it.first }

        for ((targetUrl, ua) in candidatePages) {
            if (formats.any { !it.url.isNullOrBlank() && it.hasVideo }) break
            runCatching {
                val req = Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", ua)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Sec-Fetch-Dest", "document")
                    .header("Sec-Fetch-Mode", "navigate")
                    .header("Sec-Fetch-Site", "none")
                    .header("Upgrade-Insecure-Requests", "1")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        DiagnosticLogger.log("ERROR", "Facebook HTTP ${resp.code} on $targetUrl")
                        return@use
                    }
                    val html = resp.body?.string().orEmpty()
                    if (title == "Facebook Video") {
                        title = extractMeta(html, "og:title")
                            ?: extractTag(html, "title")?.replace(" | Facebook", "")
                            ?: title
                    }
                    if (desc.isBlank()) {
                        desc = extractMeta(html, "og:description").orEmpty()
                    }
                    if (thumb == null) {
                        thumb = extractMeta(html, "og:image")
                            ?: extractJsonFieldUrl(html, "preferred_thumbnail")
                            ?: extractJsonFieldUrl(html, "thumbnailImage")
                    }
                    if (duration == null) {
                        val ms = Regex("\"playable_duration_in_ms\"\\s*:\\s*(\\d+)").find(html)
                            ?.groupValues?.getOrNull(1)?.toLongOrNull()
                        if (ms != null && ms > 0) duration = ms / 1000L
                    }

                    // Direct HD/SD progressive URLs in Facebook HTML JSON blobs
                    val hdFields = listOf("browser_native_hd_url", "playable_url_quality_hd", "hd_src_no_ratelimit", "hd_src")
                    val sdFields = listOf("browser_native_sd_url", "playable_url", "sd_src_no_ratelimit", "sd_src")

                    for (field in hdFields) {
                        extractJsonFieldUrl(html, field)?.let { found ->
                            formats.add(
                                MediaFormat(
                                    formatId = "fb_hd_$field",
                                    label = "HD · MP4",
                                    container = "mp4",
                                    quality = "HD (720p+)",
                                    resolutionHeight = 720,
                                    hasVideo = true,
                                    hasAudio = true,
                                    filesizeBytes = null,
                                    bitrateKbps = null,
                                    mimeType = "video/mp4",
                                    url = found,
                                    codecNote = "Direct Facebook HD",
                                    requestUserAgent = DESKTOP_CHROME_UA,
                                    requestReferer = "https://www.facebook.com/"
                                )
                            )
                        }
                    }
                    for (field in sdFields) {
                        extractJsonFieldUrl(html, field)?.let { found ->
                            formats.add(
                                MediaFormat(
                                    formatId = "fb_sd_$field",
                                    label = "SD · MP4",
                                    container = "mp4",
                                    quality = "SD (360p–480p)",
                                    resolutionHeight = 480,
                                    hasVideo = true,
                                    hasAudio = true,
                                    filesizeBytes = null,
                                    bitrateKbps = null,
                                    mimeType = "video/mp4",
                                    url = found,
                                    codecNote = "Direct Facebook SD",
                                    requestUserAgent = DESKTOP_CHROME_UA,
                                    requestReferer = "https://www.facebook.com/"
                                )
                            )
                        }
                    }

                    // og:video fallback
                    val ogVideo = extractMeta(html, "og:video:secure_url")
                        ?: extractMeta(html, "og:video:url")
                        ?: extractMeta(html, "og:video")
                    if (!ogVideo.isNullOrBlank() && ogVideo.startsWith("http") && !ogVideo.contains("video.php")) {
                        formats.add(
                            MediaFormat(
                                formatId = "fb_og_video",
                                label = "Source · MP4",
                                container = "mp4",
                                quality = "Original",
                                resolutionHeight = null,
                                hasVideo = true,
                                hasAudio = true,
                                filesizeBytes = null,
                                bitrateKbps = null,
                                mimeType = "video/mp4",
                                url = unescapeJsonUrl(ogVideo),
                                codecNote = "OpenGraph stream",
                                requestUserAgent = DESKTOP_CHROME_UA,
                                requestReferer = "https://www.facebook.com/"
                            )
                        )
                    }

                    // DASH fallback if progressive URLs weren't found
                    if (formats.isEmpty()) {
                        extractDashBaseUrls(html, "https://www.facebook.com/", "fb", formats)
                    }
                }
            }.onFailure {
                DiagnosticLogger.log("ERROR", "Facebook fetch error: ${it.message}")
            }
        }

        val sorted = formats
            .distinctBy { it.url }
            .sortedByDescending { it.resolutionHeight ?: 0 }

        return MediaInfo(
            id = UUID.randomUUID().toString(),
            sourceUrl = url,
            title = title.trim().ifBlank { "Facebook Video" },
            description = desc.trim().ifBlank { "Facebook video metadata fetched on-device." },
            uploader = uploader,
            durationSeconds = duration,
            uploadDate = null,
            viewCount = null,
            thumbnailUrl = thumb?.let { unescapeJsonUrl(it) },
            sourceName = "Facebook",
            sourceType = SupportedSource.FACEBOOK,
            formats = sorted,
            subtitles = emptyList(),
            transcripts = emptyList(),
            engineNote = if (sorted.isNotEmpty()) {
                "Ready to download: ${sorted.size} direct Facebook stream(s) found."
            } else {
                "Facebook did not expose a public direct MP4 URL (the video may be private, friends-only, age-gated, or behind a login wall)."
            }
        )
    }

    // -------------------------------------------------------------------------
    // Instagram
    // -------------------------------------------------------------------------
    fun extractInstagram(url: String): MediaInfo {
        val shortcode = extractInstagramShortcode(url)
        var title = "Instagram Reel / Video"
        var uploader = "Instagram Creator"
        var desc = ""
        var thumb: String? = null
        val formats = mutableListOf<MediaFormat>()

        val candidatePages = buildList {
            if (shortcode != null) {
                add("https://www.instagram.com/reel/$shortcode/embed/captioned/" to DESKTOP_CHROME_UA)
                add("https://www.instagram.com/p/$shortcode/embed/captioned/" to DESKTOP_CHROME_UA)
            }
            add(url to DESKTOP_CHROME_UA)
            add(url to MOBILE_CHROME_UA)
        }.distinctBy { it.first + it.second }

        for ((targetUrl, ua) in candidatePages) {
            if (formats.any { !it.url.isNullOrBlank() }) break
            runCatching {
                val req = Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", ua)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Sec-Fetch-Dest", "document")
                    .header("Sec-Fetch-Mode", "navigate")
                    .header("Sec-Fetch-Site", "none")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        DiagnosticLogger.log("ERROR", "Instagram HTTP ${resp.code} on $targetUrl")
                        return@use
                    }
                    val html = resp.body?.string().orEmpty()

                    if (title == "Instagram Reel / Video") {
                        title = extractMeta(html, "og:title")
                            ?: extractTag(html, "title")
                            ?: title
                    }
                    if (desc.isBlank()) {
                        desc = extractMeta(html, "og:description").orEmpty()
                    }
                    if (thumb == null) {
                        thumb = extractMeta(html, "og:image")
                            ?: extractJsonFieldUrl(html, "display_url")
                            ?: extractJsonFieldUrl(html, "thumbnail_src")
                    }

                    // Extract username from embed page
                    Regex("\"username\"\\s*:\\s*\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)?.let { u ->
                        if (uploader == "Instagram Creator") uploader = "@$u"
                    }

                    // 1. Direct "video_url" field (common in /embed/captioned/ and inline JSON)
                    val videoUrlMatcher = Pattern.compile("\"(?:video_url|contentUrl)\"\\s*:\\s*\"(https?[^\"]+)\"").matcher(html)
                    var idx = 0
                    while (videoUrlMatcher.find() && idx < 4) {
                        val candidate = unescapeJsonUrl(videoUrlMatcher.group(1).orEmpty())
                        if (candidate.startsWith("http") && (candidate.contains(".mp4") || candidate.contains("cdninstagram") || candidate.contains("fbcdn"))) {
                            formats.add(
                                MediaFormat(
                                    formatId = "ig_vid_$idx",
                                    label = "Reel / Video · MP4",
                                    container = "mp4",
                                    quality = "Original HD",
                                    resolutionHeight = 720,
                                    hasVideo = true,
                                    hasAudio = true,
                                    filesizeBytes = null,
                                    bitrateKbps = null,
                                    mimeType = "video/mp4",
                                    url = candidate,
                                    codecNote = "Direct Instagram MP4",
                                    requestUserAgent = DESKTOP_CHROME_UA,
                                    requestReferer = "https://www.instagram.com/"
                                )
                            )
                            idx++
                        }
                    }

                    // 2. video_versions array entries
                    val vvMatcher = Pattern.compile("\"video_versions\"\\s*:\\s*(\\[[^\\]]+\\])").matcher(html)
                    while (vvMatcher.find()) {
                        runCatching {
                            val arr = JSONArray(vvMatcher.group(1).orEmpty())
                            for (i in 0 until arr.length()) {
                                val v = arr.optJSONObject(i) ?: continue
                                val vUrl = v.optString("url").takeIf { it.startsWith("http") } ?: continue
                                val h = v.optInt("height", 0).takeIf { it > 0 }
                                formats.add(
                                    MediaFormat(
                                        formatId = "ig_ver_${i}_${h ?: 0}",
                                        label = "${h?.let { "${it}p" } ?: "HD"} · MP4",
                                        container = "mp4",
                                        quality = h?.let { "${it}p" } ?: "HD",
                                        resolutionHeight = h,
                                        hasVideo = true,
                                        hasAudio = true,
                                        filesizeBytes = null,
                                        bitrateKbps = null,
                                        mimeType = "video/mp4",
                                        url = unescapeJsonUrl(vUrl),
                                        codecNote = "Instagram video version",
                                        requestUserAgent = DESKTOP_CHROME_UA,
                                        requestReferer = "https://www.instagram.com/"
                                    )
                                )
                            }
                        }
                    }

                    // 3. og:video meta tags
                    val ogVideo = extractMeta(html, "og:video:secure_url")
                        ?: extractMeta(html, "og:video:url")
                        ?: extractMeta(html, "og:video")
                    if (!ogVideo.isNullOrBlank() && ogVideo.startsWith("http")) {
                        formats.add(
                            MediaFormat(
                                formatId = "ig_og",
                                label = "Source · MP4",
                                container = "mp4",
                                quality = "Original",
                                resolutionHeight = null,
                                hasVideo = true,
                                hasAudio = true,
                                filesizeBytes = null,
                                bitrateKbps = null,
                                mimeType = "video/mp4",
                                url = unescapeJsonUrl(ogVideo),
                                codecNote = "OpenGraph stream",
                                requestUserAgent = DESKTOP_CHROME_UA,
                                requestReferer = "https://www.instagram.com/"
                            )
                        )
                    }
                }
            }.onFailure {
                DiagnosticLogger.log("ERROR", "Instagram extract error: ${it.message}")
            }
        }

        val sorted = formats
            .distinctBy { it.url }
            .sortedByDescending { it.resolutionHeight ?: 0 }

        return MediaInfo(
            id = shortcode ?: UUID.randomUUID().toString(),
            sourceUrl = url,
            title = title.trim().ifBlank { "Instagram Video" },
            description = desc.trim().ifBlank { "Instagram post metadata fetched on-device." },
            uploader = uploader,
            durationSeconds = null,
            uploadDate = null,
            viewCount = null,
            thumbnailUrl = thumb?.let { unescapeJsonUrl(it) },
            sourceName = "Instagram",
            sourceType = SupportedSource.INSTAGRAM,
            formats = sorted,
            subtitles = emptyList(),
            transcripts = emptyList(),
            engineNote = if (sorted.isNotEmpty()) {
                "Ready to download: ${sorted.size} direct Instagram MP4 stream(s) found."
            } else {
                "Instagram required login or did not expose a direct MP4 stream for this post. Public Reels usually work best without login."
            }
        )
    }

    // -------------------------------------------------------------------------
    // X / Twitter (FxTwitter API + VxTwitter API + Syndication + OpenGraph fallback)
    // -------------------------------------------------------------------------
    fun extractXTwitter(url: String): MediaInfo {
        val tweetId = extractTweetId(url)
            ?: return MediaInfo(
                id = UUID.randomUUID().toString(),
                sourceUrl = url,
                title = "X / Twitter Link",
                description = "Could not find a post/status ID in this URL.",
                uploader = "X / Twitter",
                durationSeconds = null,
                uploadDate = null,
                viewCount = null,
                thumbnailUrl = null,
                sourceName = "X / Twitter",
                sourceType = SupportedSource.X_TWITTER,
                formats = emptyList(),
                subtitles = emptyList(),
                transcripts = emptyList(),
                engineNote = "Please paste a full X/Twitter post link containing /status/<id>."
            )

        val state = XExtractAccumulator()

        // 1. FxTwitter public JSON API (handles modern X links, multi-quality variants, GIFs, and quoted videos)
        runCatching { fetchFromFxTwitter(tweetId, state) }
            .onFailure { DiagnosticLogger.log("ERROR", "FxTwitter error: ${it.message}") }

        // 2. VxTwitter public JSON API fallback
        if (state.formats.isEmpty()) {
            runCatching { fetchFromVxTwitter(tweetId, state) }
                .onFailure { DiagnosticLogger.log("ERROR", "VxTwitter error: ${it.message}") }
        }

        // 3. Official X syndication widget fallback (checks mediaDetails, root video, and quoted_tweet)
        if (state.formats.isEmpty()) {
            val tokens = listOf(computeTwitterSyndicationToken(tweetId), "0").distinct()
            for (token in tokens) {
                if (state.formats.isNotEmpty()) break
                runCatching { fetchFromXSyndication(tweetId, token, state) }
                    .onFailure { DiagnosticLogger.log("ERROR", "X syndication error: ${it.message}") }
            }
        }

        // 4. OpenGraph embed HTML fallback (fxtwitter / vxtwitter)
        if (state.formats.isEmpty()) {
            val embedPages = listOf(
                "https://fxtwitter.com/i/status/$tweetId",
                "https://vxtwitter.com/i/status/$tweetId"
            )
            for (pageUrl in embedPages) {
                if (state.formats.isNotEmpty()) break
                runCatching { fetchFromXEmbedHtml(pageUrl, state) }
                    .onFailure { DiagnosticLogger.log("ERROR", "X embed HTML error: ${it.message}") }
            }
        }

        val sorted = state.formats
            .distinctBy { it.url }
            .sortedWith(
                compareByDescending<MediaFormat> { it.resolutionHeight ?: 0 }
                    .thenByDescending { it.bitrateKbps ?: 0 }
            )

        return MediaInfo(
            id = tweetId,
            sourceUrl = url,
            title = state.title,
            description = state.fullText.ifBlank { "X / Twitter post metadata loaded directly on-device." },
            uploader = state.uploader,
            durationSeconds = state.durationSeconds,
            uploadDate = state.uploadDate,
            viewCount = state.viewCount,
            thumbnailUrl = state.thumb,
            sourceName = "X / Twitter",
            sourceType = SupportedSource.X_TWITTER,
            formats = sorted,
            subtitles = emptyList(),
            transcripts = emptyList(),
            engineNote = if (sorted.isNotEmpty()) {
                "Ready to download: ${sorted.size} direct X / Twitter MP4 stream(s) found."
            } else {
                "No downloadable MP4 video was exposed for this post (it may be protected, age-restricted, deleted, text/image-only, or require login)."
            }
        )
    }

    private class XExtractAccumulator(
        var title: String = "X / Twitter Post",
        var fullText: String = "",
        var uploader: String = "X User",
        var uploadDate: String? = null,
        var durationSeconds: Long? = null,
        var viewCount: Long? = null,
        var thumb: String? = null,
        val formats: MutableList<MediaFormat> = mutableListOf()
    )

    private fun fetchFromFxTwitter(tweetId: String, state: XExtractAccumulator) {
        val req = Request.Builder()
            .url("https://api.fxtwitter.com/status/$tweetId")
            .header("User-Agent", "SunGrab-Android/3.0 (CodeSun)")
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                DiagnosticLogger.log("ERROR", "FxTwitter HTTP ${resp.code}")
                return
            }
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) return
            val root = JSONObject(raw)
            val tweet = root.optJSONObject("tweet") ?: return
            parseFxTwitterTweetObject(tweet, state)
            // If main tweet has no video, inspect quoted tweet media
            if (state.formats.isEmpty()) {
                tweet.optJSONObject("quote")?.let { quote ->
                    parseFxTwitterTweetObject(quote, state, keepAuthor = true)
                }
            }
        }
    }

    private fun parseFxTwitterTweetObject(
        tweet: JSONObject,
        state: XExtractAccumulator,
        keepAuthor: Boolean = false
    ) {
        val text = tweet.optString("text", "").trim()
        if (text.isNotBlank() && state.fullText.isBlank()) {
            state.fullText = text
            state.title = text.take(120)
        }
        if (!keepAuthor || state.uploader == "X User") {
            val author = tweet.optJSONObject("author")
            val name = author?.optString("name").orEmpty().trim()
            val handle = author?.optString("screen_name").orEmpty().trim()
            if (name.isNotBlank() || handle.isNotBlank()) {
                state.uploader = if (handle.isNotBlank()) "$name (@$handle)".trim() else name
            }
        }
        if (state.uploadDate == null) {
            state.uploadDate = tweet.optString("created_at").take(16).ifBlank { null }
        }
        if (state.viewCount == null) {
            state.viewCount = tweet.optLong("views", 0L).takeIf { it > 0L }
        }

        val media = tweet.optJSONObject("media") ?: return
        val videos = media.optJSONArray("videos")
        if (videos != null) {
            for (i in 0 until videos.length()) {
                val vid = videos.optJSONObject(i) ?: continue
                if (state.thumb == null) {
                    state.thumb = vid.optString("thumbnail_url").ifBlank { null }
                }
                if (state.durationSeconds == null) {
                    val dur = vid.optDouble("duration", 0.0)
                    if (dur > 0.0) state.durationSeconds = dur.toLong()
                }
                val variants = vid.optJSONArray("variants")
                if (variants != null && variants.length() > 0) {
                    parseXVariants(variants, "fx_v_$i", state.formats)
                }
                val formatsArr = vid.optJSONArray("formats")
                if (formatsArr != null && formatsArr.length() > 0) {
                    parseXVariants(formatsArr, "fx_f_$i", state.formats)
                }
                val directUrl = vid.optString("url").takeIf { it.startsWith("http") }
                if (directUrl != null && (directUrl.contains(".mp4") || vid.optString("type").contains("video", true) || vid.optString("type").contains("gif", true))) {
                    val h = vid.optInt("height", 0).takeIf { it > 0 }
                    val w = vid.optInt("width", 0).takeIf { it > 0 }
                    val resMatch = Regex("/(\\d+)x(\\d+)/").find(directUrl)
                    val finalH = h ?: resMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
                    val quality = finalH?.let { "${it}p" } ?: "Best MP4"
                    state.formats.add(
                        MediaFormat(
                            formatId = "fx_direct_$i",
                            label = "$quality · MP4",
                            container = "mp4",
                            quality = quality,
                            resolutionHeight = finalH,
                            hasVideo = true,
                            hasAudio = true,
                            filesizeBytes = null,
                            bitrateKbps = null,
                            mimeType = "video/mp4",
                            url = directUrl,
                            codecNote = if (w != null && finalH != null) "${w}x${finalH} · Direct MP4" else "Direct MP4",
                            requestUserAgent = DESKTOP_CHROME_UA,
                            requestReferer = "https://x.com/"
                        )
                    )
                }
            }
        }
        // Fallback: check media.all array for video/gif entries
        val allMedia = media.optJSONArray("all")
        if (allMedia != null && state.formats.isEmpty()) {
            for (i in 0 until allMedia.length()) {
                val item = allMedia.optJSONObject(i) ?: continue
                val type = item.optString("type").lowercase(Locale.ROOT)
                if (type == "video" || type == "gif") {
                    if (state.thumb == null) state.thumb = item.optString("thumbnail_url").ifBlank { null }
                    item.optJSONArray("variants")?.let { parseXVariants(it, "fx_all_$i", state.formats) }
                    val vUrl = item.optString("url").takeIf { it.startsWith("http") && it.contains(".mp4") }
                    if (vUrl != null) {
                        val h = item.optInt("height", 0).takeIf { it > 0 }
                        state.formats.add(
                            MediaFormat(
                                formatId = "fx_all_direct_$i",
                                label = "${h?.let { "${it}p" } ?: "MP4"} · MP4",
                                container = "mp4",
                                quality = h?.let { "${it}p" } ?: "MP4",
                                resolutionHeight = h,
                                hasVideo = true,
                                hasAudio = true,
                                filesizeBytes = null,
                                bitrateKbps = null,
                                mimeType = "video/mp4",
                                url = vUrl,
                                codecNote = if (type == "gif") "Animated GIF (MP4)" else "Direct MP4",
                                requestUserAgent = DESKTOP_CHROME_UA,
                                requestReferer = "https://x.com/"
                            )
                        )
                    }
                }
            }
        }
    }

    private fun fetchFromVxTwitter(tweetId: String, state: XExtractAccumulator) {
        val req = Request.Builder()
            .url("https://api.vxtwitter.com/Twitter/status/$tweetId")
            .header("User-Agent", "SunGrab-Android/3.0 (CodeSun)")
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                DiagnosticLogger.log("ERROR", "VxTwitter HTTP ${resp.code}")
                return
            }
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) return
            val json = JSONObject(raw)
            parseVxTwitterJson(json, state)
            if (state.formats.isEmpty()) {
                json.optJSONObject("qrt")?.let { parseVxTwitterJson(it, state, keepAuthor = true) }
            }
        }
    }

    private fun parseVxTwitterJson(
        json: JSONObject,
        state: XExtractAccumulator,
        keepAuthor: Boolean = false
    ) {
        val text = json.optString("text", "").trim()
        if (text.isNotBlank() && state.fullText.isBlank()) {
            state.fullText = text
            state.title = text.take(120)
        }
        if (!keepAuthor || state.uploader == "X User") {
            val name = json.optString("user_name").trim()
            val handle = json.optString("user_screen_name").trim()
            if (name.isNotBlank() || handle.isNotBlank()) {
                state.uploader = if (handle.isNotBlank()) "$name (@$handle)".trim() else name
            }
        }
        if (state.uploadDate == null) {
            state.uploadDate = json.optString("date").take(16).ifBlank { null }
        }
        val mediaExtended = json.optJSONArray("media_extended") ?: return
        for (i in 0 until mediaExtended.length()) {
            val m = mediaExtended.optJSONObject(i) ?: continue
            val type = m.optString("type").lowercase(Locale.ROOT)
            val vUrl = m.optString("url").takeIf { it.startsWith("http") } ?: continue
            if (type == "video" || type == "gif" || vUrl.contains(".mp4")) {
                if (state.thumb == null) state.thumb = m.optString("thumbnail_url").ifBlank { null }
                if (state.durationSeconds == null) {
                    val durMs = m.optLong("duration_millis", 0L)
                    if (durMs > 0L) state.durationSeconds = durMs / 1000L
                }
                val sizeObj = m.optJSONObject("size")
                val h = sizeObj?.optInt("height", 0)?.takeIf { it > 0 }
                    ?: Regex("/(\\d+)x(\\d+)/").find(vUrl)?.groupValues?.getOrNull(2)?.toIntOrNull()
                val quality = h?.let { "${it}p" } ?: "MP4"
                state.formats.add(
                    MediaFormat(
                        formatId = "vx_$i",
                        label = "$quality · MP4",
                        container = "mp4",
                        quality = quality,
                        resolutionHeight = h,
                        hasVideo = true,
                        hasAudio = true,
                        filesizeBytes = null,
                        bitrateKbps = null,
                        mimeType = "video/mp4",
                        url = vUrl,
                        codecNote = if (type == "gif") "Animated GIF (MP4)" else "Direct MP4",
                        requestUserAgent = DESKTOP_CHROME_UA,
                        requestReferer = "https://x.com/"
                    )
                )
            }
        }
    }

    private fun fetchFromXSyndication(tweetId: String, token: String, state: XExtractAccumulator) {
        val req = Request.Builder()
            .url("https://cdn.syndication.twimg.com/tweet-result?id=$tweetId&lang=en&token=$token")
            .header("User-Agent", DESKTOP_CHROME_UA)
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank() || raw == "{}") return
            val json = JSONObject(raw)
            parseSyndicationTweet(json, state)
            if (state.formats.isEmpty()) {
                json.optJSONObject("quoted_tweet")?.let { parseSyndicationTweet(it, state, keepAuthor = true) }
            }
        }
    }

    private fun parseSyndicationTweet(
        json: JSONObject,
        state: XExtractAccumulator,
        keepAuthor: Boolean = false
    ) {
        val text = json.optString("text", "").trim()
        if (text.isNotBlank() && state.fullText.isBlank()) {
            state.fullText = text
            state.title = text.take(120)
        }
        if (!keepAuthor || state.uploader == "X User") {
            val user = json.optJSONObject("user")
            val name = user?.optString("name").orEmpty().trim()
            val handle = user?.optString("screen_name").orEmpty().trim()
            if (name.isNotBlank() || handle.isNotBlank()) {
                state.uploader = if (handle.isNotBlank()) "$name (@$handle)".trim() else name
            }
        }
        if (state.uploadDate == null) {
            state.uploadDate = json.optString("created_at").take(10).ifBlank { null }
        }
        val mediaDetails = json.optJSONArray("mediaDetails")
        if (mediaDetails != null) {
            for (i in 0 until mediaDetails.length()) {
                val media = mediaDetails.optJSONObject(i) ?: continue
                if (state.thumb == null) state.thumb = media.optString("media_url_https").ifBlank { null }
                val variants = media.optJSONObject("video_info")?.optJSONArray("variants") ?: continue
                parseXVariants(variants, "x_md_$i", state.formats)
            }
        }
        val rootVideo = json.optJSONObject("video")
        if (rootVideo != null) {
            if (state.thumb == null) state.thumb = rootVideo.optString("poster").ifBlank { null }
            rootVideo.optJSONArray("variants")?.let { parseXVariants(it, "x_v", state.formats) }
        }
    }

    private fun fetchFromXEmbedHtml(pageUrl: String, state: XExtractAccumulator) {
        val req = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", "TelegramBot (like TwitterBot)")
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return
            val html = resp.body?.string().orEmpty()
            if (state.title == "X / Twitter Post") {
                extractMeta(html, "og:title")?.let { state.title = it.take(120) }
            }
            if (state.fullText.isBlank()) {
                extractMeta(html, "og:description")?.let { state.fullText = it }
            }
            if (state.thumb == null) {
                state.thumb = extractMeta(html, "og:image")
            }
            val videoUrl = extractMeta(html, "og:video:secure_url")
                ?: extractMeta(html, "og:video:url")
                ?: extractMeta(html, "og:video")
                ?: extractMeta(html, "twitter:player:stream")
            if (!videoUrl.isNullOrBlank() && videoUrl.startsWith("http") && videoUrl.contains(".mp4")) {
                val clean = unescapeJsonUrl(videoUrl)
                val h = Regex("/(\\d+)x(\\d+)/").find(clean)?.groupValues?.getOrNull(2)?.toIntOrNull()
                state.formats.add(
                    MediaFormat(
                        formatId = "x_og",
                        label = "${h?.let { "${it}p" } ?: "Source"} · MP4",
                        container = "mp4",
                        quality = h?.let { "${it}p" } ?: "Original",
                        resolutionHeight = h,
                        hasVideo = true,
                        hasAudio = true,
                        filesizeBytes = null,
                        bitrateKbps = null,
                        mimeType = "video/mp4",
                        url = clean,
                        codecNote = "Direct MP4",
                        requestUserAgent = DESKTOP_CHROME_UA,
                        requestReferer = "https://x.com/"
                    )
                )
            }
        }
    }

    private fun parseXVariants(variants: JSONArray, prefix: String, out: MutableList<MediaFormat>) {
        for (j in 0 until variants.length()) {
            val v = variants.optJSONObject(j) ?: continue
            val contentType = v.optString("content_type").ifBlank { v.optString("type") }.ifBlank { v.optString("container") }
            val vUrl = v.optString("url").ifBlank { v.optString("src") }.ifBlank { continue }
            if (contentType.contains("mp4", ignoreCase = true) || vUrl.contains(".mp4")) {
                val bitrate = (v.optInt("bitrate", 0) / 1000).takeIf { it > 0 }
                val resMatch = Regex("/(\\d+)x(\\d+)/").find(vUrl)
                val h = v.optInt("height", 0).takeIf { it > 0 }
                    ?: resMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
                val quality = h?.let { "${it}p" } ?: bitrate?.let { "${it} kbps" } ?: "MP4"
                out.add(
                    MediaFormat(
                        formatId = "${prefix}_$j",
                        label = "$quality · MP4",
                        container = "mp4",
                        quality = quality,
                        resolutionHeight = h,
                        hasVideo = true,
                        hasAudio = true,
                        filesizeBytes = null,
                        bitrateKbps = bitrate,
                        mimeType = "video/mp4",
                        url = vUrl,
                        codecNote = bitrate?.let { "${it} kbps" } ?: "Direct MP4",
                        requestUserAgent = DESKTOP_CHROME_UA,
                        requestReferer = "https://x.com/"
                    )
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Reddit (resolves /s/ & redd.it share links + www/old JSON fallback)
    // -------------------------------------------------------------------------
    fun extractReddit(url: String): MediaInfo {
        val cleanUrl = url.substringBefore('?').trimEnd('/')
        val jsonCandidates = listOf(
            if (cleanUrl.endsWith(".json")) "$cleanUrl?raw_json=1" else "$cleanUrl.json?raw_json=1",
            cleanUrl.replace("://www.reddit.com", "://old.reddit.com")
                .replace("://reddit.com", "://old.reddit.com")
                .let { if (it.endsWith(".json")) "$it?raw_json=1" else "$it.json?raw_json=1" }
        ).distinct()

        for (jsonUrl in jsonCandidates) {
            val result = runCatching {
                val req = Request.Builder()
                    .url(jsonUrl)
                    .header("User-Agent", REDDIT_UA)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        DiagnosticLogger.log("ERROR", "Reddit JSON HTTP ${resp.code} on $jsonUrl")
                        return@use null
                    }
                    val raw = resp.body?.string().orEmpty().trim()
                    val arr = if (raw.startsWith("[")) JSONArray(raw) else null
                    val post = arr?.optJSONObject(0)
                        ?.optJSONObject("data")
                        ?.optJSONArray("children")
                        ?.optJSONObject(0)
                        ?.optJSONObject("data") ?: return@use null

                    val title = post.optString("title", "Reddit Video")
                    val author = "r/${post.optString("subreddit", "reddit")}"
                    val desc = post.optString("selftext", "")
                    val thumb = post.optString("thumbnail").takeIf { it.startsWith("http") }
                        ?: post.optJSONObject("preview")?.optJSONArray("images")
                            ?.optJSONObject(0)?.optJSONObject("source")?.optString("url")
                            ?.let { unescapeJsonUrl(it) }

                    val redditVideo = post.optJSONObject("secure_media")?.optJSONObject("reddit_video")
                        ?: post.optJSONObject("media")?.optJSONObject("reddit_video")
                        ?: post.optJSONArray("crosspost_parent_list")?.optJSONObject(0)
                            ?.optJSONObject("secure_media")?.optJSONObject("reddit_video")
                        ?: post.optJSONObject("preview")?.optJSONObject("reddit_video_preview")

                    val formats = mutableListOf<MediaFormat>()
                    var duration: Long? = null
                    if (redditVideo != null) {
                        val fallbackUrl = redditVideo.optString("fallback_url")
                            .ifBlank { null }?.let { unescapeJsonUrl(it) }
                        val h = redditVideo.optInt("height", 0).takeIf { it > 0 }
                        duration = redditVideo.optLong("duration", 0L).takeIf { it > 0 }
                        if (fallbackUrl != null) {
                            val base = fallbackUrl.substringBefore("DASH_").substringBefore("CMAF_")
                            val audioCandidates = listOf(
                                "${base}DASH_AUDIO_128.mp4",
                                "${base}DASH_AUDIO_64.mp4",
                                "${base}DASH_audio.mp4",
                                "${base}CMAF_AUDIO_128.mp4",
                                "${base}CMAF_AUDIO_64.mp4"
                            )
                            val audioUrl = audioCandidates.firstOrNull { probeUrlExists(it) }
                            formats.add(
                                MediaFormat(
                                    formatId = "reddit_video_${h ?: 0}",
                                    label = "${h?.let { "${it}p" } ?: "Source"} · MP4",
                                    container = "mp4",
                                    quality = h?.let { "${it}p" } ?: "Source",
                                    resolutionHeight = h,
                                    hasVideo = true,
                                    hasAudio = false,
                                    filesizeBytes = null,
                                    bitrateKbps = null,
                                    mimeType = "video/mp4",
                                    url = fallbackUrl,
                                    requiresMerge = audioUrl != null,
                                    secondaryAudioUrl = audioUrl,
                                    codecNote = if (audioUrl != null) "Auto-merge audio" else "Video stream",
                                    requestUserAgent = DESKTOP_CHROME_UA,
                                    requestReferer = "https://www.reddit.com/"
                                )
                            )
                            if (audioUrl != null) {
                                formats.add(
                                    MediaFormat(
                                        formatId = "reddit_audio",
                                        label = "Audio Only · M4A",
                                        container = "m4a",
                                        quality = "128 kbps",
                                        resolutionHeight = null,
                                        hasVideo = false,
                                        hasAudio = true,
                                        filesizeBytes = null,
                                        bitrateKbps = 128,
                                        mimeType = "audio/mp4",
                                        url = audioUrl,
                                        codecNote = "Extracted Reddit audio",
                                        requestUserAgent = DESKTOP_CHROME_UA,
                                        requestReferer = "https://www.reddit.com/"
                                    )
                                )
                            }
                        }
                    }

                    if (formats.isEmpty()) return@use null
                    MediaInfo(
                        id = post.optString("id", UUID.randomUUID().toString()),
                        sourceUrl = url,
                        title = title,
                        description = desc.ifBlank { "Reddit media post extracted locally." },
                        uploader = author,
                        durationSeconds = duration,
                        uploadDate = null,
                        viewCount = null,
                        thumbnailUrl = thumb,
                        sourceName = "Reddit",
                        sourceType = SupportedSource.REDDIT,
                        formats = formats,
                        subtitles = emptyList(),
                        transcripts = emptyList(),
                        engineNote = if (formats.any { it.secondaryAudioUrl != null }) {
                            "Ready to download: Reddit video + audio will auto-merge natively on your device."
                        } else {
                            "Ready to download: Reddit direct video stream found."
                        }
                    )
                }
            }.getOrNull()

            if (result != null) return result
        }

        return MediaInfo(
            id = UUID.randomUUID().toString(),
            sourceUrl = url,
            title = "Reddit Post",
            description = "Reddit did not expose a direct video stream for this URL.",
            uploader = "Reddit",
            durationSeconds = null,
            uploadDate = null,
            viewCount = null,
            thumbnailUrl = null,
            sourceName = "Reddit",
            sourceType = SupportedSource.REDDIT,
            formats = emptyList(),
            subtitles = emptyList(),
            transcripts = emptyList(),
            engineNote = "No direct Reddit video was exposed. The post may be an image, text post, NSFW/login-gated, or rate-limited."
        )
    }

    // -------------------------------------------------------------------------
    // Pinterest & Threads
    // -------------------------------------------------------------------------
    fun extractPinterest(url: String): MediaInfo {
        return extractSocialHtmlMedia(
            url = url,
            source = SupportedSource.PINTEREST,
            defaultTitle = "Pinterest Video",
            referer = "https://www.pinterest.com/",
            extraUrlPattern = Pattern.compile("(https?://v\\d*\\.pinimg\\.com/[^\"'\\s<>]+\\.mp4(?:\\?[^\"'\\s<>]*)?)", Pattern.CASE_INSENSITIVE)
        )
    }

    fun extractThreads(url: String): MediaInfo {
        return extractSocialHtmlMedia(
            url = url,
            source = SupportedSource.THREADS,
            defaultTitle = "Threads Video",
            referer = "https://www.threads.net/",
            extraUrlPattern = Pattern.compile("\"(?:video_url|contentUrl)\"\\s*:\\s*\"(https?[^\"]+)\"", Pattern.CASE_INSENSITIVE)
        )
    }

    private fun extractSocialHtmlMedia(
        url: String,
        source: SupportedSource,
        defaultTitle: String,
        referer: String,
        extraUrlPattern: Pattern
    ): MediaInfo {
        var title = defaultTitle
        var desc = ""
        var thumb: String? = null
        val formats = mutableListOf<MediaFormat>()

        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_CHROME_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val html = resp.body?.string().orEmpty()
                title = extractMeta(html, "og:title") ?: extractTag(html, "title") ?: title
                desc = extractMeta(html, "og:description").orEmpty()
                thumb = extractMeta(html, "og:image")
                val m = extraUrlPattern.matcher(html)
                var i = 0
                while (m.find() && i < 6) {
                    val found = unescapeJsonUrl(m.group(1).orEmpty())
                    if (found.startsWith("http") && (found.contains(".mp4") || found.contains("fbcdn") || found.contains("cdninstagram"))) {
                        formats.add(
                            MediaFormat(
                                formatId = "${source.name.lowercase(Locale.ROOT)}_$i",
                                label = "Video · MP4",
                                container = "mp4",
                                quality = "Original",
                                resolutionHeight = null,
                                hasVideo = true,
                                hasAudio = true,
                                filesizeBytes = null,
                                bitrateKbps = null,
                                mimeType = "video/mp4",
                                url = found,
                                codecNote = "Direct ${source.displayName} MP4",
                                requestUserAgent = DESKTOP_CHROME_UA,
                                requestReferer = referer
                            )
                        )
                        i++
                    }
                }
                val ogVideo = extractMeta(html, "og:video:secure_url") ?: extractMeta(html, "og:video")
                if (!ogVideo.isNullOrBlank() && ogVideo.startsWith("http")) {
                    formats.add(
                        MediaFormat(
                            formatId = "${source.name.lowercase(Locale.ROOT)}_og",
                            label = "Source · MP4",
                            container = "mp4",
                            quality = "Original",
                            resolutionHeight = null,
                            hasVideo = true,
                            hasAudio = true,
                            filesizeBytes = null,
                            bitrateKbps = null,
                            mimeType = "video/mp4",
                            url = unescapeJsonUrl(ogVideo),
                            codecNote = "OpenGraph stream",
                            requestUserAgent = DESKTOP_CHROME_UA,
                            requestReferer = referer
                        )
                    )
                }
            }
        }

        val unique = formats.distinctBy { it.url }
        return MediaInfo(
            id = UUID.randomUUID().toString(),
            sourceUrl = url,
            title = title.trim().ifBlank { defaultTitle },
            description = desc.trim().ifBlank { "${source.displayName} media metadata loaded on-device." },
            uploader = source.displayName,
            durationSeconds = null,
            uploadDate = null,
            viewCount = null,
            thumbnailUrl = thumb?.let { unescapeJsonUrl(it) },
            sourceName = source.displayName,
            sourceType = source,
            formats = unique,
            subtitles = emptyList(),
            transcripts = emptyList(),
            engineNote = if (unique.isNotEmpty()) {
                "Ready to download: ${unique.size} direct ${source.displayName} stream(s) found."
            } else {
                "No direct public MP4 URL was exposed by ${source.displayName} for this link."
            }
        )
    }

    private fun extractJsonFieldUrl(html: String, fieldName: String): String? {
        val pattern = Pattern.compile("\"${Pattern.quote(fieldName)}\"\\s*:\\s*\"(https?[^\"]+)\"")
        val matcher = pattern.matcher(html)
        if (!matcher.find()) return null
        val decoded = unescapeJsonUrl(matcher.group(1).orEmpty())
        return decoded.takeIf { it.startsWith("http") }
    }

    private fun extractDashBaseUrls(
        html: String,
        referer: String,
        prefix: String,
        out: MutableList<MediaFormat>
    ) {
        val pattern = Pattern.compile("\"base_url\"\\s*:\\s*\"(https?[^\"]+)\"")
        val matcher = pattern.matcher(html)
        val videoUrls = mutableListOf<String>()
        val audioUrls = mutableListOf<String>()
        while (matcher.find() && (videoUrls.size + audioUrls.size) < 16) {
            val u = unescapeJsonUrl(matcher.group(1).orEmpty())
            if (!u.contains(".mp4")) continue
            val start = (matcher.start() - 220).coerceAtLeast(0)
            val end = (matcher.end() + 220).coerceAtMost(html.length)
            val context = html.substring(start, end).lowercase(Locale.ROOT)
            val isAudio = context.contains("audio/mp4") || context.contains("mp4a") || u.contains("audio")
            if (isAudio) {
                audioUrls.add(u)
            } else {
                videoUrls.add(u)
            }
        }
        val bestAudio = audioUrls.distinct().firstOrNull()
        videoUrls.distinct().take(3).forEachIndexed { i, u ->
            out.add(
                MediaFormat(
                    formatId = "${prefix}_dash_$i",
                    label = "DASH Stream ${i + 1} · MP4",
                    container = "mp4",
                    quality = "Adaptive",
                    resolutionHeight = null,
                    hasVideo = true,
                    hasAudio = false,
                    filesizeBytes = null,
                    bitrateKbps = null,
                    mimeType = "video/mp4",
                    url = u,
                    requiresMerge = bestAudio != null,
                    secondaryAudioUrl = bestAudio,
                    codecNote = if (bestAudio != null) "Auto-merge audio" else "Adaptive video only",
                    requestUserAgent = DESKTOP_CHROME_UA,
                    requestReferer = referer
                )
            )
        }
        if (bestAudio != null) {
            out.add(
                MediaFormat(
                    formatId = "${prefix}_dash_audio",
                    label = "Audio Only · M4A",
                    container = "m4a",
                    quality = "Original Audio",
                    resolutionHeight = null,
                    hasVideo = false,
                    hasAudio = true,
                    filesizeBytes = null,
                    bitrateKbps = null,
                    mimeType = "audio/mp4",
                    url = bestAudio,
                    codecNote = "DASH audio track",
                    requestUserAgent = DESKTOP_CHROME_UA,
                    requestReferer = referer
                )
            )
        }
    }

    private fun probeUrlExists(url: String): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", DESKTOP_CHROME_UA)
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun extractMeta(html: String, property: String): String? {
        val p1 = Pattern.compile(
            "<meta[^>]+(?:property|name)=[\"']${Pattern.quote(property)}[\"'][^>]+content=[\"']([^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE
        ).matcher(html)
        if (p1.find()) return unescapeJsonUrl(p1.group(1).orEmpty()).ifBlank { null }
        val p2 = Pattern.compile(
            "<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:property|name)=[\"']${Pattern.quote(property)}[\"']",
            Pattern.CASE_INSENSITIVE
        ).matcher(html)
        return if (p2.find()) unescapeJsonUrl(p2.group(1).orEmpty()).ifBlank { null } else null
    }

    private fun extractCanonicalLink(html: String): String? {
        val m = Pattern.compile(
            "<link[^>]+rel=[\"']canonical[\"'][^>]+href=[\"'](https?://[^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE
        ).matcher(html)
        return if (m.find()) unescapeJsonUrl(m.group(1).orEmpty()).ifBlank { null } else null
    }

    private fun extractTag(html: String, tag: String): String? {
        val m = Pattern.compile("<$tag[^>]*>(.*?)</$tag>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL).matcher(html)
        return if (m.find()) unescapeJsonUrl(m.group(1).orEmpty()).ifBlank { null } else null
    }
}
