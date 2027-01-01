<p align="center">
  <img src="docs/brand/app-icon.svg" alt="Play Everythings 2.5.0" width="220" />
</p>

<h1 align="center">Play Everythings 2.5.0</h1>

<p align="center"><strong>Android video player</strong></p>

<p align="center"><code>Android 7+</code> &nbsp;·&nbsp; <code>MIT</code> &nbsp;·&nbsp; <a href="https://github.com/Karonxcx/Play-Everythings/releases">Releases</a></p>

---

Play Everythings is an Android video player built with Kotlin, Jetpack Compose Material 3 and LibVLC.

## Features
- Local video library with folders, search, sorting, favorites and playback history.
- External file opening and network streams: HTTP(S), HLS, DASH, RTSP and RTMP.
- Hardware/software decoding, playback speed, aspect ratio and gesture controls.
- Pinch zoom and pan, brightness/volume gestures and seek gestures.
- Local subtitle files and online subtitle search through OpenSubtitles.
- Subtitle/audio track selection and synchronization.
- Adaptive dark themes and configurable network buffering.

## Requirements
- Android 7.0 or later (API 24+).
- JDK 17 and Android SDK platform 35 to build from source.

## Install
Download the ARM64 or ARM32 APK from [GitHub Releases](https://github.com/Karonxcx/Play-Everythings/releases/latest). Choose ARM64 for most modern Android devices; use ARM32 only for compatible 32-bit devices.

## Build
```bash
./gradlew assembleDebug
./gradlew assembleRelease
```
Release APKs are generated for `arm64-v8a` and `armeabi-v7a`. Build and test both ABI variants locally before publishing a release.

## Repository layout
- `app/src/main/java/`: Kotlin application source.
- `app/src/main/res/`: Android resources.
- `gradle/`: Gradle wrapper configuration.


## Developer

**Karonxcx** — [GitHub profile](https://github.com/Karonxcx).


## Languages

Application language resources remain multilingual. Project documentation, repository presentation and release notes are maintained in English.

## Licensing

The original Play Everythings source is released under the [MIT License](LICENSE). Third-party libraries retain their own licenses; see [Third-Party Notices](licenses/README.md) and the license texts in `licenses/`. The root MIT License does not relicense LibVLC or other bundled dependencies.

## Contributing and project guide

See [CONTRIBUTING.md](CONTRIBUTING.md) for reporting issues and submitting changes, and the [project guide](docs/PROJECT_GUIDE.md) for usage and development notes.
