<div align="center">

  <img src="https://snitify.snitrix.in/logosnitify.png" alt="Snitify Logo" width="100" height="100" style="border-radius: 20px;" />

  # 🎵 Snitify

  **Ad-Free Online Music Streaming & Local Audio Player for Android**

  [![Version](https://img.shields.io/badge/Version-v10.0_(Build_10)-1DB954?style=flat-square&logo=android&logoColor=white)](https://github.com/snigdhkumar/snitify/releases/latest)
  [![Platform](https://img.shields.io/badge/Platform-Android_8.0+-111111?style=flat-square&logo=android&logoColor=1DB954)](https://developer.android.com/)
  [![Language](https://img.shields.io/badge/Language-Kotlin_2.2-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
  [![License](https://img.shields.io/badge/License-Open_Source-1DB954?style=flat-square)](LICENSE)

  <br />

  <p align="center">
    <strong>Snitify</strong> is a high-performance, open-source Android music application built with modern <strong>Jetpack Compose</strong> and <strong>Material 3</strong>. Stream millions of tracks online, download high-quality audio for offline listening, and enjoy synchronized lyrics — <strong>100% ad-free with zero tracking</strong>.
  </p>

  <p align="center">
    <a href="https://snitify.snitrix.in">🌐 <strong>Official Website</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/snigdhkumar/snitify/releases/latest/download/snitify.apk">📥 <strong>Download Latest APK (v10.0)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://developer.snitrix.in">👨‍💻 <strong>Developer Portal</strong></a>
  </p>

</div>

---

## ✨ Features

- **🎧 Online Audio Streaming**: Unlimited high-fidelity online playback powered by the YouTube Music backend.
- **⚡ High-Speed Downloader**: Fast multi-threaded track downloader saving embedded cover art and ID3 metadata directly to storage.
- **📁 Local Music Support**: Built-in player support for offline audio formats (`MP3`, `M4A`, `FLAC`, `WAV`, `OGG`, `AAC`).
- **🎤 Synchronized Lyrics**: Real-time LRC subtitle renderer with auto-scrolling and smooth canvas animations.
- **📦 Universal Playlist Import & Export**: Effortlessly import playlists from Spotify, YouTube Music, or CSV, and export full SQLite backups.
- **🎨 Liquid Glass & Adaptive UI**: Real AGSL `RenderEffect` refraction on the mini-player capsule, bottom dock pill, and Now Playing controls, with full Light & Dark mode support.
- **🔄 Silent OTA Updates**: Checks `version.json` on GitHub, silently downloads updates in the background, and installs in 1 tap.
- **🔒 100% Privacy-First**: No ads, no telemetry, no tracking scripts, and no login required.

---

## 📱 Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center" width="33%">
        <img src="https://snitify.snitrix.in/assets/screen-player.jpg" alt="Music Player" width="100%" />
        <br />
        <sub><b>Now Playing Player</b></sub>
      </td>
      <td align="center" width="33%">
        <img src="https://snitify.snitrix.in/assets/screen-library.jpg" alt="Library & Downloads" width="100%" />
        <br />
        <sub><b>Library & Downloads</b></sub>
      </td>
      <td align="center" width="33%">
        <img src="https://snitify.snitrix.in/assets/screen-playlists.jpg" alt="Playlists & Discovery" width="100%" />
        <br />
        <sub><b>Playlists & Discovery</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## 🛠️ Tech Stack & Architecture

| Component | Technology |
| :--- | :--- |
| **Language** | Kotlin 2.2.10 |
| **UI Framework** | Jetpack Compose + Material 3 |
| **Playback Engine** | AndroidX Media3 (ExoPlayer) + Foreground Audio Service |
| **Networking** | Ktor / OkHttp + Innertube API |
| **Image Loading** | Coil 3 (Disk & Memory Cache) |
| **Database & Storage** | SQLite (`DatabaseManager`) + DataStore Preferences |
| **Async & Concurrency** | Kotlin Coroutines & `StateFlow` |

---

## 🚀 Building from Source

### Prerequisites
- **Android Studio** Ladybug (2024.2+) or newer
- **JDK 21** configured in environment (`JAVA_HOME`)
- **Android SDK** API 35 (Build Tools 35.0.0)

### Steps

```bash
*Note:- Use Android Studio GUI for easiest build !
        If you're an Arch user then use CLI dude,
        
# 1. Clone the repository
git clone https://github.com/snigdhkumar/snitify.git
cd snitify

# 2. Build Release APK
./gradlew assembleRelease

# 3. Output APK location:
# app/build/outputs/apk/release/app-release.apk
```

---

## 🌐 Snitrix Ecosystem

Snitify is part of the **Snitrix Platform** — privacy-first open-source tools created by **Snigdh Kumar**:

- **[Snitify App](https://snitify.snitrix.in)** — Open-source music client for Android.
- **[Snitrix Platform](https://snitrix.in)** — End-to-end encrypted messaging.
- **[Brutal Speed](https://speedtest.snitrix.in)** — Fast, ad-free speed test tool.
- **[Developer Portal](https://developer.snitrix.in)** — Open-source projects & APIs.

---

## 📄 License & Credits

Developed by **[Snigdh Kumar](https://developer.snitrix.in)**.
Distributed as Open Source software. Contributions, feedback, and bug reports are welcome!
