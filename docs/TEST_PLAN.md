# BikeNav verification plan

Perform interactive tests while parked, never while riding.

## Build and device checks

- [ ] `npm ci`, `npm run typecheck`, `npm test`, and `npm run build` pass in `remote/`.
- [ ] `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` passes.
- [ ] APK installs on RMX2001, Android 11/API 30, without Mapbox credentials appearing in logs.
- [ ] Cold start explains location use; denial does not crash or start location guidance.
- [ ] Free drive shows puck, GPS state, km/h, map attribution, and keep-awake behavior.
- [ ] Activity closure leaves the foreground navigation service and notification running; Stop ends it.

## Search and navigation

- [ ] Realme and iPhone online autocomplete return places and build a route preview.
- [ ] Empty search shows saved destinations. Offline text search returns saved matches only, with an explicit limitation label.
- [ ] Route preview shows distance, duration, and online/on-device origin.
- [ ] Start displays maneuvers, voice, ETA, remaining distance, and speed; Stop clears them after confirmation.
- [ ] Mute persists across process restarts and does not acquire audio focus for new prompts while muted.
- [ ] Avoid highways and Avoid tolls independently add the correct route exclusions for new requests.
- [ ] Enabling either Avoid option produces the generic best-effort warning on dashboard and remote; no route is called restriction-free.
- [ ] Off-route updates replace the active route, progress, and warning state.
- [ ] Manual map pan stops following; Recenter restores following; Overview frames the route.
- [ ] Realme destination editing is blocked above 2.8 m/s; remote is used only by a passenger or while parked.

## Offline regions

- [ ] Oversized visible areas are rejected before download.
- [ ] Region downloads day/night styles, map tiles, and navigation tiles with progress and cancel.
- [ ] Downloaded regions survive process restart; delete removes the region entry.
- [ ] Airplane mode renders both styles inside downloaded bounds/zooms and preserves attribution/route layers.
- [ ] Airplane-mode route between saved points inside downloaded coverage builds on-device and gives guidance.
- [ ] Deliberate off-route deviation reroutes within downloaded coverage.
- [ ] Outside coverage produces a clear error, not a false offline-success claim.
- [ ] Android TTS speaks instructions with internet disabled and the required language voice installed.
- [ ] Avoidance combinations are tested offline. If unsupported or ignored, UI/docs mark them online-only before release.

## iPhone remote and security

- [ ] QR and manual URL pairing work on the same private hotspot.
- [ ] Missing, wrong, expired, and reused pairing tokens are rejected.
- [ ] Only one active controller is allowed; replacing/disabling it disconnects the old client.
- [ ] Malformed, oversized, unknown, and excessive-search messages are rejected without crashing.
- [ ] `/health` exposes only generic status/protocol; navigation state requires authenticated WebSocket access.
- [ ] Browser never receives either Mapbox token and cannot submit arbitrary destination coordinates.
- [ ] Remote search, saved selection, route preview, start/stop, mute, recenter, overview, zoom, and avoid toggles synchronize both ways.
- [ ] Disconnected, pending, stale-state, and error states are visible and accessible in Safari.
- [ ] Safari suspend/resume reconnects and obtains a fresh complete state snapshot.
- [ ] With internet unavailable but hotspot active, loaded remote still controls navigation and searches saved places.
- [ ] Process restart preserves saved destinations/offline data and invalidates old remote sessions.

## Remote UI checks

- [ ] 390px iPhone-width layout has no horizontal overflow and handles long place names/addresses.
- [ ] Every touch target is at least 44px, keyboard focus is visible, inputs remain at least 16px, and browser zoom is not disabled.
- [ ] Dynamic viewport and safe-area insets keep controls visible around Safari chrome and the home indicator.
- [ ] Reduced-motion preference suppresses nonessential movement; connection/status is not conveyed by color alone.
- [ ] Real iPhone hardware testing is still required. Desktop emulation does not verify Safari suspension, safe areas, touch feel, or hotspot behavior.
