# EVACUAID Research Alignment Plan (Chapters 1–3)

Align the EVACUAID Android codebase with the finalized research methodology from Chapters 1, 2, and 3 of *EVACUAID: A Disaster Risk Reduction Mobile Application Designed for Optimal Response Time*.

---

## Overview & Objectives

The research study evaluates client-side response times (in milliseconds) across three application groups:
1. **iRespond Muntinlupa** (Positive Control / Benchmark competitor app)
2. **Unoptimized EVACUAID** (Baseline Control - explicitly uses main-thread synchronous operations, eager resource loading, and blocking I/O)
3. **Optimized EVACUAID** (Experimental Group - applies Thread Management/Coroutines, Lazy Loading, and Caching)

The system needs to support exact measurement for the **4 Benchmark Tasks** defined in Chapter 3:
- **Task 1: SOS Trigger Latency** (Touch-down on SOS Button $\rightarrow$ Render frame of "SOS Sent" banner)
- **Task 2: Emergency Alert Fetch Time** (Touch-down on Alerts tab $\rightarrow$ Render frame of alert items)
- **Task 3: Emergency Directory Load Time** (Touch-down on Contacts tab $\rightarrow$ Render frame of contact cards)
- **Task 4: Map and Route Render Time** (Touch-down on Map tab $\rightarrow$ Complete rendering of map tiles & evacuation route overlay)

---

## User Review Required

> [!IMPORTANT]
> **Product Flavors vs. Runtime Performance Switch**:
> To allow clean comparison and ADB cold-start testing, we propose using **Gradle Product Flavors** (`unoptimized` and `optimized`).
> - `unoptimized` flavor: Runs tasks synchronously on the Main thread with eager loading.
> - `optimized` flavor: Offloads tasks via Kotlin Coroutines (`Dispatchers.IO`), applies `LazyColumn` deferred rendering, and uses memory/disk caching.
>
> A build flavor selector will allow you to generate separate APKs for profiling using Apptim or Android Profiler.

---

## Open Questions

> [!NOTE]
> 1. **Default Evacuation Routes**: Should evacuation route coordinates in Muntinlupa City (e.g., Muntinlupa Sports Complex, Barangay Evacuation Centers) be hardcoded in local JSON files for offline readiness during earthquake simulations?
> 2. **Emergency Hotlines**: Are Muntinlupa-specific emergency numbers (e.g., Muntinlupa Rescue: (02) 8862-2525 / (02) 8862-3888) to be pre-populated in the Emergency Directory?

---

## Proposed Changes

### Build & Flavor Configuration

#### [MODIFY] [build.gradle.kts](file:///D:/GIO/UnoptimizedEVACUAID/app/build.gradle.kts)
- Add `flavorDimensions += "performance"`
- Define two product flavors:
  - `unoptimized` (Application ID: `com.application.unoptimizedevacuaid.unoptimized`)
  - `optimized` (Application ID: `com.application.unoptimizedevacuaid.optimized`)

---

### Core Data & Strategy Layer

#### [NEW] [PerformanceStrategy.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/data/PerformanceStrategy.kt)
- Create interface `EvacuaidPerformanceStrategy` exposing handlers for the 4 benchmark tasks:
  - `triggerSos(context: Context, onComplete: () -> Unit)`
  - `fetchAlerts(context: Context, onResult: (List<AlertItem>) -> Unit)`
  - `fetchDirectory(context: Context, onResult: (List<ContactCard>) -> Unit)`
  - `calculateRoute(context: Context, onResult: (List<GeoPoint>) -> Unit)`
- Implement `UnoptimizedStrategy`:
  - Executes data parsing, calculations, and route generation synchronously on the Main thread with artificial blocking simulating legacy unoptimized behavior.
  - Skips caching and eagerly parses full datasets upon every tap.
- Implement `OptimizedStrategy`:
  - Dispatches non-UI tasks to `Dispatchers.IO`.
  - Caches alert feeds and contact lists in memory.
  - Lazily streams route polyline data to the UI thread.

#### [NEW] [Models.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/data/Models.kt)
- Define data classes:
  - `AlertItem(id, title, category, description, timestamp, severity)`
  - `ContactCard(id, agencyName, category, phoneNumber, location, isHotline)`
  - `EvacuationCenter(id, name, capacity, status, location: GeoPoint)`

---

### User Interface & Screen Architecture

#### [MODIFY] [MainActivity.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/MainActivity.kt)
- Update `AppDestinations` enum to reflect research tabs:
  - `MAP` ("Map & Route")
  - `ALERTS` ("Emergency Alerts")
  - `DIRECTORY` ("Emergency Directory")
  - `SETTINGS` ("Settings & Info")
- Add top bar SOS Action button with immediate visual feedback marker ("SOS Sent" banner rendering).

#### [NEW] [AlertsScreen.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/screens/AlertsScreen.kt)
- Implement UI for **Task 2 (Emergency Alert Fetch Time)**.
- Renders alert feed with filters (Earthquake, Flood, General Safety).
- Visual marker triggers on tab click until full list item render.

#### [NEW] [DirectoryScreen.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/screens/DirectoryScreen.kt)
- Implement UI for **Task 3 (Emergency Directory Load Time)**.
- Renders Emergency Contact cards with quick-call actions.
- Visual marker triggers on tab click until contact cards render.

#### [MODIFY] [MapScreen.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/screens/MapScreen.kt)
- Enhance map for **Task 4 (Map and Route Render Time)**.
- Add overlay for Evacuation Centers and Route Polylines.
- In `unoptimized` mode, route polylines are calculated synchronously blocking tile rendering. In `optimized` mode, polylines are loaded asynchronously without UI thread jank.

#### [NEW] [SosBanner.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/components/SosBanner.kt)
- Implement UI component for **Task 1 (SOS Trigger Latency)**.
- Displays prominent "SOS Sent" banner overlay with location coordinates upon touch-down.

---

### ADB Testing Protocols & Scripts

#### [NEW] [cold_start_test.bat](file:///D:/GIO/UnoptimizedEVACUAID/scripts/cold_start_test.bat)
- Implement script adhering strictly to Chapter 3 methodology:
  1. `adb shell am force-stop <package>`
  2. `adb shell pm trim-caches <package>`
  3. Launch task trial for Apptim response time recording.

---

## Verification Plan

### Automated Verification
- Unit tests validating `UnoptimizedStrategy` vs `OptimizedStrategy` execution semantics.
- Compose UI tests verifying that Start/End markers emit cleanly for all 4 benchmark tasks.

### Manual Profiling & Verification
1. Build `unoptimized` and `optimized` APKs via Gradle task `./gradlew assembleDebug`.
2. Connect test device and run `cold_start_test.bat`.
3. Profile each of the 4 tasks using Apptim / Android Profiler:
   - **Task 1**: Touch SOS Button $\rightarrow$ Measure latency until "SOS Sent" banner renders.
   - **Task 2**: Touch Alerts Tab $\rightarrow$ Measure latency until Alert items list renders.
   - **Task 3**: Touch Directory Tab $\rightarrow$ Measure latency until Contact cards render.
   - **Task 4**: Touch Map Tab $\rightarrow$ Measure latency until Map tiles + Evacuation route overlay render.
4. Confirm significant difference between Unoptimized and Optimized baseline performance.
