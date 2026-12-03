# BikeNav local remote protocol

All traffic stays on the local Wi-Fi/hotspot network. The Realme serves the remote on port `8765`. No Mapbox token is sent to the iPhone.

## Pairing

The Android app displays a QR code containing:

```text
http://REALME_LOCAL_IP:8765/#pair=SHORT_LIVED_PAIRING_TOKEN
```

The remote reads the token from the URL fragment and sends:

```http
POST /pair
Content-Type: application/json

{"pairingToken":"..."}
```

A successful response is:

```json
{"sessionToken":"...","websocketPath":"/ws?session=..."}
```

The remote stores the session token in `sessionStorage`, removes the pairing token from the address bar, and opens the WebSocket. Pairing tokens expire after 10 minutes and are single-use. Session tokens last for the current Android app process and only one active controller is allowed. Every connection and command requires a valid session token. The server uses constant-time token comparisons, bounded messages, schema validation, and search rate limiting.

## Destination shape

```json
{
  "id": "stable-id",
  "name": "Place name",
  "address": "Place address",
  "latitude": 12.9716,
  "longitude": 77.5946
}
```

## Client commands

Every command has a unique `requestId` and one of these `command` values:

- `search`: `query` string. Requires internet on the Realme.
- `selectSearchResult`: `id` string from the latest Android-issued search results. Requests a route preview. Arbitrary browser-supplied coordinates are rejected.
- `selectSavedDestination`: `id` string from the Android-saved destinations. Works offline when downloaded routing coverage is available.
- `startNavigation`: starts guidance for the previewed route.
- `stopNavigation`: clears the route and returns to free-drive mode.
- `setMuted`: `muted` boolean.
- `recenter`: follows the rider's location.
- `overview`: frames the current route.
- `zoom`: `direction`, either `in` or `out`.
- `setAvoidHighways`: `avoid` boolean; applies to subsequent route requests.
- `setAvoidTolls`: `avoid` boolean; applies to subsequent route requests.
- `ping`: requests a state snapshot.

Example:

```json
{
  "type": "command",
  "requestId": "01J...",
  "command": "search",
  "query": "Bengaluru Palace"
}
```

## Android messages

A full state snapshot is sent after pairing and after every relevant state change:

```json
{
  "type": "state",
  "revision": 12,
  "phase": "IDLE",
  "online": true,
  "locationAvailable": true,
  "muted": false,
  "avoidHighways": false,
  "avoidTolls": false,
  "searching": false,
  "destination": null,
  "searchResults": [],
  "recents": [],
  "nextInstruction": "",
  "nextDistanceMeters": null,
  "speedMetersPerSecond": null,
  "distanceRemainingMeters": null,
  "durationRemainingSeconds": null,
  "etaEpochMillis": null,
  "routeDistanceMeters": null,
  "routeDurationSeconds": null,
  "message": ""
}
```

`phase` is one of `IDLE`, `ROUTE_LOADING`, `ROUTE_PREVIEW`, `NAVIGATING`, or `ERROR`.

Successful commands receive:

```json
{"type":"ack","requestId":"01J..."}
```

Failures receive:

```json
{"type":"error","requestId":"01J...","code":"SEARCH_UNAVAILABLE","message":"Connect the Realme to the internet to search. Recent destinations remain available."}
```

State revisions increase monotonically during an app process. The remote discards stale snapshots, reconnects with backoff, and displays disconnected and pending states explicitly.
