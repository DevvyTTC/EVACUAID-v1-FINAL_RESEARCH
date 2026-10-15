# Implement OSMDroid Map in MapScreen

This plan outlines the steps to integrate OSMDroid into the project and display an online map in `MapScreen.kt` using Jetpack Compose.

## Proposed Changes

### Configuration & Dependencies

#### [MODIFY] [libs.versions.toml](file:///D:/GIO/UnoptimizedEVACUAID/gradle/libs.versions.toml)
- Add the OSMDroid version and library definition.

#### [MODIFY] [build.gradle.kts](file:///D:/GIO/UnoptimizedEVACUAID/app/build.gradle.kts)
- Add the OSMDroid dependency to the `app` module.

#### [MODIFY] [AndroidManifest.xml](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/AndroidManifest.xml)
- Add `ACCESS_NETWORK_STATE` permission, which is required by OSMDroid to manage tile downloading and connectivity.

### UI Implementation

#### [MODIFY] [MapScreen.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/screens/MapScreen.kt)
- Implement `OSMMapView` composable using `AndroidView`.
- Initialize OSMDroid configuration (User-Agent) using `LocalContext`.
- Add basic map controls:
    - Multi-touch (zoom) support.
    - Default tile source (OpenStreetMap).
    - Default zoom level and center point.
- Handle lifecycle events (`onResume`, `onPause`) to ensure the `MapView` functions correctly.

## Verification Plan

### Automated Tests
- N/A (UI integration usually verified manually first).

### Manual Verification
- Deploy the app to a device or emulator.
- Navigate to the "Map" screen.
- Verify that the OpenStreetMap tiles load correctly (requires internet).
- Verify that zooming and panning work as expected.
- Verify that the app doesn't crash on pause/resume.
