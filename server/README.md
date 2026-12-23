# Auralis Together server

This service relays session state and playback controls between Auralis devices. Audio is streamed by each device; the server does not receive audio.

## Deploy on Render

1. Push this repository to a GitHub repository you control.
2. In Render, choose **New > Blueprint** and connect that repository. Render reads the root `render.yaml` and creates the `auralis-together` service.
3. Wait for the service to become healthy. Its health endpoint is `/health`.
4. In the app, select **Online** when hosting and **Join code** when joining. The app is configured to use `https://auralis-together.onrender.com`.

If Render assigns a different service URL, set `PUBLIC_URL` in the Render service to that HTTPS URL and update `HTTP_URL` in `TogetherOnlineEndpoint.kt` to the same URL before building the app.

Sessions are held in memory and expire after eight hours. Restarting or redeploying the service ends active sessions. The free Render plan may sleep when idle, so the first connection after inactivity can take longer.

## Share cards

When someone shares a song to Snapchat, the app uploads the picture of the card to `POST /v1/cards`. Snapchat reads it from the song page at `/song/<song id>/<card id>` and puts it on the snap with the link. Cards are held in memory for one hour, at most 50 at a time, and anyone who has the link can open one. The page then sends people on to `/song/`, which opens the song in the app and keeps working after the card is gone.

## Website

The server also serves the files in `site/`: the download page at `/` and the page that opens a song in the app at `/song/`. The same pages answer under `/Auralis-Play/`, because GitHub Pages sends visitors of `kxkxshi.github.io/Auralis-Play` there. The Download button turns on by itself once a published release of this repository contains an APK, whatever its name.

The app links to song pages, and to `/join/<code>` for Listen Together sessions, at `https://auralisplay.me`, a custom domain on this same Render service, because Snapchat shows the address on the snap. If the domain expires, links that were already sent stop working, and `WEBSITE_URL` in `TogetherOnlineEndpoint.kt` has to change.

## Usage stats and admin page

While it is open or playing, the app checks in with `POST /v1/usage` every few minutes. A check-in holds a random id that the phone made itself, the total time it has listened and the app version. It has no name, account or location, and doesn't say what was played. The app says so under **Settings > Privacy**.

The answer tells the phone when to check in again: after 5 minutes, or later when many people are online. Who is online is kept in memory. Everything else is collected there and saved about every 5 minutes, in the same few commands however many phones there are, to stay within the free database's 500,000 commands a month.

The password-protected page at `/admin` shows the downloads, who is online now, the active users, the busiest hours of the day, the versions in use, the listening time of each user and the total. Users are shown as "User 1", "User 2" and so on, in the order they first appeared. Which phones were active on a day, and how many in each hour, is deleted after 60 days. The first use, last use, version and total listening time of each phone are kept.

The downloads come from GitHub and add up all releases. The first 13, from before the app was shared, are left out of the main number and included in the total in brackets.

The page also changes what the app does on every phone. The app asks `GET /v1/config` when it is opened, and carries on as before when there is no answer.

- **Announcement:** a message that each phone shows once, until it is removed or runs out. It can have a button to send a wish, which arrives on the admin page with the name that the person chose to give. A phone can send 3 wishes a day.
- **Special themes:** a ready-made Christmas, birthday or New Year look, or your own colours and effect, for everyone until the end of a chosen day in India. People can keep their own look under **Settings > Appearance > Special themes**.
- **Feature switches:** turn off a feature that broke, without releasing a new version. The list is in `config.js` and has to match `RemoteFeature` in the app. A phone that can't reach the server turns everything back on after 7 days.

A sign-in lasts 30 days. Changing `STATS_PASSWORD` signs out everyone.

The page needs these environment variables, which are set in the Render dashboard and never in this repository:

- `UPSTASH_REDIS_REST_URL` and `UPSTASH_REDIS_REST_TOKEN`: from a free Redis database at [Upstash](https://upstash.com). The free Render plan keeps no files, so the stats have to live elsewhere.
- `STATS_PASSWORD`: the password for the page, at least 8 characters.

Without them, everything else keeps working.

## Run locally

```powershell
npm install
$env:PUBLIC_URL = "http://localhost:10000"
npm start
```

Run the server tests with `npm test`.
