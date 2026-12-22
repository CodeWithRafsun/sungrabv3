package com.codesun.sungrab.core.engine

import com.codesun.sungrab.core.security.DiagnosticLogger
import com.codesun.sungrab.core.security.UrlValidator
import com.codesun.sungrab.domain.model.MediaFormat
import com.codesun.sungrab.domain.model.MediaInfo
import com.codesun.sungrab.domain.model.SubtitleTrack
import com.codesun.sungrab.domain.model.SupportedSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.regex.Pattern

/**
 * On-device media metadata, format, and caption extractor.
 * Performs real HTTPS requests directly from the device — no remote backend.
 */
class MediaExtractor(private val client: OkHttpClient) {

    private val socialExtractors = SocialPlatformExtractors(client)

    suspend fun extract(url: String, source: SupportedSource): Result<MediaInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val resolvedUrl = socialExtractors.resolveCanonicalUrl(url)
            val resolvedSource = (UrlValidator.validate(resolvedUrl) as? com.codesun.sungrab.domain.model.UrlValidationResult.Valid)
                ?.source ?: source
            DiagnosticLogger.log("ENGINE", "Analyzing ${resolvedSource.displayName} URL")
            when {
                UrlValidator.isDirectMediaUrl(resolvedUrl) -> extractDirectMedia(resolvedUrl)
                resolvedSource == SupportedSource.YOUTUBE -> extractYouTube(resolvedUrl)
                resolvedSource == SupportedSource.FACEBOOK -> socialExtractors.extractFacebook(resolvedUrl)
                resolvedSource == SupportedSource.INSTAGRAM -> socialExtractors.extractInstagram(resolvedUrl)
                resolvedSource == SupportedSource.TIKTOK -> socialExtractors.extractTikTok(resolvedUrl)
                resolvedSource == SupportedSource.X_TWITTER -> socialExtractors.extractXTwitter(resolvedUrl)
                resolvedSource == SupportedSource.REDDIT -> socialExtractors.extractReddit(resolvedUrl)
                resolvedSource == SupportedSource.PINTEREST -> socialExtractors.extractPinterest(resolvedUrl)
                resolvedSource == SupportedSource.THREADS -> socialExtractors.extractThreads(resolvedUrl)
                resolvedSource == SupportedSource.VIMEO -> extractVimeo(resolvedUrl)
                resolvedSource == SupportedSource.DAILYMOTION -> extractDailymotion(resolvedUrl)
                resolvedSource == SupportedSource.SOUNDCLOUD -> extractSoundCloud(resolvedUrl)
                else -> extractGenericPage(resolvedUrl, resolvedSource)
            }
        }
    }

    private fun extractDirectMedia(url: String): MediaInfo {
        val request = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", SubtitleManager.USER_AGENT)
            .build()

        var contentType = ""
        var contentLength: Long? = null
        var supportsRanges = false

        runCatching {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 405) {
                    error("Source returned HTTP ${resp.code}. Verify the URL is publicly accessible.")
                }
                contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                contentLength = resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0 }
                supportsRanges = resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
            }
        }.onFailure { err ->
            // Fallback probe for servers that disallow HEAD
            val getProbe = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-1")
                .header("User-Agent", SubtitleManager.USER_AGENT)
                .build()
            client.newCall(getProbe).execute().use { resp ->
                if (!resp.isSuccessful) throw err
                contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                val rangeHeader = resp.header("Content-Range")
                contentLength = rangeHeader?.substringAfter('/')?.toLongOrNull()
                    ?: resp.header("Content-Length")?.toLongOrNull()
                supportsRanges = resp.code == 206
            }
        }

        val uri = URI(url)
        val rawName = uri.path.substringAfterLast('/').ifBlank { "media_file" }
        val ext = rawName.substringAfterLast('.', "mp4").lowercase(Locale.ROOT)
        val isAudio = ext in setOf("mp3", "m4a", "opus", "ogg", "wav", "flac", "aac") || contentType.startsWith("audio/")
        val isHls = ext == "m3u8"
        val cleanTitle = rawName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
            .ifBlank { "Direct Media Stream" }

        val format = MediaFormat(
            formatId = "direct_$ext",
            label = if (isAudio) "Direct Audio (${ext.uppercase(Locale.ROOT)})" else "Direct Video (${ext.uppercase(Locale.ROOT)})",
            container = ext,
            quality = if (isAudio) "Original Audio" else "Original Source",
            resolutionHeight = null,
            hasVideo = !isAudio,
            hasAudio = true,
            filesizeBytes = contentLength,
            bitrateKbps = null,
            mimeType = contentType.ifBlank { if (isAudio) "audio/$ext" else "video/$ext" },
            url = if (isHls) null else url,
            requiresMerge = false,
            requiresConversion = false,
            isCiphered = isHls,
            codecNote = if (supportsRanges) "Resumable HTTP Range stream" else "Direct HTTP stream"
        )

        return MediaInfo(
            id = UUID.randomUUID().toString(),
            sourceUrl = url,
            title = cleanTitle,
            description = "Direct media resource hosted on ${uri.host}. Ready for native on-device download.",
            uploader = uri.host ?: "Direct Host",
            durationSeconds = null,
            uploadDate = null,
            viewCount = null,
            thumbnailUrl = null,
            sourceName = "Direct Media",
            sourceType = SupportedSource.DIRECT_MEDIA,
            formats = listOf(format),
            subtitles = emptyList(),
            transcripts = emptyList(),
            engineNote = if (isHls) {
                "HLS (.m3u8) playlist detected. Segment merging requires a local FFmpeg module."
            } else {
                "Direct unencrypted stream ready for native download."
            }
        )
    }

    private fun extractYouTube(url: String): MediaInfo {
        val videoId = UrlValidator.extractYouTubeVideoId(url)
        val playlistId = UrlValidator.extractYouTubePlaylistId(url)
        val encoded = URLEncoder.encode(url, "UTF-8")

        // 1. Fetch reliable metadata from YouTube oEmbed
        var title = "YouTube Video"
        var uploader = "YouTube Creator"
        var thumbUrl: String? = videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

        runCatching {
            val oembedReq = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                .header("User-Agent", SubtitleManager.USER_AGENT)
                .build()
            client.newCall(oembedReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    title = json.optString("title", title)
                    uploader = json.optString("author_name", uploader)
                    thumbUrl = json.optString("thumbnail_url", thumbUrl ?: "")
                        .ifBlank { thumbUrl }
                }
            }
        }

        var description = ""
        var durationSeconds: Long? = null
        var viewCount: Long? = null
        var uploadDate: String? = null
        val formats = mutableListOf<MediaFormat>()
        val subtitles = mutableListOf<SubtitleTrack>()
        var hasCipheredFormats = false
        var playabilityNote: String? = null

        // 2. Query YouTube InnerTube Player API using mobile clients that expose direct stream URLs
        if (videoId != null) {
            val clients = listOf(
                InnerTubeClient(
                    clientName = "ANDROID_VR",
                    clientVersion = "1.60.19",
                    userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                    clientId = "28",
                    deviceMake = "Oculus",
                    deviceModel = "Quest 3",
                    osName = "Android",
                    osVersion = "12L",
                    androidSdk = 32
                ),
                InnerTubeClient(
                    clientName = "IOS",
                    clientVersion = "20.10.4",
                    userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                    clientId = "5",
                    deviceMake = "Apple",
                    deviceModel = "iPhone16,2",
                    osName = "iPhone",
                    osVersion = "18.3.2.22D82",
                    androidSdk = null
                ),
                InnerTubeClient(
                    clientName = "ANDROID",
                    clientVersion = "20.10.38",
                    userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
                    clientId = "3",
                    deviceMake = "Google",
                    deviceModel = "Pixel 8",
                    osName = "Android",
                    osVersion = "14",
                    androidSdk = 34
                )
            )

            for (profile in clients) {
                if (formats.any { !it.url.isNullOrBlank() && it.hasVideo }) break
                runCatching {
                    val root = fetchInnerTubePlayer(videoId, profile) ?: return@runCatching
                    val playability = root.optJSONObject("playabilityStatus")
                    val status = playability?.optString("status").orEmpty()
                    if (status.isNotBlank() && !status.equals("OK", ignoreCase = true)) {
                        playabilityNote = playability?.optString("reason")?.ifBlank { null }
                            ?: "Source status: $status"
                        return@runCatching
                    }

                    val details = root.optJSONObject("videoDetails")
                    if (details != null) {
                        title = details.optString("title", title).ifBlank { title }
                        uploader = details.optString("author", uploader).ifBlank { uploader }
                        if (description.isBlank()) {
                            description = details.optString("shortDescription", "")
                        }
                        durationSeconds = durationSeconds ?: details.optString("lengthSeconds").toLongOrNull()
                        viewCount = viewCount ?: details.optString("viewCount").toLongOrNull()
                        val thumbs = details.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                        if (thumbs != null && thumbs.length() > 0) {
                            thumbUrl = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url") ?: thumbUrl
                        }
                    }

                    if (subtitles.isEmpty()) {
                        parseCaptionTracks(root, subtitles)
                    }

                    val streaming = root.optJSONObject("streamingData")
                    val parsedThisClient = mutableListOf<MediaFormat>()
                    streaming?.optJSONArray("formats")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val fmt = arr.optJSONObject(i) ?: continue
                            parseYouTubeFormat(fmt, isAdaptive = false, userAgent = profile.userAgent)?.let {
                                if (it.isCiphered) hasCipheredFormats = true
                                parsedThisClient.add(it)
                            }
                        }
                    }
                    streaming?.optJSONArray("adaptiveFormats")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val fmt = arr.optJSONObject(i) ?: continue
                            parseYouTubeFormat(fmt, isAdaptive = true, userAgent = profile.userAgent)?.let {
                                if (it.isCiphered) hasCipheredFormats = true
                                parsedThisClient.add(it)
                            }
                        }
                    }

                    if (parsedThisClient.any { !it.url.isNullOrBlank() }) {
                        DiagnosticLogger.log("ENGINE", "InnerTube ${profile.clientName} returned ${parsedThisClient.count { it.url != null }} direct streams")
                        formats.addAll(parsedThisClient)
                    }
                }.onFailure {
                    DiagnosticLogger.log("ERROR", "InnerTube ${profile.clientName} error: ${it.message}")
                }
            }
        }

        // 3. Fallback to watch page HTML if metadata/subtitles/streams are still missing
        if (formats.none { !it.url.isNullOrBlank() } || subtitles.isEmpty() || description.isBlank() || uploadDate == null) {
            val watchUrl = if (videoId != null) "https://www.youtube.com/watch?v=$videoId&hl=en" else url
            runCatching {
                val pageReq = Request.Builder()
                    .url(watchUrl)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .build()
                client.newCall(pageReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val html = resp.body?.string().orEmpty()
                        val playerJson = extractBalancedJson(html, "ytInitialPlayerResponse = ")
                            ?: extractBalancedJson(html, "var ytInitialPlayerResponse = ")
                        if (playerJson != null) {
                            val root = JSONObject(playerJson)
                            val details = root.optJSONObject("videoDetails")
                            if (details != null) {
                                title = details.optString("title", title).ifBlank { title }
                                uploader = details.optString("author", uploader).ifBlank { uploader }
                                if (description.isBlank()) {
                                    description = details.optString("shortDescription", "")
                                }
                                durationSeconds = durationSeconds ?: details.optString("lengthSeconds").toLongOrNull()
                                viewCount = viewCount ?: details.optString("viewCount").toLongOrNull()
                                val thumbs = details.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                                if (thumbs != null && thumbs.length() > 0) {
                                    thumbUrl = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url") ?: thumbUrl
                                }
                            }
                            val microformat = root.optJSONObject("microformat")
                                ?.optJSONObject("playerMicroformatRenderer")
                            if (microformat != null && uploadDate == null) {
                                uploadDate = microformat.optString("publishDate").ifBlank {
                                    microformat.optString("uploadDate").ifBlank { null }
                                }
                            }
                            if (subtitles.isEmpty()) {
                                parseCaptionTracks(root, subtitles)
                            }
                            if (formats.isEmpty()) {
                                val streaming = root.optJSONObject("streamingData")
                                streaming?.optJSONArray("formats")?.let { arr ->
                                    for (i in 0 until arr.length()) {
                                        val fmt = arr.optJSONObject(i) ?: continue
                                        parseYouTubeFormat(fmt, isAdaptive = false, userAgent = null)?.let {
                                            if (it.isCiphered) hasCipheredFormats = true
                                            formats.add(it)
                                        }
                                    }
                                }
                                streaming?.optJSONArray("adaptiveFormats")?.let { arr ->
                                    for (i in 0 until arr.length()) {
                                        val fmt = arr.optJSONObject(i) ?: continue
                                        parseYouTubeFormat(fmt, isAdaptive = true, userAgent = null)?.let {
                                            if (it.isCiphered) hasCipheredFormats = true
                                            formats.add(it)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }.onFailure {
                DiagnosticLogger.log("ERROR", "YouTube page parse fallback: ${it.message}")
            }
        }

        // 4. Pair best direct M4A/OPUS audio track (same client User-Agent when available) with adaptive video-only streams
        val enrichedFormats = formats.map { fmt ->
            if (fmt.hasVideo && !fmt.hasAudio && !fmt.url.isNullOrBlank()) {
                val sameClientAudio = formats.filter {
                    !it.hasVideo && it.hasAudio && !it.url.isNullOrBlank() &&
                        (fmt.requestUserAgent == null || it.requestUserAgent == fmt.requestUserAgent)
                }
                val fallbackAudio = formats.filter {
                    !it.hasVideo && it.hasAudio && !it.url.isNullOrBlank()
                }
                val pool = sameClientAudio.ifEmpty { fallbackAudio }
                val bestM4a = pool.filter { it.container == "m4a" }.maxByOrNull { it.bitrateKbps ?: 0 }
                val bestWebm = pool.filter { it.container == "webm" || it.container == "opus" }.maxByOrNull { it.bitrateKbps ?: 0 }
                val matchingAudio = when (fmt.container) {
                    "mp4" -> bestM4a
                    "webm" -> bestWebm
                    else -> bestM4a ?: bestWebm
                }
                if (matchingAudio != null) {
                    val combinedSize = if (fmt.filesizeBytes != null && matchingAudio.filesizeBytes != null) {
                        fmt.filesizeBytes + matchingAudio.filesizeBytes
                    } else {
                        fmt.filesizeBytes
                    }
                    fmt.copy(
                        secondaryAudioUrl = matchingAudio.url,
                        secondaryAudioSizeBytes = matchingAudio.filesizeBytes,
                        filesizeBytes = combinedSize
                    )
                } else {
                    fmt
                }
            } else {
                fmt
            }
        }

        // Sort H.264 (avc1) MP4 streams before av01/vp9 so distinctBy keeps the most MediaMuxer-compatible track per resolution
        val sortedFormats = enrichedFormats
            .sortedWith(
                compareByDescending<MediaFormat> { !it.url.isNullOrBlank() }
                    .thenByDescending { it.hasVideo && it.hasAudio }
                    .thenByDescending { it.secondaryAudioUrl != null }
                    .thenByDescending { it.container == "mp4" && it.codecNote.orEmpty().contains("avc1", ignoreCase = true) }
                    .thenByDescending { it.resolutionHeight ?: 0 }
                    .thenByDescending { it.bitrateKbps ?: 0 }
            )
            .distinctBy { "${it.hasVideo}-${it.hasAudio}-${it.container}-${it.quality}-${it.url != null}" }
            .sortedWith(
                compareByDescending<MediaFormat> { !it.url.isNullOrBlank() }
                    .thenByDescending { it.hasVideo && it.hasAudio }
                    .thenByDescending { it.secondaryAudioUrl != null }
                    .thenByDescending { it.resolutionHeight ?: 0 }
                    .thenByDescending { it.bitrateKbps ?: 0 }
            )

        val directCount = sortedFormats.count { !it.url.isNullOrBlank() }
        val muxableCount = sortedFormats.count { !it.url.isNullOrBlank() && it.secondaryAudioUrl != null }
        val engineNote = when {
            directCount > 0 && muxableCount > 0 ->
                "Ready to download: $directCount direct stream(s) found. HD MP4 qualities auto-merge video + audio natively on your device."
            directCount > 0 ->
                "Ready to download: $directCount direct stream(s) found on-device."
            !playabilityNote.isNullOrBlank() ->
                playabilityNote
            hasCipheredFormats ->
                "This source currently serves signature-protected adaptive streams. Subtitles, transcripts, and metadata can still be saved directly, or open the original URL."
            else ->
                "Stream metadata extracted, but YouTube did not expose direct playable stream URLs for this request/network."
        }

        return MediaInfo(
            id = videoId ?: UUID.randomUUID().toString(),
            sourceUrl = url,
            title = title,
            description = description.ifBlank { "No description provided by source." },
            uploader = uploader,
            durationSeconds = durationSeconds,
            uploadDate = uploadDate,
            viewCount = viewCount,
            thumbnailUrl = thumbUrl,
            sourceName = "YouTube",
            sourceType = SupportedSource.YOUTUBE,
            isPlaylist = playlistId != null,
            playlistTitle = if (playlistId != null) "Linked Playlist ($playlistId)" else null,
            formats = sortedFormats,
            subtitles = subtitles,
            transcripts = subtitles.map { it.copy(formatExt = "txt") },
            engineNote = engineNote
        )
    }

    private data class InnerTubeClient(
        val clientName: String,
        val clientVersion: String,
        val userAgent: String,
        val clientId: String,
        val deviceMake: String,
        val deviceModel: String,
        val osName: String,
        val osVersion: String,
        val androidSdk: Int?
    )

    private fun fetchInnerTubePlayer(videoId: String, profile: InnerTubeClient): JSONObject? {
        val clientJson = JSONObject().apply {
            put("clientName", profile.clientName)
            put("clientVersion", profile.clientVersion)
            put("hl", "en")
            put("gl", "US")
            put("deviceMake", profile.deviceMake)
            put("deviceModel", profile.deviceModel)
            put("osName", profile.osName)
            put("osVersion", profile.osVersion)
            if (profile.androidSdk != null) put("androidSdkVersion", profile.androidSdk)
        }
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("context", JSONObject().put("client", clientJson))
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(body)
            .header("User-Agent", profile.userAgent)
            .header("X-YouTube-Client-Name", profile.clientId)
            .header("X-YouTube-Client-Version", profile.clientVersion)
            .header("Content-Type", "application/json")
            .build()

        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) null else JSONObject(raw)
        }
    }

    private fun parseCaptionTracks(root: JSONObject, out: MutableList<SubtitleTrack>) {
        val captionTracks = root.optJSONObject("captions")
            ?.optJSONObject("playerCaptionsTracklistRenderer")
            ?.optJSONArray("captionTracks") ?: return
        for (i in 0 until captionTracks.length()) {
            val track = captionTracks.optJSONObject(i) ?: continue
            val baseUrl = track.optString("baseUrl").ifBlank { continue }
            val langCode = track.optString("languageCode", "en")
            val kind = track.optString("kind", "")
            val isAuto = kind.equals("asr", ignoreCase = true)
            val nameObj = track.optJSONObject("name")
            val langName = nameObj?.optString("simpleText")?.ifBlank { null }
                ?: nameObj?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
                ?: langCode.uppercase(Locale.ROOT)
            out.add(
                SubtitleTrack(
                    languageCode = langCode,
                    languageName = langName,
                    isAutoGenerated = isAuto,
                    url = baseUrl,
                    formatExt = "vtt"
                )
            )
        }
    }

    private fun parseYouTubeFormat(fmt: JSONObject, isAdaptive: Boolean, userAgent: String?): MediaFormat? {
        val itag = fmt.optInt("itag", 0).toString()
        val mimeRaw = fmt.optString("mimeType", "")
        if (mimeRaw.isBlank()) return null
        val mimeType = mimeRaw.substringBefore(';').trim().lowercase(Locale.ROOT)
        val codecs = mimeRaw.substringAfter("codecs=", "").trim('"', ' ')
        val isVideo = mimeType.startsWith("video/")
        val isAudio = mimeType.startsWith("audio/")
        val container = when {
            mimeType.contains("mp4") && isVideo -> "mp4"
            mimeType.contains("mp4") && isAudio -> "m4a"
            mimeType.contains("webm") -> "webm"
            mimeType.contains("opus") -> "opus"
            else -> mimeType.substringAfter('/', "mp4")
        }
        val height = fmt.optInt("height", 0).takeIf { it > 0 }
        val qualityLabel = fmt.optString("qualityLabel").ifBlank {
            when {
                height != null && height >= 2160 -> "4K (${height}p)"
                height != null && height >= 1440 -> "2K (${height}p)"
                height != null -> "${height}p"
                isAudio -> "${fmt.optInt("bitrate", 0) / 1000} kbps"
                else -> "Standard"
            }
        }
        val directUrl = fmt.optString("url").ifBlank { null }
        val isCiphered = directUrl == null && (fmt.has("signatureCipher") || fmt.has("cipher"))
        val sizeBytes = fmt.optString("contentLength").toLongOrNull()?.takeIf { it > 0 }
        val bitrateKbps = (fmt.optInt("bitrate", 0) / 1000).takeIf { it > 0 }

        return MediaFormat(
            formatId = itag,
            label = "$qualityLabel · ${container.uppercase(Locale.ROOT)}",
            container = container,
            quality = qualityLabel,
            resolutionHeight = height,
            hasVideo = isVideo,
            hasAudio = isAudio || !isAdaptive,
            filesizeBytes = sizeBytes,
            bitrateKbps = bitrateKbps,
            mimeType = mimeType,
            url = directUrl,
            requiresMerge = isAdaptive && isVideo,
            requiresConversion = false,
            isCiphered = isCiphered,
            codecNote = codecs.ifBlank { null },
            requestUserAgent = userAgent
        )
    }

    private fun extractVimeo(url: String): MediaInfo {
        val encoded = URLEncoder.encode(url, "UTF-8")
        var title = "Vimeo Video"
        var uploader = "Vimeo Creator"
        var desc = ""
        var duration: Long? = null
        var thumb: String? = null
        var uploadDate: String? = null
        var videoId: String? = Regex("vimeo\\.com/(?:video/)?(\\d+)").find(url)?.groupValues?.getOrNull(1)
        var height: Int? = null

        runCatching {
            val req = Request.Builder()
                .url("https://vimeo.com/api/oembed.json?url=$encoded")
                .header("User-Agent", SubtitleManager.USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Vimeo returned HTTP ${resp.code}.")
                val json = JSONObject(resp.body?.string().orEmpty())
                title = json.optString("title", title)
                uploader = json.optString("author_name", uploader)
                desc = json.optString("description", "")
                duration = json.optLong("duration", 0L).takeIf { it > 0 }
                thumb = json.optString("thumbnail_url").ifBlank { null }
                uploadDate = json.optString("upload_date").ifBlank { null }
                height = json.optInt("height", 0).takeIf { it > 0 }
                if (videoId == null) {
                    videoId = json.optString("video_id").ifBlank { null }
                }
            }
        }

        val formats = mutableListOf<MediaFormat>()
        if (!videoId.isNullOrBlank()) {
            runCatching {
                val cfgReq = Request.Builder()
                    .url("https://player.vimeo.com/video/$videoId/config")
                    .header("User-Agent", SubtitleManager.USER_AGENT)
                    .header("Referer", "https://vimeo.com/")
                    .build()
                client.newCall(cfgReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val cfg = JSONObject(resp.body?.string().orEmpty())
                        val progressive = cfg.optJSONObject("request")
                            ?.optJSONObject("files")
                            ?.optJSONArray("progressive")
                        if (progressive != null) {
                            for (i in 0 until progressive.length()) {
                                val item = progressive.optJSONObject(i) ?: continue
                                val directUrl = item.optString("url").ifBlank { continue }
                                val h = item.optInt("height", 0).takeIf { it > 0 }
                                val q = item.optString("quality").ifBlank { h?.let { "${it}p" } ?: "MP4" }
                                val fps = item.optInt("fps", 0).takeIf { it > 0 }
                                formats.add(
                                    MediaFormat(
                                        formatId = "vimeo_${item.optInt("id", i)}",
                                        label = "$q · MP4",
                                        container = "mp4",
                                        quality = q,
                                        resolutionHeight = h,
                                        hasVideo = true,
                                        hasAudio = true,
                                        filesizeBytes = null,
                                        bitrateKbps = null,
                                        mimeType = item.optString("mime", "video/mp4"),
                                        url = directUrl,
                                        codecNote = fps?.let { "${it}fps · progressive" } ?: "Progressive MP4",
                                        requestUserAgent = SubtitleManager.USER_AGENT
                                    )
                                )
                            }
                        }
                        if (thumb == null) {
                            thumb = cfg.optJSONObject("video")?.optJSONObject("thumbs")?.optString("base")?.ifBlank { null }
                        }
                    }
                }
            }.onFailure {
                DiagnosticLogger.log("ERROR", "Vimeo player config failed: ${it.message}")
            }
        }

        val sorted = formats.sortedByDescending { it.resolutionHeight ?: 0 }
        val finalFormats = if (sorted.isNotEmpty()) {
            sorted
        } else {
            listOf(
                MediaFormat(
                    formatId = "vimeo_meta",
                    label = "${height?.let { "${it}p" } ?: "Source"} · MP4",
                    container = "mp4",
                    quality = height?.let { "${it}p" } ?: "Source",
                    resolutionHeight = height,
                    hasVideo = true,
                    hasAudio = true,
                    filesizeBytes = null,
                    bitrateKbps = null,
                    mimeType = "video/mp4",
                    url = null,
                    isCiphered = true,
                    codecNote = "Restricted or private Vimeo player"
                )
            )
        }

        return MediaInfo(
            id = videoId ?: UUID.randomUUID().toString(),
            sourceUrl = url,
            title = title,
            description = desc.ifBlank { "Vimeo video metadata loaded directly on-device." },
            uploader = uploader,
            durationSeconds = duration,
            uploadDate = uploadDate,
            viewCount = null,
            thumbnailUrl = thumb,
            sourceName = "Vimeo",
            sourceType = SupportedSource.VIMEO,
            formats = finalFormats,
            subtitles = emptyList(),
            transcripts = emptyList(),
            engineNote = if (sorted.isNotEmpty()) {
                "Ready to download: ${sorted.size} progressive Vimeo MP4 stream(s) found."
            } else {
                "Vimeo did not expose progressive MP4 streams for this video (it may be private, domain-locked, or HLS-only)."
            }
        )
    }

    private fun extractReddit(url: String): MediaInfo {
        val cleanUrl = url.substringBefore('?').trimEnd('/')
        val jsonUrl = if (cleanUrl.endsWith(".json")) cleanUrl else "$cleanUrl.json"
        val req = Request.Builder()
            .url(jsonUrl)
            .header("User-Agent", "android:com.aistudio.sungrab.cdsunx:1.0.0 (by /u/sungrab_app)")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return extractGenericPage(url, SupportedSource.REDDIT)
            }
            val raw = resp.body?.string().orEmpty().trim()
            val arr = if (raw.startsWith("[")) org.json.JSONArray(raw) else null
            val post = arr?.optJSONObject(0)
                ?.optJSONObject("data")
                ?.optJSONArray("children")
                ?.optJSONObject(0)
                ?.optJSONObject("data")
                ?: return extractGenericPage(url, SupportedSource.REDDIT)

            val title = post.optString("title", "Reddit Video")
            val author = "r/${post.optString("subreddit", "reddit")}"
            val desc = post.optString("selftext", "")
            val thumb = post.optString("thumbnail").takeIf { it.startsWith("http") }
            val redditVideo = post.optJSONObject("secure_media")?.optJSONObject("reddit_video")
                ?: post.optJSONObject("media")?.optJSONObject("reddit_video")
                ?: post.optJSONArray("crosspost_parent_list")?.optJSONObject(0)
                    ?.optJSONObject("secure_media")?.optJSONObject("reddit_video")

            val formats = mutableListOf<MediaFormat>()
            var duration: Long? = null
            if (redditVideo != null) {
                val fallbackUrl = redditVideo.optString("fallback_url").ifBlank { null }
                val h = redditVideo.optInt("height", 0).takeIf { it > 0 }
                duration = redditVideo.optLong("duration", 0L).takeIf { it > 0 }
                if (fallbackUrl != null) {
                    val base = fallbackUrl.substringBefore("DASH_")
                    val audioCandidates = listOf(
                        "${base}DASH_AUDIO_128.mp4",
                        "${base}DASH_AUDIO_64.mp4",
                        "${base}DASH_audio.mp4"
                    )
                    val audioUrl = audioCandidates.firstOrNull { candidate -> probeUrlExists(candidate) }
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
                            requestUserAgent = SubtitleManager.USER_AGENT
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
                                requestUserAgent = SubtitleManager.USER_AGENT
                            )
                        )
                    }
                }
            }

            if (formats.isEmpty()) {
                return extractGenericPage(url, SupportedSource.REDDIT)
            }

            return MediaInfo(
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
    }

    private fun extractDailymotion(url: String): MediaInfo {
        val videoId = Regex("dailymotion\\.com/video/([a-zA-Z0-9]+)").find(url)?.groupValues?.getOrNull(1)
            ?: Regex("dai\\.ly/([a-zA-Z0-9]+)").find(url)?.groupValues?.getOrNull(1)
            ?: return extractGenericPage(url, SupportedSource.DAILYMOTION)

        val req = Request.Builder()
            .url("https://www.dailymotion.com/player/metadata/video/$videoId")
            .header("User-Agent", SubtitleManager.USER_AGENT)
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return extractGenericPage(url, SupportedSource.DAILYMOTION)
            val json = JSONObject(resp.body?.string().orEmpty())
            val title = json.optString("title", "Dailymotion Video")
            val owner = json.optJSONObject("owner")?.optString("screenname", "Dailymotion") ?: "Dailymotion"
            val duration = json.optLong("duration", 0L).takeIf { it > 0 }
            val thumb = json.optJSONObject("posters")?.optString("720")?.ifBlank { null }
                ?: json.optJSONObject("posters")?.optString("480")?.ifBlank { null }

            val formats = mutableListOf<MediaFormat>()
            val qualities = json.optJSONObject("qualities")
            qualities?.keys()?.forEach { key ->
                val arr = qualities.optJSONArray(key) ?: return@forEach
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val type = item.optString("type").lowercase(Locale.ROOT)
                    val streamUrl = item.optString("url").ifBlank { continue }
                    if (type.contains("mp4")) {
                        val h = key.toIntOrNull()
                        formats.add(
                            MediaFormat(
                                formatId = "dm_$key",
                                label = "${if (h != null) "${h}p" else key} · MP4",
                                container = "mp4",
                                quality = if (h != null) "${h}p" else key,
                                resolutionHeight = h,
                                hasVideo = true,
                                hasAudio = true,
                                filesizeBytes = null,
                                bitrateKbps = null,
                                mimeType = "video/mp4",
                                url = streamUrl,
                                codecNote = "Direct MP4",
                                requestUserAgent = SubtitleManager.USER_AGENT
                            )
                        )
                    }
                }
            }
            val sorted = formats.distinctBy { it.quality }.sortedByDescending { it.resolutionHeight ?: 0 }
            return MediaInfo(
                id = videoId,
                sourceUrl = url,
                title = title,
                description = "Dailymotion video metadata loaded from public player API.",
                uploader = owner,
                durationSeconds = duration,
                uploadDate = null,
                viewCount = null,
                thumbnailUrl = thumb,
                sourceName = "Dailymotion",
                sourceType = SupportedSource.DAILYMOTION,
                formats = sorted,
                subtitles = emptyList(),
                transcripts = emptyList(),
                engineNote = if (sorted.isNotEmpty()) {
                    "Ready to download: ${sorted.size} direct Dailymotion MP4 stream(s) found."
                } else {
                    "Dailymotion returned HLS-only streams for this video. Segment merging is not yet exposed as MP4."
                }
            )
        }
    }

    private fun extractXTwitter(url: String): MediaInfo {
        val tweetId = Regex("/status/(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: return extractGenericPage(url, SupportedSource.X_TWITTER)

        val req = Request.Builder()
            .url("https://cdn.syndication.twimg.com/tweet-result?id=$tweetId&token=0")
            .header("User-Agent", SubtitleManager.USER_AGENT)
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return extractGenericPage(url, SupportedSource.X_TWITTER)
            val json = JSONObject(resp.body?.string().orEmpty())
            val text = json.optString("text", "X / Twitter Post").take(120)
            val user = json.optJSONObject("user")?.optString("name", "X User") ?: "X User"
            val handle = json.optJSONObject("user")?.optString("screen_name").orEmpty()
            val uploader = if (handle.isNotBlank()) "$user (@$handle)" else user

            val formats = mutableListOf<MediaFormat>()
            var thumb: String? = null
            val mediaDetails = json.optJSONArray("mediaDetails")
            if (mediaDetails != null) {
                for (i in 0 until mediaDetails.length()) {
                    val media = mediaDetails.optJSONObject(i) ?: continue
                    if (thumb == null) thumb = media.optString("media_url_https").ifBlank { null }
                    val variants = media.optJSONObject("video_info")?.optJSONArray("variants") ?: continue
                    for (j in 0 until variants.length()) {
                        val v = variants.optJSONObject(j) ?: continue
                        val contentType = v.optString("content_type")
                        val vUrl = v.optString("url").ifBlank { continue }
                        if (contentType.equals("video/mp4", ignoreCase = true)) {
                            val bitrate = (v.optInt("bitrate", 0) / 1000).takeIf { it > 0 }
                            val resMatch = Regex("/(\\d+)x(\\d+)/").find(vUrl)
                            val h = resMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
                            val quality = h?.let { "${it}p" } ?: bitrate?.let { "${it} kbps" } ?: "MP4"
                            formats.add(
                                MediaFormat(
                                    formatId = "x_${i}_${j}",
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
                                    requestUserAgent = SubtitleManager.USER_AGENT
                                )
                            )
                        }
                    }
                }
            }

            val sorted = formats.sortedWith(
                compareByDescending<MediaFormat> { it.resolutionHeight ?: 0 }
                    .thenByDescending { it.bitrateKbps ?: 0 }
            )
            return MediaInfo(
                id = tweetId,
                sourceUrl = url,
                title = text.ifBlank { "X Post" },
                description = json.optString("text", ""),
                uploader = uploader,
                durationSeconds = null,
                uploadDate = json.optString("created_at").take(10).ifBlank { null },
                viewCount = null,
                thumbnailUrl = thumb,
                sourceName = "X / Twitter",
                sourceType = SupportedSource.X_TWITTER,
                formats = sorted,
                subtitles = emptyList(),
                transcripts = emptyList(),
                engineNote = if (sorted.isNotEmpty()) {
                    "Ready to download: ${sorted.size} direct MP4 quality option(s) found."
                } else {
                    "No downloadable video was found in this post (it may be an image, text-only, or protected)."
                }
            )
        }
    }

    private fun extractSoundCloud(url: String): MediaInfo {
        val encoded = URLEncoder.encode(url, "UTF-8")
        var title = "SoundCloud Audio"
        var uploader = "SoundCloud Artist"
        var desc = ""
        var thumb: String? = null
        runCatching {
            val oembed = Request.Builder()
                .url("https://soundcloud.com/oembed?url=$encoded&format=json")
                .header("User-Agent", SubtitleManager.USER_AGENT)
                .build()
            client.newCall(oembed).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    title = json.optString("title", title)
                    uploader = json.optString("author_name", uploader)
                    desc = json.optString("description", "")
                    thumb = json.optString("thumbnail_url").ifBlank { null }
                }
            }
        }
        return MediaInfo(
            id = UUID.randomUUID().toString(),
            sourceUrl = url,
            title = title,
            description = desc.ifBlank { "SoundCloud track metadata loaded from public oEmbed." },
            uploader = uploader,
            durationSeconds = null,
            uploadDate = null,
            viewCount = null,
            thumbnailUrl = thumb,
            sourceName = "SoundCloud",
            sourceType = SupportedSource.SOUNDCLOUD,
            formats = emptyList(),
            subtitles = emptyList(),
            transcripts = emptyList(),
            engineNote = "SoundCloud serves authenticated HLS/client-id streams. Direct MP3 links are only downloadable when exposed publicly."
        )
    }

    private fun probeUrlExists(url: String): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", SubtitleManager.USER_AGENT)
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun extractGenericPage(url: String, source: SupportedSource): MediaInfo {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", SubtitleManager.USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("The website returned HTTP ${resp.code}. Check that the link is public.")
            }
            val html = resp.body?.string().orEmpty()
            val title = extractMeta(html, "og:title")
                ?: extractMeta(html, "twitter:title")
                ?: extractTag(html, "title")
                ?: source.displayName
            val description = extractMeta(html, "og:description")
                ?: extractMeta(html, "description")
                ?: ""
            val thumbnail = extractMeta(html, "og:image")
                ?: extractMeta(html, "twitter:image")
            val ogVideo = extractMeta(html, "og:video:secure_url")
                ?: extractMeta(html, "og:video:url")
                ?: extractMeta(html, "og:video")
            val ogAudio = extractMeta(html, "og:audio:secure_url")
                ?: extractMeta(html, "og:audio")
            val html5MediaList = extractAllMediaSrc(html)
            val jsonLdMedia = extractJsonLdContentUrl(html)
            val regexMedia = extractRegexDirectMediaUrl(html)

            val explicitMedia = listOfNotNull(ogVideo, ogAudio, jsonLdMedia) + html5MediaList
            val candidateList = (explicitMedia + listOfNotNull(regexMedia))
                .map { SocialPlatformExtractors.unescapeJsonUrl(it) }
                .filter { it.startsWith("http") }
                .filter { u ->
                    u in explicitMedia.map { SocialPlatformExtractors.unescapeJsonUrl(it) } ||
                        UrlValidator.isDirectMediaUrl(u)
                }
                .filterNot { it.contains("embed", ignoreCase = true) && !UrlValidator.isDirectMediaUrl(it) }
                .distinct()

            val host = runCatching { URI(url).host ?: source.displayName }.getOrDefault(source.displayName)
            val formats = candidateList.take(8).mapIndexed { idx, mediaUrl ->
                val rawExt = mediaUrl.substringAfterLast('.').substringBefore('?').lowercase(Locale.ROOT)
                val ext = if (rawExt in setOf("mp4", "m4v", "webm", "mkv", "mov", "mp3", "m4a", "opus", "wav", "ogg")) rawExt else "mp4"
                val isAudio = ext in setOf("mp3", "m4a", "opus", "wav", "ogg")
                MediaFormat(
                    formatId = "web_media_$idx",
                    label = "${if (isAudio) "Audio" else "Video"} · ${ext.uppercase(Locale.ROOT)}",
                    container = ext,
                    quality = "Original Source",
                    resolutionHeight = null,
                    hasVideo = !isAudio,
                    hasAudio = true,
                    filesizeBytes = null,
                    bitrateKbps = null,
                    mimeType = if (isAudio) "audio/$ext" else "video/$ext",
                    url = mediaUrl,
                    codecNote = "Direct embedded media",
                    requestUserAgent = SocialPlatformExtractors.DESKTOP_CHROME_UA,
                    requestReferer = url
                )
            }

            return MediaInfo(
                id = UUID.randomUUID().toString(),
                sourceUrl = url,
                title = title.trim(),
                description = description.trim().ifBlank { "No description exposed by this webpage." },
                uploader = host,
                durationSeconds = null,
                uploadDate = null,
                viewCount = null,
                thumbnailUrl = thumbnail,
                sourceName = host.removePrefix("www."),
                sourceType = source,
                formats = formats,
                subtitles = emptyList(),
                transcripts = emptyList(),
                engineNote = if (formats.isNotEmpty()) {
                    "Ready to download: found ${formats.size} direct embedded media stream(s) on this page."
                } else {
                    "No unencrypted direct video or audio stream was found in this page's metadata."
                }
            )
        }
    }

    private fun extractMeta(html: String, property: String): String? {
        val pattern = Pattern.compile(
            "<meta[^>]+(?:property|name)=[\"']${Pattern.quote(property)}[\"'][^>]+content=[\"']([^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = pattern.matcher(html)
        if (matcher.find()) return decode(matcher.group(1))
        val altPattern = Pattern.compile(
            "<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:property|name)=[\"']${Pattern.quote(property)}[\"']",
            Pattern.CASE_INSENSITIVE
        )
        val altMatcher = altPattern.matcher(html)
        return if (altMatcher.find()) decode(altMatcher.group(1)) else null
    }

    private fun extractTag(html: String, tag: String): String? {
        val pattern = Pattern.compile("<$tag[^>]*>(.*?)</$tag>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        val matcher = pattern.matcher(html)
        return if (matcher.find()) decode(matcher.group(1)) else null
    }

    private fun extractAllMediaSrc(html: String): List<String> {
        val pattern = Pattern.compile(
            "<(?:video|audio|source)[^>]+src=[\"'](https?://[^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = pattern.matcher(html)
        val out = mutableListOf<String>()
        while (matcher.find() && out.size < 8) {
            decode(matcher.group(1))?.let { out.add(it) }
        }
        return out
    }

    private fun extractJsonLdContentUrl(html: String): String? {
        val pattern = Pattern.compile("\"contentUrl\"\\s*:\\s*\"(https?://[^\"']+)\"", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(html)
        return if (matcher.find()) decode(matcher.group(1)) else null
    }

    private fun extractRegexDirectMediaUrl(html: String): String? {
        val pattern = Pattern.compile(
            "(https?://[^\"'\\s<>]+\\.(?:mp4|m4a|mp3|webm|wav|ogg)(?:\\?[^\"'\\s<>]*)?)",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = pattern.matcher(html)
        return if (matcher.find()) decode(matcher.group(1)) else null
    }

    private fun extractBalancedJson(source: String, marker: String): String? {
        val startMarker = source.indexOf(marker)
        if (startMarker < 0) return null
        val jsonStart = source.indexOf('{', startMarker + marker.length)
        if (jsonStart < 0) return null

        var depth = 0
        var inString = false
        var escape = false
        for (i in jsonStart until source.length) {
            val ch = source[i]
            if (escape) {
                escape = false
                continue
            }
            if (ch == '\\' && inString) {
                escape = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '{') depth++
                if (ch == '}') {
                    depth--
                    if (depth == 0) {
                        return source.substring(jsonStart, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun decode(raw: String?): String? {
        return raw?.replace("&amp;", "&")
            ?.replace("&quot;", "\"")
            ?.replace("&#39;", "'")
            ?.replace("&lt;", "<")
            ?.replace("&gt;", ">")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }
}
