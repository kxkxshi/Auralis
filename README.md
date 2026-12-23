<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/auralis_launcher.png" width="112" alt="Auralis app icon">

  <h1>Auralis</h1>
  <p><strong>Find your next favorite. Stay for the feeling.</strong></p>
  <p>An open-source Android music experience for discovery, lyrics, your library, and listening together.</p>

  <p>
    <a href="https://github.com/kxkxshi/Auralis/releases">
      <img src="https://img.shields.io/badge/GET%20THE%20APP-Releases-8B5CF6?style=for-the-badge&logo=android&logoColor=white" alt="Get Auralis from GitHub Releases">
    </a>
    <a href="https://github.com/kxkxshi/Auralis/issues">
      <img src="https://img.shields.io/badge/FEEDBACK-Open%20an%20issue-20232A?style=for-the-badge&logo=github" alt="Give feedback">
    </a>
  </p>

  <p>
    <img src="https://img.shields.io/github/v/release/kxkxshi/Auralis?label=latest%20release&style=flat-square&color=8B5CF6" alt="Latest release">
    <img src="https://img.shields.io/github/stars/kxkxshi/Auralis?style=flat-square&color=F4B942" alt="GitHub stars">
    <img src="https://img.shields.io/github/license/kxkxshi/Auralis?style=flat-square&color=22C55E" alt="License">
    <img src="https://img.shields.io/github/last-commit/kxkxshi/Auralis?style=flat-square&color=38BDF8" alt="Latest commit">
  </p>
</div>

---

## Your music, your way

Auralis brings music discovery and playback together with a personal library, synchronized lyrics, listening history, and a clean Android interface. Put on a track, explore what comes next, and make the listening experience your own.

## Take a look

<div align="center">
  <img src="screenshots/Now%20Playing.png" width="260" alt="Auralis Now Playing screen">
  &nbsp;&nbsp;
  <img src="screenshots/Lyrics.png" width="260" alt="Synchronized lyrics in Auralis">
</div>

## Made for the moments around the music

| Discover | Listen | Keep close | Share the moment |
| --- | --- | --- | --- |
| Explore music, recommendations, and playlists. | Enjoy background playback and a full-featured player. | Organize your library, downloads, history, and stats. | Join a Listen Together session with friends. |

### A few highlights

- **Lyrics in sync** — follow along while a track plays.
- **Your listening history** — revisit recent plays and see listening stats.
- **A library that feels like yours** — manage playlists, liked tracks, downloads, and cached music.
- **Listen Together** — host or join a shared session. LAN sessions work on the same network; sessions over the internet require the companion server to be deployed. See the [server setup guide](server/README.md).
- **A modern Android interface** — built with Jetpack Compose and Material 3.

## Get Auralis

Download APKs from [GitHub Releases](https://github.com/kxkxshi/Auralis/releases). If the Releases page has no published build, there is no official GitHub APK available yet.

To install a release APK:

1. Download the APK for your device from the release page.
2. Open it on Android and allow your browser or file manager to install apps if prompted.
3. Confirm installation and launch Auralis.

Only install APKs from sources you trust. To receive future updates as an in-place install, each release must use the same application ID and signing key.

### Announcing an update

The app reads [`update.json`](update.json) from the `main` branch each time it opens. If `versionCode` there is higher than the installed app's, it shows an "Update available" pop-up whose Download button opens `downloadUrl`.

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and merge to `main`.
2. Run the **Release APK** workflow from the Actions tab. It builds the signed `Auralis.apk` and saves it as a draft release. Test it, then publish the release. The [download page](https://auralisplay.me) always serves the newest one.
3. Last, set the same `versionCode` and `versionName` in `update.json` (optionally with `notes`) and push to `main`.

The workflow needs four repository secrets: `KEYSTORE_BASE64` (the keystore file, base64-encoded), `STORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Keep a private backup of the keystore: without it, nobody can update an installed copy.

## Privacy

Auralis has no ads. It shares anonymous usage stats: that a phone used the app that day, its app version, and how long it has listened in total. A phone is only known by a random number. Your name, account, location and what you play are never included. You can turn this off under **Settings > Privacy**. The [server guide](server/README.md#usage-stats-and-admin-page) explains how it works.

## For developers

Auralis is an Android project written in Kotlin. The app uses Jetpack Compose, Material 3, AndroidX Media3, Room, Hilt, and Ktor.

**Build environment**

- Android Studio
- JDK 21
- Android SDK Platform 36
- Gradle 9.3.1 (required by the Android Gradle Plugin configured in this project)

Open the repository in Android Studio and use the `app` module. ABI build variants are configured for universal, ARM, and x86 devices.

## Contributing

Ideas, bug reports, and pull requests are welcome:

- [Report a bug or request a feature](https://github.com/kxkxshi/Auralis/issues)
- [Browse the source](https://github.com/kxkxshi/Auralis)

Please include the device model, Android version, app version, and clear reproduction steps when reporting a problem. Never post account credentials, private tokens, or personal data in an issue.

## Credits, license, and independence

This repository is licensed under **GPL-3.0**. See [LICENSE](LICENSE) and retain the original copyright and license notices when redistributing or modifying the project.

<div align="center">
  <br>
  <strong>Made for people who love to listen. 💜</strong>
</div>
