# BikeNav project guide

## Architecture

- `app/`: native Android app for the Realme, Kotlin, XML views, View Binding, Mapbox Navigation SDK 3.36.
- `remote/`: iPhone Safari remote, React + TypeScript + Vite PWA.
- `docs/PROTOCOL.md`: authoritative local pairing, command, and state protocol.
- The Android app owns navigation, Mapbox credentials, search, routing, offline data, and the local server. The iPhone is only a remote client.

## Local setup

1. Copy `local.properties.example` to `local.properties` and fill in the SDK path and both Mapbox tokens.
2. Keep `MAPBOX_DOWNLOADS_TOKEN` secret and only use it for Gradle repository authentication.
3. Never send either token to the browser remote or commit `local.properties`.
4. Build the remote with `npm ci && npm run build` in `remote/` before assembling Android. Vite writes static files to `app/src/main/assets/remote/`.

## Design and safety

- Motorcycle/scooter routing uses the driving profile. Avoid-highway and avoid-toll options apply to new route requests.
- The next maneuver is the dominant UI element. Use large, high-contrast, glanceable information and minimal riding-time interactions.
- Destination editing on the Realme is blocked while moving. The iPhone remote is intended for a passenger or use while parked.
- Offline navigation works only in regions downloaded in advance. Online search, traffic, incidents, and synthesized online voices require connectivity; Android text-to-speech is the offline voice fallback.

## Verification

- Remote: `npm ci`, `npm run typecheck`, `npm test`, `npm run build` in `remote/`.
- Android: `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` from the project root.
- Install on the connected device with `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
- Test pairing, commands, reconnects, expired pairing tokens, offline recents, and airplane mode in a downloaded region. Never perform interactive UI testing while riding.
