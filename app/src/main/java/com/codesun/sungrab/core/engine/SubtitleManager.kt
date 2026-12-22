package com.codesun.sungrab.core.engine

import com.codesun.sungrab.domain.model.SubtitleFormat
import com.codesun.sungrab.domain.model.SubtitleTrack
import com.codesun.sungrab.domain.model.TranscriptCue
import com.codesun.sungrab.domain.model.TranscriptFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.regex.Pattern

/**
 * Fetches and converts real source-provided captions/subtitles and transcripts
 * between YouTube json3, timed XML, WebVTT, SRT, ASS, and plain-text TXT.
 */
class SubtitleManager(private val client: OkHttpClient) {

    suspend fun fetchCues(track: SubtitleTrack): Result<List<TranscriptCue>> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = if (track.url.contains("youtube.com/api/timedtext") && !track.url.contains("fmt=")) {
                "${track.url}&fmt=json3"
            } else {
                track.url
            }
            val request = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Source returned HTTP ${response.code} for caption track")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) error("Caption track is empty")
                parseToCues(body)
            }
        }
    }

    fun parseToCues(rawContent: String): List<TranscriptCue> {
        val trimmed = rawContent.trim()
        return when {
            trimmed.startsWith("{") -> parseJson3(trimmed)
            trimmed.startsWith("WEBVTT") -> parseVttOrSrt(trimmed)
            trimmed.contains("<text ") -> parseTimedTextXml(trimmed)
            trimmed.contains("-->") -> parseVttOrSrt(trimmed)
            else -> listOf(TranscriptCue(0L, 0L, decodeHtmlEntities(trimmed)))
        }.filter { it.text.isNotBlank() }
    }

    fun formatSubtitles(cues: List<TranscriptCue>, format: SubtitleFormat): String {
        return when (format) {
            SubtitleFormat.SRT -> cuesToSrt(cues)
            SubtitleFormat.VTT -> cuesToVtt(cues)
            SubtitleFormat.ASS -> cuesToAss(cues)
        }
    }

    fun formatTranscript(cues: List<TranscriptCue>, format: TranscriptFormat): String {
        return when (format) {
            TranscriptFormat.TXT -> cues.joinToString("\n") { it.text.trim() }
            TranscriptFormat.SRT -> cuesToSrt(cues)
            TranscriptFormat.VTT -> cuesToVtt(cues)
        }
    }

    private fun parseJson3(raw: String): List<TranscriptCue> {
        val result = mutableListOf<TranscriptCue>()
        val root = JSONObject(raw)
        val events = root.optJSONArray("events") ?: return emptyList()
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val segs = ev.optJSONArray("segs") ?: continue
            val sb = StringBuilder()
            for (j in 0 until segs.length()) {
                val seg = segs.optJSONObject(j) ?: continue
                sb.append(seg.optString("utf8", ""))
            }
            val text = sb.toString().replace("\n", " ").replace(Regex("\\s+"), " ").trim()
            if (text.isNotEmpty()) {
                val startMs = ev.optLong("tStartMs", 0L)
                val durationMs = ev.optLong("dDurationMs", 2500L)
                result.add(TranscriptCue(startMs, startMs + durationMs, text))
            }
        }
        return result
    }

    private fun parseTimedTextXml(raw: String): List<TranscriptCue> {
        val pattern = Pattern.compile(
            "<text\\s+start=\"([0-9.]+)\"(?:\\s+dur=\"([0-9.]+)\")?[^>]*>(.*?)</text>",
            Pattern.DOTALL
        )
        val matcher = pattern.matcher(raw)
        val cues = mutableListOf<TranscriptCue>()
        while (matcher.find()) {
            val startSec = matcher.group(1)?.toDoubleOrNull() ?: 0.0
            val durSec = matcher.group(2)?.toDoubleOrNull() ?: 2.5
            val text = decodeHtmlEntities(matcher.group(3).orEmpty())
                .replace(Regex("<[^>]+>"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (text.isNotEmpty()) {
                cues.add(TranscriptCue((startSec * 1000).toLong(), ((startSec + durSec) * 1000).toLong(), text))
            }
        }
        return cues
    }

    private fun parseVttOrSrt(raw: String): List<TranscriptCue> {
        val blocks = raw.replace("\r\n", "\n").split(Regex("\n{2,}"))
        val cues = mutableListOf<TranscriptCue>()
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val timeIdx = lines.indexOfFirst { it.contains("-->") }
            if (timeIdx < 0) continue
            val timeParts = lines[timeIdx].split("-->")
            val startMs = parseTimestampMs(timeParts.getOrNull(0).orEmpty())
            val endMs = parseTimestampMs(timeParts.getOrNull(1).orEmpty().trim().substringBefore(" "))
            val text = lines.drop(timeIdx + 1)
                .joinToString(" ")
                .replace(Regex("<[^>]+>"), "")
                .trim()
            if (text.isNotEmpty()) {
                cues.add(TranscriptCue(startMs, endMs.coerceAtLeast(startMs + 500L), text))
            }
        }
        return cues
    }

    private fun parseTimestampMs(value: String): Long {
        val clean = value.trim().replace(',', '.')
        val parts = clean.split(':')
        return runCatching {
            when (parts.size) {
                3 -> {
                    val h = parts[0].toLong()
                    val m = parts[1].toLong()
                    val s = parts[2].toDouble()
                    ((h * 3600 + m * 60) * 1000L) + (s * 1000).toLong()
                }
                2 -> {
                    val m = parts[0].toLong()
                    val s = parts[1].toDouble()
                    (m * 60 * 1000L) + (s * 1000).toLong()
                }
                else -> 0L
            }
        }.getOrDefault(0L)
    }

    private fun cuesToSrt(cues: List<TranscriptCue>): String {
        return buildString {
            cues.forEachIndexed { index, cue ->
                append(index + 1).append('\n')
                append(formatTime(cue.startMs, ',')).append(" --> ").append(formatTime(cue.endMs, ',')).append('\n')
                append(cue.text).append("\n\n")
            }
        }.trimEnd()
    }

    private fun cuesToVtt(cues: List<TranscriptCue>): String {
        return buildString {
            append("WEBVTT\n\n")
            cues.forEach { cue ->
                append(formatTime(cue.startMs, '.')).append(" --> ").append(formatTime(cue.endMs, '.')).append('\n')
                append(cue.text).append("\n\n")
            }
        }.trimEnd()
    }

    private fun cuesToAss(cues: List<TranscriptCue>): String {
        return buildString {
            append("[Script Info]\nScriptType: v4.00+\nTitle: SunGrab Export\n\n")
            append("[V4+ Styles]\n")
            append("Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding\n")
            append("Style: Default,Inter,20,&H00FFFFFF,&H000000FF,&H00000000,&H80000000,0,0,0,0,100,100,0,0,1,2,1,2,20,20,24,1\n\n")
            append("[Events]\n")
            append("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n")
            cues.forEach { cue ->
                val text = cue.text.replace("\n", "\\N")
                append("Dialogue: 0,${formatAssTime(cue.startMs)},${formatAssTime(cue.endMs)},Default,,0,0,0,,$text\n")
            }
        }.trimEnd()
    }

    private fun formatTime(ms: Long, millisSep: Char): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000
        val minutes = (safe % 3_600_000) / 60_000
        val seconds = (safe % 60_000) / 1000
        val millis = safe % 1000
        return String.format(Locale.US, "%02d:%02d:%02d%c%03d", hours, minutes, seconds, millisSep, millis)
    }

    private fun formatAssTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000
        val minutes = (safe % 3_600_000) / 60_000
        val seconds = (safe % 60_000) / 1000
        val centis = (safe % 1000) / 10
        return String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, seconds, centis)
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
    }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    }
}
