package com.codesun.sungrab

import com.codesun.sungrab.core.engine.EngineUpdateManager
import com.codesun.sungrab.core.engine.SubtitleManager
import com.codesun.sungrab.core.security.UrlValidator
import com.codesun.sungrab.domain.model.FilenamePolicy
import com.codesun.sungrab.domain.model.SubtitleFormat
import com.codesun.sungrab.domain.model.SupportedSource
import com.codesun.sungrab.domain.model.TranscriptFormat
import com.codesun.sungrab.domain.model.UrlValidationResult
import com.codesun.sungrab.utils.FormatUtils
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SunGrabCoreUnitTest {

    @Test
    fun urlValidator_detectsYouTubeAndDirectMedia() {
        val yt = UrlValidator.validate("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertTrue(yt is UrlValidationResult.Valid)
        assertEquals(SupportedSource.YOUTUBE, (yt as UrlValidationResult.Valid).source)
        assertEquals("dQw4w9WgXcQ", UrlValidator.extractYouTubeVideoId(yt.normalizedUrl))

        val mp4 = UrlValidator.validate("https://example.com/videos/sample_clip.mp4")
        assertTrue(mp4 is UrlValidationResult.Valid)
        assertEquals(SupportedSource.DIRECT_MEDIA, (mp4 as UrlValidationResult.Valid).source)
    }

    @Test
    fun urlValidator_blocksUnsafeSchemesAndLocalhost() {
        assertTrue(UrlValidator.validate("file:///etc/passwd") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("javascript:alert(1)") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("http://localhost:8080/video.mp4") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("http://192.168.1.5/stream.mp4") is UrlValidationResult.Invalid)
    }

    @Test
    fun urlValidator_extractsBulkUrlsAndPlaylistId() {
        val bulk = """
            https://youtu.be/abc12345678
            https://example.com/audio.mp3, https://vimeo.com/123456
        """.trimIndent()
        val parsed = UrlValidator.extractMultipleUrls(bulk)
        assertEquals(3, parsed.size)
        assertEquals(
            "PL12345ABC",
            UrlValidator.extractYouTubePlaylistId("https://www.youtube.com/playlist?list=PL12345ABC")
        )
    }

    @Test
    fun filenameSanitizer_preventsPathTraversal() {
        val safe = UrlValidator.sanitizeFilename("../../bad:file*name?.mp4")
        assertFalse(safe.contains(".."))
        assertFalse(safe.contains("/"))
        assertFalse(safe.contains(":"))
        val built = UrlValidator.buildFilename(
            policy = FilenamePolicy.TITLE_QUALITY,
            title = "My Video",
            uploader = "CodeSun",
            quality = "1080p",
            date = "20261221",
            ext = "mp4"
        )
        assertEquals("My Video [1080p].mp4", built)
    }

    @Test
    fun subtitleManager_parsesAndConvertsFormats() {
        val mgr = SubtitleManager(OkHttpClient())
        val rawVtt = """
            WEBVTT

            00:00:01.000 --> 00:00:04.250
            Welcome to SunGrab.

            00:00:04.500 --> 00:00:07.000
            Excellence in every line.
        """.trimIndent()
        val cues = mgr.parseToCues(rawVtt)
        assertEquals(2, cues.size)
        val srt = mgr.formatSubtitles(cues, SubtitleFormat.SRT)
        assertTrue(srt.contains("00:00:01,000 --> 00:00:04,250"))
        val txt = mgr.formatTranscript(cues, TranscriptFormat.TXT)
        assertEquals("Welcome to SunGrab.\nExcellence in every line.", txt)
        val ass = mgr.formatSubtitles(cues, SubtitleFormat.ASS)
        assertTrue(ass.contains("[Script Info]"))
    }

    @Test
    fun engineUpdateManager_comparesVersionsCorrectly() {
        val mgr = EngineUpdateManager(OkHttpClient())
        assertTrue(mgr.isNewerVersion("2026.03.17", "2026.04.01"))
        assertFalse(mgr.isNewerVersion("2026.04.01", "2026.03.17"))
        assertFalse(mgr.isNewerVersion("2026.04.01", "2026.04.01"))
    }

    @Test
    fun formatUtils_formatsHumanReadableMetrics() {
        assertEquals("1.0 KB", FormatUtils.formatBytes(1024))
        assertEquals("2:05", FormatUtils.formatDuration(125))
        assertEquals("1.5M views", FormatUtils.formatViews(1_500_000))
    }

    @Test
    fun urlValidator_detectsSocialShareLinksAndCaptionText() {
        val fb = UrlValidator.validate("Watch this reel! https://www.facebook.com/share/r/1AbCdEfGhI/")
        assertTrue(fb is UrlValidationResult.Valid)
        assertEquals(SupportedSource.FACEBOOK, (fb as UrlValidationResult.Valid).source)
        assertTrue(UrlValidator.isShortOrShareUrl(fb.normalizedUrl))

        val fbWatch = UrlValidator.validate("https://fb.watch/abc123XYZ/")
        assertTrue(fbWatch is UrlValidationResult.Valid)
        assertEquals(SupportedSource.FACEBOOK, (fbWatch as UrlValidationResult.Valid).source)

        val ig = UrlValidator.validate("https://www.instagram.com/reels/C9xyz123ABC/?igsh=MWx0")
        assertTrue(ig is UrlValidationResult.Valid)
        assertEquals(SupportedSource.INSTAGRAM, (ig as UrlValidationResult.Valid).source)
        assertEquals("C9xyz123ABC", com.codesun.sungrab.core.engine.SocialPlatformExtractors.extractInstagramShortcode(ig.normalizedUrl))

        val tt = UrlValidator.validate("Check out this TikTok https://vt.tiktok.com/ZS2abcDEF/")
        assertTrue(tt is UrlValidationResult.Valid)
        assertEquals(SupportedSource.TIKTOK, (tt as UrlValidationResult.Valid).source)
        assertTrue(UrlValidator.isShortOrShareUrl(tt.normalizedUrl))

        val x = UrlValidator.validate("https://x.com/example/status/1899999999999999999?s=20")
        assertTrue(x is UrlValidationResult.Valid)
        assertEquals(SupportedSource.X_TWITTER, (x as UrlValidationResult.Valid).source)
        assertEquals("1899999999999999999", com.codesun.sungrab.core.engine.SocialPlatformExtractors.extractTweetId(x.normalizedUrl))

        val redditShare = UrlValidator.validate("https://www.reddit.com/r/androiddev/s/xyz987")
        assertTrue(redditShare is UrlValidationResult.Valid)
        assertEquals(SupportedSource.REDDIT, (redditShare as UrlValidationResult.Valid).source)
        assertTrue(UrlValidator.isShortOrShareUrl(redditShare.normalizedUrl))
    }

    @Test
    fun socialExtractors_unescapeAndComputeToken() {
        val raw = "https:\\/\\/video.cdn.example.com\\/clip.mp4?a=1\\u0026b=2&amp;c=3"
        val clean = com.codesun.sungrab.core.engine.SocialPlatformExtractors.unescapeJsonUrl(raw)
        assertEquals("https://video.cdn.example.com/clip.mp4?a=1&b=2&c=3", clean)

        val token = com.codesun.sungrab.core.engine.SocialPlatformExtractors.computeTwitterSyndicationToken("1899999999999999999")
        assertTrue(token.isNotBlank())
        assertFalse(token.contains("."))
    }

    @Test
    fun appUpdateManager_versionAndRepoHelpers() {
        val mgr = com.codesun.sungrab.core.engine.AppUpdateManager.Companion
        assertEquals("CodeWithRafsun/SunGrab", mgr.sanitizeRepoSlug("https://github.com/CodeWithRafsun/SunGrab/"))
        assertEquals("CodeWithRafsun/SunGrab", mgr.sanitizeRepoSlug("CodeWithRafsun/SunGrab.git"))
        assertEquals(null, mgr.sanitizeRepoSlug("invalid-repo"))

        assertTrue(mgr.isNewerRelease("1.0.0", "v1.0.1"))
        assertTrue(mgr.isNewerRelease("1.0.0", "v1.2.0"))
        assertFalse(mgr.isNewerRelease("1.0.0", "v1.0.0"))
        assertFalse(mgr.isNewerRelease("1.2.0", "v1.1.9"))

        val assets = listOf(
            com.codesun.sungrab.core.engine.GitHubApkAsset(
                name = "notes.txt",
                downloadUrl = "https://github.com/CodeWithRafsun/SunGrab/releases/download/v1.0.1/notes.txt",
                sizeBytes = 120L
            ),
            com.codesun.sungrab.core.engine.GitHubApkAsset(
                name = "sungrab-universal-version1.0.1.apk",
                downloadUrl = "https://github.com/CodeWithRafsun/SunGrab/releases/download/v1.0.1/sungrab-universal-version1.0.1.apk",
                sizeBytes = 12_345_678L
            )
        )
        val picked = mgr.pickBestApkAsset(assets)
        assertEquals("sungrab-universal-version1.0.1.apk", picked?.name)
    }
}
