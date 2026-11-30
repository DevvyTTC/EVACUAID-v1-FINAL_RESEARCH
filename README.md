> For the one-phone, four-task formal benchmark, use [the formal paired runbook](docs/FORMAL_PAIRED_RUN.md). The v3 instructions apply to earlier pilot APKs.

> Current benchmark instructions: [Visible tasks v3](docs/BENCHMARK_VISIBLE_TASKS_V3.md). Contacts and earlier map/route proxy instructions below are superseded. Rebuild and reinstall the benchmark APK.

# EVACUAID — shared research server and two Android app variants

Research-only Android prototype. **This repository does not send real distress requests or official emergency alerts.**

| Directory | Purpose |
|---|---|
| [server](server/) | One FastAPI + SQLite research backend for synthetic SOS acknowledgement, server alerts, and test-session resets |
| [UnoptimizedEVACUAID](UnoptimizedEVACUAID/) | Eager baseline candidate; SOS/Alerts connected to the shared backend |
| [OptimizedEVACUAID](OptimizedEVACUAID/) | Independently installable app copy; same API and content, lazy result-list composition |
| [benchmarks/paired.json](benchmarks/paired.json) | Paired exploratory pilot configuration for both Android variants |
| [docs/IMPLEMENTATION_STATUS.md](docs/IMPLEMENTATION_STATUS.md) | Source-level completion status, what passed, what still requires device validation |

## Start the server

From Windows PowerShell: \`cd server\`, \`python -m pip install -r requirements.txt\`, set a private \`EVACUAID_RESET_KEY\` environment variable, and start \`python -m uvicorn main:app --host 127.0.0.1 --port 8000\`. Test with \`python -m pytest -q server/tests\` from repository root.

Emulators connect to \`http://10.0.2.2:8000\`. Physical phones need a **trusted LAN** test server and an Android Gradle URL override: \`-PresearchServerUrl=http://LAN_IP:8000\`. Keep the server and reset capability off the public Internet.

## Build

Each Android project is independent. Use Android Studio or open its own project folder and run \`gradlew.bat testDebugUnitTest assembleDebug assembleBenchmark lintDebug lintBenchmark\`. The benchmark application IDs are \`com.application.unoptimizedevacuaid\` and \`com.application.optimizedevacuaid\`; they can coexist on a test device.

For an exploratory paired run, use \`python UnoptimizedEVACUAID/benchmarks/run.py plan --config benchmarks/paired.json --device DEVICE_SERIAL\`, then \`run\` with a real ADB device. Keep server reset secret only in the laptop environment. Never count server-generated or fake timings as device measurements.

**Validation status:** backend HTTP behavior passed isolated local tests; Android code and duplication are committed, but no Android APK build, physical device trial, end-to-end phone-to-server test, Apptim calibration or formal comparative result has been verified for this revision.
