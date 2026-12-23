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

The server also serves the files in `site/`: the download page at `/` and the page that opens a song in the app at `/song/`. The same pages answer under `/Auralis-Play/`, because GitHub Pages sends visitors of `kxkxshi.github.io/Auralis-Play` there. The Download button turns on by itself once a published release of this repository contains `Auralis.apk`.

The app links to song pages, and to `/join/<code>` for Listen Together sessions, at `https://auralisplay.me`, a custom domain on this same Render service, because Snapchat shows the address on the snap. If the domain expires, links that were already sent stop working, and `WEBSITE_URL` in `TogetherOnlineEndpoint.kt` has to change.

## Active users

Once a day, when it is opened, the app sends a random id to `POST /v1/active`. The id is made on the phone and is not linked to an account, a name or what someone plays. It is added to a Redis HyperLogLog for that day, which can say how many different ids it has seen but not which ones. Days are deleted after 60 days. People can turn the count off in the app under **Settings > Privacy**.

The password-protected page at `/stats` shows the users today, in the last 7 days and in the last 30 days. It needs these environment variables, which are set in the Render dashboard and never in this repository:

- `UPSTASH_REDIS_REST_URL` and `UPSTASH_REDIS_REST_TOKEN`: from a free Redis database at [Upstash](https://upstash.com). The free Render plan keeps no files, so the counts have to live elsewhere.
- `STATS_PASSWORD`: the password for the page, at least 8 characters.

Without them, everything else keeps working.

## Run locally

```powershell
npm install
$env:PUBLIC_URL = "http://localhost:10000"
npm start
```

Run the server tests with `npm test`.
