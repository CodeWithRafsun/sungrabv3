# SunGrab

**Download media. Your way.**  
A CodeSun product — native Android media downloader built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, OkHttp, and Storage Access Framework.

## Key Features
- **On-device architecture**: Zero mandatory account, zero cloud download server, no hardcoded API keys.
- **Universal API 36 build**: Configured with `compileSdk = 36`, `targetSdk = 36`, `buildToolsVersion = "36.0.0"`, `minSdk = 24`, and no restrictive ABI filters so a single universal APK installs across ARM64, ARMv7, x86_64, and x86 devices.
- **6-step interactive onboarding**: Personalizes download goals, default quality, subtitle handling, Wi-Fi-only mode, live theme selection, and contextual notification permission.
- **iOS-inspired floating glass navigation bar**: Translucent tinted surface, hairline rim highlight, active spring pill, safe-area inset handling for gesture & 3-button bars.
- **Bouncing dots loader**: Used consistently across URL analysis, playlist parsing, subtitle preview, and engine update checks.
- **CodeSun Light & True-Black Dark theme**: `#FFFFFF` editorial light and `#000000` OLED dark themes with bundled **Plus Jakarta Sans**, **Inter**, and **JetBrains Mono** typography.
- **Media extraction & streaming downloads**: Native HTTPS analysis for direct media URLs, YouTube (`oembed` + `ytInitialPlayerResponse`), Vimeo, and OpenGraph pages with real byte-by-byte streaming progress, HTTP `Range` pause/resume, concurrency limits, retry logic, and a `dataSync` foreground service.
- **Subtitles & transcripts**: Parses source-provided captions into **SRT**, **VTT**, **ASS**, and plain-text **TXT** transcripts with in-app preview, copy, and save.
- **Playlists & bulk URLs**: Supports public playlist extraction and multi-line bulk URL lists with Select All, None, First N, Last N, Custom Range, and individual selection.
- **Local Room history & SAF storage**: Searchable/filterable download log with separate delete-file confirmation, folder picker via Storage Access Framework, storage usage stats, and cache cleanup.
- **Engine update metadata**: Checks official `yt-dlp` GitHub Releases over HTTPS with SHA2-256 manifest detection, changelog preview, offline fallback, and version profile rollback. Does not dynamically download or execute unverified remote binaries.

## Build Requirements
- Android SDK Platform `android-36`
- Build Tools `36.0.0`
- JDK 11+

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

## About CodeSun
**Excellence in Every Line.**  
Founded in 2025 by Mahedi Hasan Rafsun · Gazipur, Bangladesh  
Website: https://codesunorg.vercel.app  
GitHub: https://github.com/CodeWithRafsun
