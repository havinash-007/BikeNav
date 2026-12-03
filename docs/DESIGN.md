# BikeNav design record

## Design read

A safety-first motorcycle dashboard for a mounted Realme and a passenger-friendly iPhone remote. The product map and next maneuver are the primary resources. The repeated product idea is **next turn first**: both surfaces give the upcoming action, distance, and ride status the strongest hierarchy.

Dials: **Variance 2 / Motion 1 / Density 6**. Motion is limited to immediate press feedback and loading indicators.

## Style lock

- Surfaces: cool near-black background with one lighter neutral surface family.
- Edges: subtle 1px borders and a 16px outer radius, with smaller concentric nested controls.
- Depth: flat. No decorative shadows, glows, gradients, illustrations, 3D, or stock imagery.
- Type: native Android sans and the iPhone system font. Large tabular speed and maneuver metrics.
- Accent: one high-visibility lime for primary actions and the next-turn banner.
- Controls: at least 44px on the remote and 48dp primary Android controls, explicit pressed/focus states.
- Motion: 120ms ease-out press response only; reduced-motion support on the remote.

## Dashboard chrome

- No app header or top navigation. The map starts at the top edge with 6dp gutters and 12dp corners; panels use 18dp corners.
- Portrait: 66% map, 7% map-control row, 19% navigation panel, 8% three-button bar.
- Landscape: 78% map, 2x2 control panel, 56dp bottom bar with 48dp buttons.
- Offline maps and iPhone remote live behind the connection-status chip, so the dashboard stays uncluttered. Green means online with GPS, amber means partial availability, red means offline with no GPS.
- Mapbox scale bar and compass are disabled so the search pill and status chip stay clear; the Mapbox logo and attribution remain visible.
- The map uses Mapbox `texture_view` plus 12dp top and 8dp bottom corner masks because the default SurfaceView ignores the rounded parent.

## Resource plan

- Lead product reference: [Mapbox's complete turn-by-turn Android example](https://docs.mapbox.com/android/navigation/examples/turn-by-turn-experience/), used for native navigation structure and Mapbox UI behavior.
- Platform behavior: Apple fluid-interface guidance for immediate, interruptible response and native safe-area handling.
- Map: real Mapbox map and navigation layers on Android. The remote intentionally has no map or Mapbox token.
- Fonts: platform-native faces for outdoor legibility and optical sizing. No network font dependency.
- Icons: Mapbox maneuver icons on Android and one Lucide set in Safari. A locally generated BikeNav app mark is used for installation icons.
- Imagery: none beyond the product map and app mark. No decorative illustration or mockup assets.

## Verification record

- React/TypeScript: 20 tests passing, typecheck and production build passing.
- Android: debug and unsigned release builds pass, along with unit tests, lint, and release lint-vital. The prebuilt remote assets are committed so the Android app builds without Node.js.
- Browser mock Android session: pairing, saved recents, Avoid toggle, route preview, start, active guidance, stop confirmation, and search exercised successfully.
- Screenshots reviewed at 390px and 1440px, including route preview and active guidance. No horizontal overflow or page errors.
- Accessibility: native semantic controls, visible focus, 16px mobile inputs, safe areas, dynamic viewport units, reduced motion, accessible stop-dialog focus trapping, and redundant text/icon status cues.
- Refactoring UI diagnostic: 10/10 for the reviewed remote screens. Hierarchy survives grayscale, spacing follows the constrained scale, labels are subordinate to values, content width is bounded, and flat surfaces fit the navigation context.
- Realme dashboard, GPS, Mapbox rendering, foreground service, and landscape layouts were verified on the RMX2001. Landscape controls were revised after screenshot review so they no longer clip. Physical iPhone Safari suspension/touch/hotspot behavior still requires an iPhone test.
