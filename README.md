<div align="center">
  <img src="app/src/main/res/drawable/sungrab_logo.png" alt="SunGrab" width="220">

  # SunGrab

  ### Download media. Your way.

  **A fast, private, on-device media downloader for Android**

  [![Android](https://img.shields.io/badge/Android-24%2B-7B61FF?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
  [![Kotlin](https://img.shields.io/badge/Kotlin-Compose-8A2BE2?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
  [![Release](https://img.shields.io/github/v/release/CodeWithRafsun/sungrabv3?style=for-the-badge&color=8B5CF6)](https://github.com/CodeWithRafsun/sungrabv3/releases/latest)
  [![License](https://img.shields.io/badge/License-Project%20Owned-111827?style=for-the-badge)](#license)

  [Download APK](https://github.com/CodeWithRafsun/sungrabv3/releases/latest) · [Features](#-features) · [Screenshots](#-screenshots) · [Build](#-build-from-source) · [Privacy](#-privacy)
</div>

---

<div align="center">
  <img src="public/assets/aistudio/file_0000000045608211a7e879a738fbaace_7042aea7.png" alt="SunGrab panda mascot" width="420">
</div>

## Why SunGrab?

SunGrab turns media links into direct downloads on your Android device. Paste a URL, inspect the available formats, choose what you need, and download video or audio without mandatory accounts or a separate cloud download service.

**One app. One private workflow. Your media stays yours.**

<br>

<table>
  <tr>
    <td align="center" width="25%">🔒<br><b>On-Device</b><br><sub>No mandatory account or cloud download server</sub></td>
    <td align="center" width="25%">🎬<br><b>Video & Audio</b><br><sub>Choose MP4, MKV, WEBM, or audio output</sub></td>
    <td align="center" width="25%">📥<br><b>Reliable Downloads</b><br><sub>Pause, resume, retry, and track progress</sub></td>
    <td align="center" width="25%">🛡️<br><b>Private by Design</b><br><sub>Local history and files under your control</sub></td>
  </tr>
</table>

---

## ✨ Features

| | Feature | What it does |
|:---:|---|---|
| 🔗 | **Smart media analysis** | Inspects direct media links, YouTube pages, Vimeo, and OpenGraph media with format and quality discovery. |
| 📺 | **YouTube & social support** | Handles YouTube, X/Twitter, TikTok, Instagram, Facebook, and Reddit extraction where the source makes media available. |
| 🎞️ | **Flexible formats** | Download video and audio in practical containers including MP4, MKV, and WEBM. |
| 🎧 | **Audio extraction** | Save media as audio-only content, such as MP3, after successful extraction. |
| 📝 | **Subtitles & transcripts** | Export source captions as SRT, VTT, ASS, or TXT, with preview, copy, and save actions. |
| 📋 | **Playlist manager** | Parse public playlists and bulk URL lists, then select all, first/last items, or a custom range. |
| ⏯️ | **Download controls** | Real byte-level progress, HTTP range pause/resume support, concurrency limits, and automatic retry logic. |
| 📂 | **Local history** | Search and filter completed downloads in a Room database, with separate file-deletion confirmation. |
| 💾 | **SAF storage** | Choose an export folder using Android's Storage Access Framework and keep ownership of downloaded files. |
| 🔔 | **Background service** | Continue active downloads with a foreground `dataSync` service and contextual notifications. |
| 🎨 | **Beautiful themes** | CodeSun white and true-black OLED themes with Plus Jakarta Sans, Inter, and JetBrains Mono typography. |
| 🐼 | **Polished onboarding** | Six-step setup for goals, quality, subtitles, Wi-Fi-only downloads, theme, and notifications. |
| 🔄 | **Engine updates** | Check official `yt-dlp` GitHub releases, review metadata, and download approved engine updates. |
| 🤝 | **Share-to-SunGrab** | Send text URLs directly from supported browsers and media apps through Android's Share menu. |

---

## 📱 Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="public/assets/aistudio/Screenshot_2026-12-23-11-00-03-718_com.aistudio.sungrab.cdsunx_4704353c.jpg" alt="SunGrab home" width="280">
        <br><b>Media analysis</b>
      </td>
      <td align="center">
        <img src="public/assets/aistudio/Screenshot_2026-12-22-12-33-45-839_com.aistudio.sungrab.cdsunx_280fa08a.jpg" alt="SunGrab history" width="280">
        <br><b>Downloads & history</b>
      </td>
      <td align="center">
        <img src="public/assets/aistudio/Screenshot_2026-12-22-02-17-46-877_com.aistudio.sungrab.cdsunx_57d45a28.jpg" alt="SunGrab interface" width="280">
        <br><b>Android interface</b>
      </td>
    </tr>
  </table>
</div>

> ⚠️ Availability depends on source permissions, region, DRM restrictions, access type, and the media provider's current response.

---

## 🚀 Installation

### Download a release

1. Open the [latest SunGrab release](https://github.com/CodeWithRafsun/sungrabv3/releases/latest).
2. Download `SunGrab-universal-v3.0.1.apk`.
3. On Android, allow installation from your browser or file manager if prompted.
4. Open SunGrab and complete onboarding.

### Android requirements

| Requirement | Version |
|---|---|
| Minimum Android | Android 7.0 (API 24) |
| Recommended Android | Android 10 or newer |
| Architectures | Universal APK: ARM64, ARMv7, x86_64, and x86 |
| Target SDK | API 36 |

---

## 🛠️ Build from source

### Prerequisites

- Android Studio or the Android command-line SDK
- JDK 17 for Gradle/CI builds
- Android SDK Platform 36
- Android Build Tools 36.0.0

### Clone and build

```bash
git clone https://github.com/CodeWithRafsun/sungrabv3.git
cd sungrabv3
./gradlew :app:assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Run tests

```bash
./gradlew :app:testDebugUnitTest
```

---

## 🧭 How to use

1. Copy or share a supported media URL.
2. Paste it into SunGrab's media field.
3. Tap **Analyze**.
4. Select video, audio, container, and quality when available.
5. Start the download.
6. Pause, resume, retry, share, open, or delete the result from the queue.

---

## 🔐 Privacy

- **No mandatory account** is required.
- Download analysis happens through the app and network requests, not a mandatory SunGrab cloud download service.
- Media history and download metadata are stored locally on the device.
- SunGrab does not include analytics or tracking in its documented app architecture.
- Storage and notifications are requested only for relevant Android features.
- Downloaded files remain under the user's control and can be removed or exported.

> Network services needed for URL analysis and downloads may receive standard connection and request information.

---

## 🧱 Technology

<div align="center">

| Platform | UI | Data | Networking | Media |
|---|---|---|---|---|
| Android | Jetpack Compose | Room | OkHttp | Native streaming |
| API 24+ | Material 3 | DataStore | Kotlin coroutines | SAF + FileProvider |

</div>

---

## 📦 Project structure

```text
app/src/main/java/com/codesun/sungrab/
├── core/
│   ├── download/       # Queue, progress, retries, and pause/resume
│   ├── engine/         # Media extraction, playlists, subtitles, updates
│   ├── security/       # URL validation and diagnostics
│   └── storage/        # Storage and export handling
├── data/
│   ├── database/       # Room entities and DAOs
│   ├── datastore/      # Local preferences
│   └── repository/     # History access
├── domain/model/       # Shared app models
├── presentation/       # Compose screens, components, theme, ViewModel
└── service/            # Foreground download service
```

---

## ⚖️ Responsible use

Download only media you own or are authorized to save and respect the rights and terms of the original platform. SunGrab does not bypass DRM or assist with unauthorized access to protected content.

---

## 🏢 About CodeSun

<div align="center">
  <img src="public/assets/aistudio/1797913055581_553db8ec.png" alt="SunGrab CodeSun artwork" width="240">
  <br>
  <b>Excellence in Every Line.</b>
  <br>
  Founded in 2025 by Mahedi Hasan Rafsun · Gazipur, Bangladesh
</div>

- Website: https://codesunorg.vercel.app
- GitHub: https://github.com/CodeWithRafsun
- Repository: https://github.com/CodeWithRafsun/sungrabv3

---

## License

This repository currently does not include a public LICENSE file. Review the repository owner or project administrator before reuse, redistribution, or commercial use.
