# EVACUAID — optimized candidate

Duplicated **after** integrating the shared FastAPI server into \`UnoptimizedEVACUAID\`. This app has a separate Android application ID (\`com.application.optimizedevacuaid\`), build label (\`optimized-candidate\`), and app title so both candidates can be installed on the same Android device. The same server/API, synthetic SOS fixture, contacts, map, routing, and test configuration are used.

**Only source-level treatment introduced here:** eager rendering of SOS/alert/contact result rows in the baseline was replaced by \`LazyColumn\` viewport-driven row composition in this copy. Network operations and correctness-related background I/O remain identical in both. Because the result lists contain only three entries, no meaningful speed improvement is expected or claimed without actual measurement. Broader optimization techniques require an explicitly approved treatment definition.

Run exactly the same Gradle tasks as the baseline from this folder, passing the **same** \`-PresearchServerUrl=http://LAN_IP:8000\` (or using emulator default \`http://10.0.2.2:8000\`) and a versioned \`-PbuildId\`. This is a **candidate**, not a validated faster build. Compare only after compilation, emulator/device testing, instrumentation calibration and equivalent backend state checks.

The shared test backend is located at \`../server/\`; it must never contact actual emergency responders or store real user locations.


## Phase 2–3 optimized development-phone pilot (November 7, 2026)

- The `benchmark-results/` directory is **generated output**, intentionally ignored by Git. It is absent in a clean download. `benchmarks/run.py run --out benchmark-results/<new-name>` creates this directory and its parent automatically, and refuses to overwrite existing runs.
- `benchmarks/phase3-pilot.json` is the two-trial **optimized** pilot: `sos`, `alerts`, `route_display`, `map_readiness`. It uses `com.application.optimizedevacuaid`; **do not copy** the unoptimized JSON without changing the variant's ID. `benchmarks/config.json` stays as the provisional five-trial plan and must not be used inadvertently for the 8-attempt pilot.
- The optimized app shares the **one** local research server in `../server/`. It must use the same server IP, version and synthetic fixture dataset as the unoptimized candidate. The host collector uses `http://127.0.0.1:8000` for test fixture resets, while the phone must reach the PC LAN IP in the Android APK.
- Before attempting to compare response times, ensure the two benchmark APKs are version-matched (v3) and have the same build settings, task definitions, network conditions, and selected device. Source-level speed gains remain **unproven**.

From an existing Windows setup, with Uvicorn already running and the actual phone USB-connected, open PowerShell in **OptimizedEVACUAID**. Use the PC's current LAN IP in place of `192.168.1.6` and the actual SHA if using a Git clone (a ZIP-only pilot may use a clearly marked unverified build ID).

```powershell
adb devices -l
.\gradlew.bat --no-daemon --no-configuration-cache "-PresearchServerUrl=http://192.168.1.6:8000" "-PbuildId=optimized-zip-pilot" testDebugUnitTest assembleDebug assembleBenchmark
adb install -r ".\app\build\outputs\apk\benchmark\app-benchmark.apk"
python -m unittest discover -s benchmarks -p "test_*.py" -v
$device = Read-Host "Enter the actual ADB device serial"
python benchmarks\run.py plan --config benchmarks\phase3-pilot.json --device "$device"
$env:EVACUAID_RESET_KEY = Read-Host "Enter the SAME private reset key as the server"
$out = "benchmark-results\optimized-pilot-$(Get-Date -Format 'yyyyMMdd-HHmmss')"
python benchmarks\run.py run --config benchmarks\phase3-pilot.json --device "$device" --out "$out"
Import-Csv "$out\trials.csv" | Format-Table task,trial,status,elapsed_ms,endpoint -AutoSize
```

The runner will generate the output folder on the final `run` command. Preserve every trial, including setup errors and timeouts. A manual Phase 2 check of the **optimized debug APK** should also pass before treating the automated timing pilot as useful. Do not use a debug APK for this benchmark runner.

**Perfetto correction:** `benchmarks/perfetto.cfg` now targets `com.application.optimizedevacuaid` rather than the other app. This configuration does **not** mean Apptim Marks are integrated. Validate any Apptim timing events separately.

**Documented files changed in this setup-only update:**
- `benchmarks/phase3-pilot.json`: new provisional 2-trial optimized pilot configuration, without changing `benchmarks/config.json`.
- `benchmarks/perfetto.cfg`: one-line trace package correction.
- `README.md`: this setup record.
No Android runtime Kotlin, manifest, Gradle build settings, or server code changed.
