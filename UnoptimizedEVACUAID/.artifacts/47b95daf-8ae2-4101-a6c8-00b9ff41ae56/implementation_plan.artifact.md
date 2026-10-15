# Re-implement OSMDroid Map in MapScreen.kt (Research Benchmark Compliant)

## Goal & Research Context

Referencing the research document `msc/Team-Pythagoras-Santiago (NEW TEMPLATE).txt`:
- **Task 4 Metric**: *Map & Evacuation Route Render Time* (From touch event on Map tab -> Complete rendering of map tiles and GPS pin).
- **Objectives**: Re-implement `MapScreen.kt` from scratch with a clean, fast, reliable OSMDroid map engine that satisfies research benchmarks, eliminates Null Island (Ghana) bugs, and avoids recomposition render lag.

## Proposed Changes

### Map Component (`MapScreen.kt`)

#### [MODIFY] [MapScreen.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/screens/MapScreen.kt)

1. **Clean Map Engine Initialization**:
   - Create `MapView(context)` using `TileSourceFactory.MAPNIK`, multi-touch enabled, and hardware GPU acceleration.
   - Set explicit `ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)` bounds on the map view to avoid Compose layout re-measurement loops during tile loading.
   - Set default zoom (`15.0`) and center on Metro Manila regional default coordinates (`GeoPoint(14.3768, 121.0480)`).

2. **GPS Pin & Ghana Null-Island Bug Elimination**:
   - Create user position `Marker(mapView)` with anchor centered at bottom.
   - Initialize `userMarker.position` to default regional coordinates (`14.3768, 121.0480`) and set `userMarker.isEnabled = false` so no marker ever renders at `(0.0, 0.0)` in the ocean off Ghana before a valid GPS fix arrives.
   - Filter out `(0.0, 0.0)` zero-coordinate fixes in `LocationListener.onLocationChanged`.

3. **Instant Last Known Location Fetching**:
   - In `ON_RESUME`, query `getLastKnownLocation` across `GPS_PROVIDER`, `NETWORK_PROVIDER`, and `PASSIVE_PROVIDER`.
   - If a valid cached location exists, immediately update `userMarker.position`, reveal `userMarker.isEnabled = true`, and center map for rapid Task 4 render acquisition.

4. **Lifecycle & Thread Optimization**:
   - Manage map lifecycle in Compose `DisposableEffect`: trigger `onResume()` and location update registration (`2000ms / 2m`) on `ON_RESUME`.
   - Cleanly unregister updates, call `onPause()`, `onDetach()`, and `tileProvider.clearTileCache()` on `onDispose`.

5. **Compose Interop & FAB Pinpointing**:
   - Embed map cleanly via `AndroidView(factory = { mapView }, update = {})` with empty `update` lambda to prevent Compose re-render churn.
   - OpenStreetMap attribution label at bottom-end.
   - FloatingActionButton at bottom-start to center map on user marker position, with fallback to last known location.

## Verification Plan

### Automated Tests
- Execute `gradle_build("app:assembleDebug")` to confirm clean compilation.

### Manual Verification
- Deploy app to Android device or emulator.
- Touch Map tab and verify rapid tile and GPS pin rendering for Task 4 benchmarks.
- Confirm user marker does not appear in Ghana ocean.
