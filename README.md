<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/auralis_launcher.png" width="112" alt="Auralis app icon">

  <h1>Auralis</h1>
  <p><strong>Find your next favorite. Stay for the feeling.</strong></p>
  <p>An open-source Android music experience for discovery, lyrics, your library, and listening together.</p>

  <p>
    <a href="https://auralisplay.me">
      <img src="https://img.shields.io/badge/GET%20THE%20APP-auralisplay.me-8B5CF6?style=for-the-badge&logo=android&logoColor=white" alt="Get Auralis from auralisplay.me">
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
  <img src="screenshots/Home.png" width="260" alt="Auralis home screen with Song of the Day and Auralis Picks">
  &nbsp;&nbsp;
  <img src="screenshots/Now%20Playing.png" width="260" alt="Auralis Now Playing screen">
  &nbsp;&nbsp;
  <img src="screenshots/Lyrics.png" width="260" alt="Synchronized lyrics in Auralis">
  <br><br>
  <img src="screenshots/Together.png" width="260" alt="A Listen Together session with three people">
  &nbsp;&nbsp;
  <img src="screenshots/Chat.png" width="260" alt="The chat in a Listen Together session">
  &nbsp;&nbsp;
  <img src="screenshots/Library.png" width="260" alt="The Auralis library">
</div>

## Made for the moments around the music

| Discover | Listen | Keep close | Share the moment |
| --- | --- | --- | --- |
| Explore music, recommendations, and playlists. | Enjoy background playback and a full-featured player. | Organize your library, downloads, history, and stats. | Listen and chat with friends, or send a lyric card. |

### New in 1.3

- **Listen Together has its own tab**, with a chat for everyone in the session.
- **Song of the Day and Auralis Picks** on the home screen.
- **Bring your Spotify playlists** by importing the file Spotify sends you when you request your account data. You don't sign in to Spotify inside Auralis.
- **Your last song stays**, even when you come back days later.
- **Better search and queue**, with all search results shown and fewer remixes after an original song.
- **Send feedback** straight from Settings.

Discord support was removed in this version.

### A few highlights

- **Lyrics in sync**: follow along while a track plays.
- **Listen Together**: host or join a session with a code or link. Friends can be on the same Wi-Fi or anywhere with internet. The first online connection can take up to a minute.
- **Song and lyric cards**: pick a theme, add up to five lines, and share the card to Snapchat or as a picture.
- **Your listening history**: revisit recent plays and see listening stats.
- **A library that feels like yours**: manage playlists, liked tracks, downloads, and cached music.
- **A liquid glass look**: with special themes for days like Christmas and New Year.

## Get Auralis

Download the latest version from **[auralisplay.me](https://auralisplay.me)** or [GitHub Releases](https://github.com/kxkxshi/Auralis/releases/latest). Auralis needs Android 8.0 or newer. The app tells you when a new version is out.

To install a release APK:

1. Download the APK.
2. Open it on Android and allow your browser or file manager to install apps if prompted.
3. Confirm installation and launch Auralis.

Only install APKs from sources you trust.

## Privacy

Auralis has no ads. It shares anonymous usage stats: when a phone uses the app, its app version, and how long it has listened in total. A phone is only known by a random number. These stats never include your name, account, location or what you play, and they can't be switched off. The app says so under **Settings > Privacy**.

A few other things are sent to the Auralis server:

- **Crash reports**: after a crash, the app sends the error, the app version, the Android version and the phone model. Web and email addresses are taken out first.
- **Feedback and wishes**: what you write in reply to an announcement or under **Settings > Send feedback**, with the name you choose to give. Feedback also includes the app version and the phone model.
- **Online Listen Together sessions**: your display name, the shared songs and the chat pass through the server. Sessions are only held in memory, and chat messages are not kept.
- **Snapchat cards**: the picture is kept for one hour, and anyone with its link can open it.

The [server guide](server/README.md#usage-stats-and-admin-page) explains how the stats work.

## For developers

Auralis is an Android project written in Kotlin. The app uses Jetpack Compose, Material 3, AndroidX Media3, Room, Hilt, and Ktor.

**Build environment**

- Android Studio
- JDK 21
- Android SDK Platform 36
- Gradle 9.3.1 (required by the Android Gradle Plugin configured in this project)

Open the repository in Android Studio and use the `app` module. ABI build variants are configured for universal, ARM, and x86 devices.

The server for Listen Together, the website and the admin page is in [`server`](server/README.md).

### Announcing an update

The app reads [`update.json`](update.json) from the `main` branch each time it opens. If `versionCode` there is higher than the installed app's, it shows an "Update available" pop-up whose Download button opens `downloadUrl`.

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and merge to `main`.
2. Run the **Release APK** workflow from the Actions tab. It builds the signed `Auralis.apk` and saves it as a draft release. Test it, then publish the release. The [download page](https://auralisplay.me) always serves the newest one.
3. Last, set the same `versionCode` and `versionName` in `update.json` (optionally with `notes`) and push to `main`.

The workflow needs four repository secrets: `KEYSTORE_BASE64` (the keystore file, base64-encoded), `STORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Keep a private backup of the keystore: without it, nobody can update an installed copy.

## How to report a bug

First check that you have the [latest version](https://auralisplay.me), because the bug may already be fixed. Then report it in one of two ways:

- **In the app**: open **Settings > Send feedback**. The app version and phone model are added for you.
- **On GitHub**: look through the [open issues](https://github.com/kxkxshi/Auralis/issues). If nobody has reported it yet, open a new one.

A good report says:

1. What you did, step by step, so that someone else can make it happen too.
2. What you expected, and what happened instead.
3. Your phone model, Android version and Auralis version.
4. Whether you were online or offline, and whether it happens every time.

A screenshot or a short screen recording helps a lot. Never include passwords, private tokens or personal data, because everyone can read a GitHub issue.

## Contributing

Ideas, bug reports, and pull requests are welcome:

- In the app, use **Settings > Send feedback**
- [Report a bug or request a feature](https://github.com/kxkxshi/Auralis/issues)
- [Browse the source](https://github.com/kxkxshi/Auralis)

Please include the device model, Android version, app version, and clear reproduction steps when reporting a problem. Never post account credentials, private tokens, or personal data in an issue.

## Credits, license, and independence

This repository is licensed under **GPL-3.0**. See [LICENSE](LICENSE) and retain the original copyright and license notices when redistributing or modifying the project.

<div align="center">
  <br>
  <strong>Made for people who love to listen. 💜</strong>
</div>
