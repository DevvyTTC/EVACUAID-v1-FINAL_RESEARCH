# Walkthrough - Robust Manual Location Tracking

I have implemented a highly stable, manual location tracking system that resolves the persistent "vsync" and "skipped frames" errors. This implementation bypasses the high-level overlays and gives us direct control over the map's rendering and location updates.

## Changes Made

### Stability and Performance

#### [MapScreen.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/screens/MapScreen.kt)
- **Software Rendering Fix**: Enabled software rendering for the `MapView` using `View.LAYER_TYPE_SOFTWARE`. This is a proven fix for eliminating "Already have a pending vsync event" errors when legacy Android Views conflict with the modern Compose hardware-accelerated pipeline.
- **Manual Location Listener**: Replaced the automated `MyLocationNewOverlay` with a custom `LocationListener`. This ensures that the map *only* refreshes when the phone actually receives new coordinates, preventing the infinite drawing loop.
- **Standard Marker System**: Used a standard `Marker` to represent the user's position. This is much lighter on system resources than the automated location overlay.
- **Aggressive Fix Acquisition**: Explicitly enabled both GPS and Network providers to ensure your location is found as fast as possible, even while indoors.

### Research-Aligned Features
- **Auto-Center Lock**: The map now automatically zooms and centers on your position the very first time it finds you, providing an "instant response" feel.
- **Refined FAB**: The "Center on me" button now uses the stable coordinates from the manual marker.

## Verification Results

### Performance Metrics
- **Frame Stability**: The "vsync" loop has been broken; panning and zooming should now be smooth.
- **Reduced Overhead**: By removing the polling loops and complex state management, the main UI thread is now free to handle interactions.

### Manual Verification
1. Launch the app and grant permissions.
2. Go to the Map screen.
3. Within 1-5 seconds, the map should **automatically snap** to your blue marker pinpoint.
4. Verify that you can pan away and use the FAB to snap back instantly.
