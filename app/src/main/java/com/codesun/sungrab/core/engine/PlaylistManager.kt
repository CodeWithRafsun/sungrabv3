package com.codesun.sungrab.core.engine

import com.codesun.sungrab.core.security.UrlValidator
import com.codesun.sungrab.domain.model.PlaylistEntry
import com.codesun.sungrab.domain.model.PlaylistInfo
import com.codesun.sungrab.domain.model.UrlValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.UUID

/**
 * Extracts real YouTube public playlists via ytInitialData and processes bulk URL lists.
 */
class PlaylistManager(
    private val client: OkHttpClient,
    private val mediaExtractor: MediaExtractor
) {

    suspend fun analyzeInput(rawInput: String): Result<PlaylistInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val urls = UrlValidator.extractMultipleUrls(rawInput)
            if (urls.isEmpty()) {
                error("Paste a valid playlist URL or one or more media links (one per line).")
            }
            if (urls.size == 1 && UrlValidator.isPlaylistUrl(urls.first())) {
                val playlistId = UrlValidator.extractYouTubePlaylistId(urls.first())
                if (playlistId != null) {
                    return@runCatching extractYouTubePlaylist(urls.first(), playlistId)
                }
            }
            extractBulkUrls(urls)
        }
    }

    private fun extractYouTubePlaylist(url: String, playlistId: String): PlaylistInfo {
        val target = "https://www.youtube.com/playlist?list=$playlistId&hl=en"
        val req = Request.Builder()
            .url(target)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("Unable to fetch playlist (HTTP ${resp.code}). Confirm it is public or unlisted.")
            }
            val html = resp.body?.string().orEmpty()
            val marker = "var ytInitialData = "
            val jsonRaw = extractBalancedJson(html, marker)
                ?: extractBalancedJson(html, "ytInitialData = ")
                ?: error("Could not locate playlist entries on the page. It may be private or empty.")

            val root = JSONObject(jsonRaw)
            val title = root.optJSONObject("metadata")
                ?.optJSONObject("playlistMetadataRenderer")
                ?.optString("title")
                ?.ifBlank { "YouTube Playlist" }
                ?: "YouTube Playlist"

            val entries = mutableListOf<PlaylistEntry>()
            collectPlaylistRenderers(root, entries)

            val owner = entries.firstOrNull()?.uploader?.ifBlank { null } ?: "YouTube"
            val available = entries.count { it.isAvailable }
            return PlaylistInfo(
                id = playlistId,
                title = title,
                owner = owner,
                sourceUrl = url,
                thumbnailUrl = entries.firstOrNull()?.thumbnailUrl,
                totalCount = entries.size,
                availableCount = available,
                unavailableCount = entries.size - available,
                entries = entries,
                isBulkList = false
            )
        }
    }

    private suspend fun extractBulkUrls(urls: List<String>): PlaylistInfo {
        val entries = mutableListOf<PlaylistEntry>()
        urls.forEachIndexed { idx, url ->
            val validation = UrlValidator.validate(url)
            if (validation is UrlValidationResult.Valid) {
                val info = mediaExtractor.extract(validation.normalizedUrl, validation.source).getOrNull()
                if (info != null) {
                    val estSize = info.formats.firstOrNull { it.filesizeBytes != null }?.filesizeBytes
                    entries.add(
                        PlaylistEntry(
                            index = idx + 1,
                            id = info.id,
                            title = info.title,
                            url = info.sourceUrl,
                            uploader = info.uploader,
                            durationSeconds = info.durationSeconds,
                            thumbnailUrl = info.thumbnailUrl,
                            isAvailable = true,
                            estimatedSizeBytes = estSize,
                            isSelected = true
                        )
                    )
                } else {
                    entries.add(
                        PlaylistEntry(
                            index = idx + 1,
                            id = UUID.randomUUID().toString(),
                            title = url,
                            url = url,
                            uploader = validation.source.displayName,
                            durationSeconds = null,
                            thumbnailUrl = null,
                            isAvailable = false,
                            unavailableReason = "Metadata unavailable or link unreachable",
                            isSelected = false
                        )
                    )
                }
            }
        }
        val available = entries.count { it.isAvailable }
        return PlaylistInfo(
            id = "bulk_${System.currentTimeMillis()}",
            title = "Bulk URL List",
            owner = "${urls.size} submitted links",
            sourceUrl = urls.first(),
            thumbnailUrl = entries.firstOrNull { it.thumbnailUrl != null }?.thumbnailUrl,
            totalCount = entries.size,
            availableCount = available,
            unavailableCount = entries.size - available,
            entries = entries,
            isBulkList = true
        )
    }

    private fun collectPlaylistRenderers(node: Any?, out: MutableList<PlaylistEntry>) {
        when (node) {
            is JSONObject -> {
                if (node.has("playlistVideoRenderer")) {
                    val r = node.optJSONObject("playlistVideoRenderer")
                    if (r != null) {
                        val vid = r.optString("videoId")
                        if (vid.isNotBlank() && out.none { it.id == vid }) {
                            val title = r.optJSONObject("title")?.optJSONArray("runs")
                                ?.optJSONObject(0)?.optString("text")
                                ?: r.optJSONObject("title")?.optString("simpleText")
                                ?: "Untitled Video"
                            val unavailable = title.equals("[Deleted video]", true) ||
                                title.equals("[Private video]", true)
                            val owner = r.optJSONObject("shortBylineText")
                                ?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
                                ?: "Unknown"
                            val dur = r.optString("lengthSeconds").toLongOrNull()
                            val thumbs = r.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                            val thumb = if (thumbs != null && thumbs.length() > 0) {
                                thumbs.optJSONObject(thumbs.length() - 1)?.optString("url")
                            } else {
                                "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                            }
                            out.add(
                                PlaylistEntry(
                                    index = out.size + 1,
                                    id = vid,
                                    title = title,
                                    url = "https://www.youtube.com/watch?v=$vid",
                                    uploader = owner,
                                    durationSeconds = dur,
                                    thumbnailUrl = thumb,
                                    isAvailable = !unavailable,
                                    unavailableReason = if (unavailable) title.trim('[', ']') else null,
                                    isSelected = !unavailable
                                )
                            )
                        }
                    }
                } else {
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        collectPlaylistRenderers(node.opt(keys.next()), out)
                    }
                }
            }
            is org.json.JSONArray -> {
                for (i in 0 until node.length()) {
                    collectPlaylistRenderers(node.opt(i), out)
                }
            }
        }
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
                    if (depth == 0) return source.substring(jsonStart, i + 1)
                }
            }
        }
        return null
    }
}
