# Auralis Together server

This service relays session state and playback controls between Auralis devices. Audio is streamed by each device; the server does not receive audio.

## Deploy on Render

1. Push this repository to a GitHub repository you control.
2. In Render, choose **New > Blueprint** and connect that repository. Render reads the root `render.yaml` and creates the `auralis-together` service.
3. Wait for the service to become healthy. Its health endpoint is `/health`.
4. In the app, select **Online** when hosting and **Join code** when joining. The app is configured to use `https://auralis-together.onrender.com`.

If Render assigns a different service URL, set `PUBLIC_URL` in the Render service to that HTTPS URL and update `HTTP_URL` in `TogetherOnlineEndpoint.kt` to the same URL before building the app.

Sessions are held in memory and expire after eight hours. Restarting or redeploying the service ends active sessions. The free Render plan may sleep when idle, so the first connection after inactivity can take longer.

## Run locally

```powershell
npm install
$env:PUBLIC_URL = "http://localhost:10000"
npm start
```

Run the server tests with `npm test`.
