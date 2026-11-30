# EVACUAID formal benchmark on the Galaxy A8 Star

The collection has four tasks and five planned pairs per task, with one optimized and one unoptimized attempt per pair. The two attempts are consecutive within a pair and their order is randomized and saved. Allow roughly an hour or more for the preparation, warm-ups, and 40 measurement attempts. The 60-second rests for measurement attempts alone total 40 minutes.

## Prepare and verify before collecting

1. Use one Galaxy A8 Star on Android 10. Enable USB debugging, connect USB and verify authorization with `adb devices -l`. Keep it connected to the same private Wi-Fi as the laptop. Turn off automatic brightness, set Android screen brightness to 127 or 128 on its 0–255 scale, lock portrait, disable power saver, and charge to at least 60%. Keep the phone unlocked and awake. Confirm the connection and available logs using `adb shell dumpsys wifi`, `adb shell dumpsys battery` and `adb shell dumpsys thermalservice`. Close unrelated apps and keep profiler settings consistent. Record conditions and departures from the protocol.
2. Use Python 3.11+, Java 21 and the Android SDK required by the checked-out Gradle projects. From the repository root, install the backend dependencies with `python -m pip install -r server/requirements.txt`. Set the same private `EVACUAID_RESET_KEY` for the server and runner. In a separate terminal, start the test service with `python -m uvicorn server.main:app --host 0.0.0.0 --port 8000`. Restrict inbound access to the private test network. The runner controls the server at `127.0.0.1:8000` and the phone uses the laptop's private Wi-Fi address. Confirm the service at `/health` from both devices.
3. From the revision linked in the handoff, build and verify both installed benchmark APKs. Replace the placeholders with the actual LAN IP, authorized device serial and full source revision. This command archives both APKs and verifies the on-phone SHA-256 readback.

```powershell
python benchmarks/install_builds.py --device SERIAL --server-url http://192.168.1.10:8000 --build-id FULL_SOURCE_SHA --out apk-evidence
```

4. Inspect the plan, confirm the task controls and verify each successful completion on the physical phone before counting timings. Use the planned untimed warm-ups to verify both builds. Check the two independent backend preparations, route plus distance, and matching cache-only map viewport. If collecting Apptim validation, record version, settings, trace/video links, the prespecified comparison tolerance and its rationale in advance. Match each record by attempt session. For the map, the logged Apptim start follows process creation. Compare the mark interval with the runner interval after subtracting the recorded lag, or compare endpoints only. Verify that video shows the required visible output. Preserve the mark export and discrepancy notes.

```powershell
python benchmarks/formal_runner.py plan --device SERIAL
python benchmarks/formal_runner.py run --device SERIAL --build-id FULL_SOURCE_SHA --out formal-2026-11-25
```

If the brightness slider cannot reliably set the exact value, use `adb -s SERIAL shell settings put system screen_brightness_mode 0` followed by `adb -s SERIAL shell settings put system screen_brightness 128`, and verify both values with `settings get`.

The runner resets and compiles each APK once, force-stops before each attempt, and executes three untimed warm-ups per task/build. The first two map warm-ups allow tile downloads. The third and the measured map runs use only cached tiles at the fixed viewport. The valid task interval is at most 28 seconds and the host collection window is 30 seconds. The test log and actual phone checks determine whether preparation succeeded.

## Record failures and analyze

Keep the original run folder and its schedule, attempts ledger, APK manifest and diagnostics. An official timing pair requires both original attempts to have successful validated readings. A diagnostic rerun may investigate one attempt after the session. It stays outside the official timing set and references the original record. A timeout stays a timeout.

```powershell
python benchmarks/formal_runner.py diagnose --device SERIAL --build-id FULL_SOURCE_SHA --original-dir formal-2026-11-25 --attempt-id ORIGINAL_ID --reason "Investigate missing completion event" --out diagnostic-01
```

Prespecify four two-sided paired t-tests with Holm family-wise alpha .05. Perform each test only when all five original pairs are valid, the standard error is estimable, and the assumptions are defensible. Failures and missing records appear in the outcome report separately. Include the paired effect estimate and uncertainty with the result, and respect the single-device and conditional-on-success scope.

Install SciPy before working offline and analyze the formal run directory with the supplied script.

```powershell
python -m pip install "scipy>=1.10,<2"
python benchmarks/analyze_formal.py formal-2026-11-25
```

Use terminal redirection or pipe the JSON to a UTF-8 file for archiving. See [the analysis guide](../benchmarks/FORMAL-ANALYSIS.md) for interpretation and documentation of assumption violations.

On the study phone, enable **Stay awake** under Developer options while on USB, or use `adb -s SERIAL shell svc power stayon usb`. Restore the phone's previous preferences after collection. If the preflight cannot read a condition or a warm-up fails, resolve that condition before starting formal attempts. Preserve the failed preflight folder.

The older `paired.json`, per-project `config.json`, and `phase3-pilot.json` files describe archived protocol-v3 pilot builds, including a different Map start. Use `benchmarks/formal.json` and the protocol-v4 APKs for launch-to-map. Either project's `benchmarks/run.py` also dispatches to the common formal collector when given `--config benchmarks/formal.json` from the repository root. The formal collector retains the global Logcat buffer during collection.
