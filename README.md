# BikeNav

BikeNav turns an Android phone into a portrait-or-landscape motorcycle navigation display. It was built and tested on a Realme RMX2001 running Android 11. An iPhone can pair through Safari over the same private hotspot to search for destinations and control navigation. The Realme owns GPS, Mapbox credentials, search, routes, voice, offline data, and the local server.

## Included

- Portrait and landscape dashboards with a rounded map, compact controls, and no app header
- Mapbox driving-traffic route preview and active turn-by-turn guidance
- GPS speed, next maneuver, ETA, remaining distance, route overview, recenter, zoom, and voice mute
- Tappable connection chip for offline maps and iPhone pairing, with green/amber/red availability
- Online Mapbox place autocomplete and locally saved destinations
- Independent Avoid highways and Avoid tolls preferences for new route requests
- Downloadable day/night map styles, map tiles, and driving navigation tiles
- Offline routing/rerouting within downloaded navigation coverage
- QR-paired iPhone Safari remote over a local hotspot
- Foreground location service and keep-screen-awake dashboard

## Repository layout

- `app/` — native Android app (Kotlin, XML views, Mapbox Navigation SDK)
- `remote/` — React + TypeScript + Vite remote served by the Android app
- `docs/` — protocol, design record, and device verification plan
- `local.properties.example` — template for SDK path and Mapbox credentials


## Important limitations

- Mapbox uses a **driving graph**, not motorcycle-specific restrictions. It may not understand scooter engine restrictions, local two-wheel rules, dimensions, or every motorcycle prohibition. Review every route and obey road signs.
- Avoid highways/tolls is best effort. Whenever either option is enabled, the app displays a reminder to review the route. This version cannot reliably inspect every exclusion-violation detail. Offline avoidance behavior must be tested for your region.
- Offline routing requires downloaded coverage for the origin, destination, and likely reroute corridor. Live traffic, incidents, online search, and online synthesized voices require internet. Android text-to-speech is the offline voice fallback.
- Offline search only searches saved destinations. General Mapbox Offline Search is not included.
- Offline map data can expire, must be refreshed, and is limited by storage and Mapbox tile-pack limits. Deletion may leave packs until TileStore cleanup.
- The iPhone remote uses local HTTP/WS on a **trusted private hotspot**, not public Wi-Fi. It has pairing authentication, but it does not provide HTTPS confidentiality against a hostile local network.
- A LAN HTTP page is not a secure browser context. Add to Home Screen is offered, but service-worker offline caching and cold launch without internet are **not guaranteed**. Keep Safari open during a ride. Reload/reconnect works while the hotspot and Realme server remain available.
- This is not an Android Auto projection app and does not install a native iOS app.

## 1. Mapbox credentials

Create a Mapbox account and review [Mapbox pricing](https://www.mapbox.com/pricing/). Free-tier limits and paid usage depend on the Maps, Navigation, Search, and Voice services used.

Create:

1. A **public token** (normally `pk…`) for runtime Maps/Navigation/Search/Voice and offline downloads.
2. A **secret downloads token** (normally `sk…`) with only **`DOWNLOADS:READ`** for Gradle dependency downloads.

Copy `local.properties.example` to `local.properties` and fill in:

```properties
sdk.dir=C:\\Users\\YOUR_USERNAME\\AppData\\Local\\Android\\Sdk
MAPBOX_ACCESS_TOKEN=your_public_pk_token
MAPBOX_DOWNLOADS_TOKEN=your_secret_sk_downloads_token
```

`local.properties` is ignored by Git. The secret token is used only for Mapbox Maven authentication. Neither token is sent to Safari. Do not paste tokens into screenshots or logs.

## 2. Build the iPhone remote

The built remote assets are committed under `app/src/main/assets/remote/`, so a fresh clone can assemble the Android app without Node.js. Rebuild them after changing anything in `remote/src/`:

Requires Node.js and npm:

```powershell
cd remote
npm ci
npm run typecheck
npm test
npm run build
cd ..
```

Vite writes the browser assets to `app/src/main/assets/remote/`. Commit the refreshed assets with the source change.

## 3. Build and install on the Realme

Requires JDK 17, Android SDK 35, and ADB. Copy `local.properties.example` to `local.properties` and fill in your SDK path and Mapbox tokens first. From the project root:

```powershell
.\gradlew.bat clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb devices -l
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.bikenav/.ui.MainActivity
```

Or use `:app:installDebug` after a successful build. Allow precise location on the Realme. Notification permission is requested on Android versions that require it. Background-location permission is not requested.

## Release signing

Release builds are unsigned unless these environment variables are set before invoking Gradle:

- `BIKENAV_KEYSTORE_PATH` — absolute path to the `.jks` file
- `BIKENAV_KEYSTORE_PASSWORD`
- `BIKENAV_KEY_ALIAS`
- `BIKENAV_KEY_PASSWORD`

```powershell
.\gradlew.bat :app:assembleRelease
```

Never commit the keystore or its passwords. With signing configured, the APK is written to `app/build/outputs/apk/release/`.

## 4. Pair the iPhone

1. Connect the Realme and iPhone to the iPhone's private hotspot or another trusted private Wi-Fi network.
2. On the Realme, tap the connection chip at the top of the map, choose **iPhone remote**, then **Enable remote**.
3. Scan the QR code with the iPhone camera and open it in Safari. The URL is also shown as a fallback.
4. Keep Safari open. The page reconnects and requests a full state snapshot after Safari suspends it.
5. Optionally use Safari's Share menu and **Add to Home Screen**.

Pairing codes expire after 10 minutes and are single-use. One active controller is allowed. Disabling/re-enabling remote invalidates previous sessions. Search and destination commands are validated on Android; the browser cannot submit arbitrary route coordinates.

## 5. Download offline maps

While parked and connected to the internet:

1. Pan/zoom the Realme map to the required region, approximately 25 km across or less.
2. Tap the connection chip, choose **Offline maps**, name the region, and tap **Download visible area**.
3. Wait for map and navigation tiles to reach **Ready offline**.
4. Test the exact route in airplane mode before relying on it.

Use Wi-Fi for large downloads. The TileStore quota is 2 GB in this first version. Start with a small area because zoom 10–16 map and navigation data can be large. Offline data is downloaded per device and is not bundled or redistributed with BikeNav.

## Safety

Set destinations and adjust settings while parked. The Realme blocks destination editing above walking speed. The iPhone remote is intended for a passenger or use while stopped. Do not interact with either phone while riding. Secure the Realme in a suitable powered mount, manage heat and battery, and keep attention on the road.

## Security

- `local.properties`, signing keys, and build outputs are ignored by Git.
- No Mapbox token is bundled in this repository. Each builder supplies their own tokens.
- The iPhone remote is intended for a trusted private hotspot. It does not provide HTTPS confidentiality against a hostile local network.

## Tests

See `docs/TEST_PLAN.md` for online/offline and device acceptance tests. Run browser checks in `remote/`, then:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:connectedDebugAndroidTest
```

Do not bundle downloaded Mapbox tiles as test fixtures. Offline route tests need real downloaded tiles because Mapbox's test router does not mock offline routes.
