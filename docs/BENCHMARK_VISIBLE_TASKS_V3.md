# Visible-task benchmark repair — 2026-11-05

This supersedes earlier contacts, first-map-frame and synthetic-route outcome instructions. The manuscript is not edited. Both application variants use the same measurement definitions; UnoptimizedEVACUAID retains its eager result list, while OptimizedEVACUAID retains its lazy result list. This repair does not establish a broader optimization treatment or a performance improvement.

## Four tasks

| Task ID | Start | Success |
| --- | --- | --- |
| `sos` | Existing touch-down event | Research server acknowledgement displayed |
| `alerts` | Existing touch-down event | Research alert result viewport committed |
| `route_display` | Touch-down on Route Display; fixed origin already supplied | Live OSRM route returned and its polyline plus road-distance information drawn, then frame committed |
| `map_readiness` | Touch-down on Evacuation Map Display | All tiles counted in the drawn viewport are current, then frame committed |

The live walking benchmark uses a fixed simulated origin (14.3900, 121.0430) and the Muntinlupa Sports Complex destination (14.383257000150186, 121.05268195864382). GPS acquisition and destination selection are excluded. Map Display starts after the benchmark activity is ready, on touch-down, and includes mounting the map, tile retrieval for the current cache state, and drawing the viewport. General app startup is excluded. It uses the same OSRM source and map component as the normal app, but a controlled diagnostic entry point. It is not a measurement of the whole user journey. Route availability, road safety and emergency suitability are not established by this test.

`route_overlay` and `map_failure` remain explicit drawing diagnostics only. They are absent from all default schedules. `contacts` and the obsolete split `live_routing` task are rejected; neither is silently relabeled as Route Display.

## Apptim Marks and route completion

Both benchmark apps write Apptim START and successful STOP markers at the existing monotonic timer boundaries for the four benchmark tasks. Each event name identifies the task, session and timer token. App timestamps remain in the runner CSV. Errors, cancellations and timeouts remain runner outcomes and do not emit a successful STOP. The route completion callback is registered only once the map overlay and the walking-distance text have both passed their draw hooks. Confirm this visually on the study phone, since a frame commit is a rendering signal.

On the Galaxy A8 Star, record two attempts in one Apptim session, with a force-stop and relaunch between attempts. Check Logs → events.tsv for both pairs, compare against trials.csv and review the video. The current runner clears Logcat before each trial. If earlier marks disappear, repeat with manual force-stop/relaunch without clearing Logcat to isolate the cause. Save APK SHA-256 values, the source/build ID, logs and video before formal testing.

## Defects fixed

- osmdroid 6.1.20 draws overlays in `MapView.dispatchDraw`; watching `onDraw` did not observe the correct completion point.
- The old map benchmark disabled tile loading and the tile layer. Map and Route Display now enable real map tiles.
- The old pilot route task drew a synthetic line and excluded retrieval. `route_display` now retains a single timer through retrieval and rendering, with no synthetic fallback on route failure.
- The normal Services screen replaces Test contacts with a Route Display shortcut to the map. The benchmark activity exposes the selected route task through its automation semantics.
- Both default configs, the paired config and the phase-3 pilot now select exactly four tasks.
- Session IDs and protocol 3 identify completion events. Old first-frame events, wrong endpoints and events from another attempt cannot pass as new results.
- Blank/incomplete maps, missing frame commits, unavailable routes and timeouts remain failed attempts. Failure logs and screenshots are collected where ADB permits; no failed CSV row is discarded.
- CI checks both Android projects, compiles their instrumentation tests and runs both host test suites. Gradle distribution download timeout increased from 10 to 60 seconds after the preceding CI run failed during download.

The map threshold is all currently drawn viewport tiles, excluding expired, scaled and missing tiles. A frame-commit callback is an Android rendering signal, not an optical measurement of screen scanout. Verify the endpoint visually on the study phones before formal collection.

## Rebuild and run on Windows

Keep prior results intact. Update the existing development checkout with a fast-forward pull; resolve any local changes before proceeding. Run from `D:\test_experiment`:

```powershell
git switch codex/evacuaid-shared-server-variants
git pull --ff-only
$buildId = git rev-parse --short HEAD
Set-Location .\UnoptimizedEVACUAID
.\gradlew.bat "-PbuildId=$buildId" testDebugUnitTest assembleDebug assembleBenchmark lintDebug lintBenchmark
adb -s YOUR_DEVICE_SERIAL install -r .\app\build\outputs\apk\benchmark\app-benchmark.apk
python .\benchmarks\run.py plan --config .\benchmarks\phase3-pilot.json --device YOUR_DEVICE_SERIAL
python .\benchmarks\run.py run --config .\benchmarks\phase3-pilot.json --device YOUR_DEVICE_SERIAL --out "benchmark-results\visible-v3-$(Get-Date -Format yyyyMMdd-HHmmss)"
```

Replace `YOUR_DEVICE_SERIAL` with the actual ADB serial. Keep the existing shared research server running and the existing `EVACUAID_RESET_KEY` setup. Retain the same `researchServerUrl` Gradle override used for your physical phone, if any; the default URL is emulator-only. For USB reverse transport, keep your established USB/server configuration. An APK must be rebuilt and reinstalled: pulling Python files alone cannot fix the installed app.

The Gradle build type is `benchmark`, and its output is `app-benchmark.apk`; there is no `benchmarkDebug` build type in this repository. The ordinary `debug` APK does not contain `BenchmarkActivity`. Both APK types include the shared map/Services fixes.

Repeat the build/install in `OptimizedEVACUAID` before using `benchmarks/paired.json` from repository root. The one-phone pilot schedules eight attempts; the paired default schedules forty attempts per phone.

## Device acceptance checks

- [ ] Build and install both fresh benchmark APKs with the same source build ID.
- [ ] Confirm no Contacts task is scheduled and Route Display is visible.
- [ ] Map success: confirm visible tiles and `map_tiles_frame_commit` with nonempty elapsed/start/end fields.
- [ ] With no usable tile cache and tile network unavailable, confirm blank map is a failed attempt, never `ok`.
- [ ] With some tiles missing, confirm incomplete map is not accepted.
- [ ] Route success: confirm returned line and road-distance text, endpoint `route_display_frame_commit`.
- [ ] Disable route connectivity: confirm `unavailable` or `timeout`, with no synthetic line substituted.
- [ ] Verify accessibility activation and ordinary touch both produce one completion event.
- [ ] Confirm background/close cancels outstanding work and the next attempt has a different session ID.
- [ ] Record and match tile-cache state and connectivity across variants before formal comparison. A cold process does not clear disk tile cache; this runner intentionally preserves existing cache.

Local validation: 10 unoptimized and 9 optimized Python host tests passed, including mock-ADB collection for map and route. Added Kotlin tile-threshold unit tests and a device regression test for draw callbacks versus disabled tiles. This workspace has no Android SDK or attached phone; Android compilation and device acceptance must be reported separately from host-test success.

Reference for the rendering hook: https://github.com/osmdroid/osmdroid/blob/osmdroid-parent-6.1.20/osmdroid-android/src/main/java/org/osmdroid/views/MapView.java
Reference for tile states: https://github.com/osmdroid/osmdroid/blob/osmdroid-parent-6.1.20/osmdroid-android/src/main/java/org/osmdroid/tileprovider/TileStates.java

## GitHub validation completed

Source commit `5174383cc9269bfc138b9654488e49c734b861f9` passed both Android matrix jobs: `testDebugUnitTest`, `assembleDebug`, `assembleBenchmark`, `assembleDebugAndroidTest`, `lintDebug`, and `lintBenchmark`. APKs and reports are attached to [Android build run 42048226288](https://github.com/mikumikudayoo/test/actions/runs/42048226288). Both host suites (19 tests total) and the eight-attempt pilot plan passed [host run 42048226263](https://github.com/mikumikudayoo/test/actions/runs/42048226263).

Instrumentation tests were compiled, not executed on a device. No physical-phone timing or visual map/route acceptance result is claimed.
