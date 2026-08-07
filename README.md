# C-ARTS Inauguration App and Launch Display

This repository contains the complete C-ARTS inauguration experience:

- a fullscreen Android controller with a physical-style launch button, progress meter, sound, vibration, and permanent post-launch lock;
- a responsive public display website with curtains, Arabic Bismillah, countdown, celebration animations, applause, and a smooth redirect; and
- the serverless synchronization API that connects the Android app to the display.

The website is a standard Next.js project prepared for Vercel. Launch events are stored in Upstash Redis so the Android app and the display can communicate reliably across Vercel serverless instances.

## How the launch works

```mermaid
sequenceDiagram
    participant Tablet as Android tablet
    participant API as Vercel API
    participant Display as Website display
    participant Redis as Upstash Redis

    Display->>API: Poll /api/latest
    Tablet->>API: POST /api/trigger
    API->>Redis: Save launch event
    API-->>Tablet: 202 Accepted
    Display->>API: Poll /api/latest
    API->>Redis: Read latest event
    API-->>Display: Launch event
    Display->>Display: Curtains → Bismillah → 3, 2, 1 → celebration
    Display->>Display: Redirect to C-ARTS Digital
```

## Repository structure

| Path | Purpose |
| --- | --- |
| `app/` | Website UI and Vercel API routes |
| `lib/` | Upstash Redis storage and launch-request authorization |
| `public/` | Curtain, confetti, party-popper, audio, font, and social-preview assets |
| `android/` | Complete Android Studio/Gradle project |
| `.env.example` | Required and optional website environment variables |
| `vercel.json` | Vercel framework configuration |

## Deploy the website to Vercel

### 1. Import the repository

1. Sign in to [Vercel](https://vercel.com/).
2. Select **Add New → Project**.
3. Import `hasankhhan/inauguration-app-to-site` from GitHub.
4. Keep the root directory as `.` and the detected framework as **Next.js**.

### 2. Add Upstash Redis

The synchronization API needs persistent storage. Add an Upstash Redis database through the [Upstash integration for Vercel](https://upstash.com/docs/redis/howto/vercelintegration), connect it to this Vercel project, and confirm that these variables appear in the project settings:

```text
UPSTASH_REDIS_REST_URL
UPSTASH_REDIS_REST_TOKEN
```

Upstash adds those variables automatically when the integration is connected. Redeploy the Vercel project after adding or changing environment variables.

### 3. Configure the ceremony

Add these variables in **Vercel → Project → Settings → Environment Variables**:

| Variable | Required | Purpose |
| --- | --- | --- |
| `UPSTASH_REDIS_REST_URL` | Yes | Upstash Redis REST endpoint |
| `UPSTASH_REDIS_REST_TOKEN` | Yes | Upstash Redis server token |
| `LAUNCH_API_TOKEN` | Recommended | Shared private value accepted by `/api/trigger` |
| `NEXT_PUBLIC_TARGET_URL` | No | Final redirect; defaults to `https://www.c-artsdigital.com/login` |

Use a long random value for `LAUNCH_API_TOKEN`. The same value must be supplied when building the Android APK. If this variable is omitted, the launch endpoint works without a token.

### 4. Deploy and verify

Select **Deploy**. When the deployment finishes, open:

```text
https://YOUR-PROJECT.vercel.app/api/health
```

A working installation returns:

```json
{"ok":true,"storage":"connected"}
```

Then open the site itself and leave it fullscreen on the audience display.

## Build the Android APK

### Requirements

- Android Studio, or Android SDK command-line tools
- JDK 17
- Internet access during the first Gradle build

The app is locked to landscape and supports Android 7.0/API 24 and newer.

### Windows build command

From PowerShell:

```powershell
cd android
./build-apk.ps1 `
  -WebsiteUrl "https://YOUR-PROJECT.vercel.app" `
  -LaunchApiToken "THE-SAME-LAUNCH-API-TOKEN-FROM-VERCEL"
```

If `LAUNCH_API_TOKEN` was not configured in Vercel, omit `-LaunchApiToken`.

The installable debug APK is created at:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

Transfer the APK to the tablet and install it, or use:

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The website URL and launch token are compiled into the APK at build time. Rebuild the APK whenever either value changes.

## Test the website without the Android app

Keep the deployed website open in one browser window. In PowerShell, run:

```powershell
$site = "https://YOUR-PROJECT.vercel.app"
$token = "THE-SAME-LAUNCH-API-TOKEN-FROM-VERCEL"
$body = @{
  eventId = [guid]::NewGuid().ToString()
  startedAt = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
  progressDurationMs = 9200
  celebrationDurationMs = 4200
} | ConvertTo-Json

Invoke-RestMethod `
  -Method Post `
  -Uri "$site/api/trigger" `
  -Headers @{ "X-Launch-Token" = $token } `
  -ContentType "application/json" `
  -Body $body
```

Remove the `-Headers` line when no launch token is configured. The website should begin the ceremony within the next polling interval.

## Event-day operation

1. Put the display laptop and Android tablet on reliable internet connections.
2. Open the Vercel website on the laptop and switch the browser to fullscreen.
3. Confirm the default closed curtains and official launch text are visible.
4. Open the Android app on the tablet; it will stay in landscape.
5. Press the red button once.
6. The Android progress meter fills while the website performs the synchronized ceremony.
7. The Android button remains permanently disabled for that app session.
8. The website redirects to the configured C-ARTS Digital URL after the celebration.

For the final rehearsal checklist, see [docs/EVENT-DAY-CHECKLIST.md](docs/EVENT-DAY-CHECKLIST.md).

## Customize the experience

- **Final redirect:** change `NEXT_PUBLIC_TARGET_URL` in Vercel and redeploy.
- **Website timing:** edit the timing constants near the top of `app/page.tsx`.
- **Android progress timing:** keep `SEQUENCE_COMPLETE` in `android/app/src/main/java/com/hassan/boombutton/MainActivity.java` aligned with the website's `MIN_PRE_CELEBRATION_MS`.
- **Official wording:** edit the official copy in both `app/page.tsx` and `MainActivity.java`.
- **Animations and sounds:** replace files under `public/lottie/` or `public/audio/` while preserving their filenames, or update their references in `app/page.tsx`.

## Local website development

Copy `.env.example` to `.env.local`, provide real Upstash credentials, and run:

```powershell
npm install
npm run dev
```

Open [http://localhost:3000](http://localhost:3000). Before submitting changes, run:

```powershell
npm run lint
npm run build
```

## Troubleshooting

| Problem | Check |
| --- | --- |
| `/api/health` returns 503 | Upstash variables are missing, incorrect, or were added without a redeploy |
| Website does not react to the tablet | APK website URL, `LAUNCH_API_TOKEN`, internet connection, and `/api/health` |
| `/api/trigger` returns 401 | The APK token and Vercel `LAUNCH_API_TOKEN` do not match |
| Ceremony starts only after refreshing | Keep the display page open before pressing the Android button; verify browser network access |
| Sound does not play | Interact once with the display page before the ceremony; browsers may block uninitiated audio |
| APK installs but cannot reach the website | Build it with the HTTPS Vercel production URL, not a local development URL |
| Final page is wrong | Update `NEXT_PUBLIC_TARGET_URL` in Vercel and redeploy |

## Security notes

- Never commit `.env.local`, Upstash tokens, signing keys, or keystores.
- `LAUNCH_API_TOKEN` prevents casual or accidental triggering but is embedded in the APK and should not be treated as a high-security credential.
- Rotate the launch token and rebuild the APK if it is shared outside the event team.
- The current API keeps launch events in Redis for 24 hours and validates event identifiers and sequence durations.

Third-party asset and package notices are recorded in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
