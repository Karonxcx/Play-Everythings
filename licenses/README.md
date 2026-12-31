# Third-Party Licenses

This directory records the licenses of third-party libraries used by Play Everythings. The project's own source code remains under the root [MIT License](../LICENSE); that license does not replace the licenses below.

## Runtime and Android dependencies

| Component | Version | License | Upstream |
|---|---:|---|---|
| LibVLC Android (`org.videolan.android:libvlc-all`) | 3.6.5 | GNU LGPL 2.1 | [VideoLAN LibVLC Android](https://code.videolan.org/videolan/libvlcjni) |
| AndroidX / Jetpack Compose libraries | See `app/build.gradle.kts` and resolved Gradle graph | Apache License 2.0 | [Android Open Source Project](https://source.android.com/docs/setup/about/licenses) |
| Kotlin and Kotlin Coroutines | See Gradle plugin and dependency versions | Apache License 2.0 | [Kotlin](https://github.com/JetBrains/kotlin) · [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) |

## Included license texts

- [GNU Lesser General Public License 2.1](LGPL-2.1.txt) — LibVLC Android.
- [Apache License 2.0](Apache-2.0.txt) — AndroidX, Jetpack Compose and Kotlin ecosystem dependencies.

## Distribution note

The table identifies the direct dependencies declared by the project. Gradle may resolve additional transitive dependencies; regenerate and review a complete dependency/license inventory for every release build. Keep the corresponding upstream notices and license texts with redistributed binaries. In particular, review the LGPL 2.1 obligations for the exact LibVLC binary and packaging method before distributing APKs.

This file is a technical inventory, not legal advice.
