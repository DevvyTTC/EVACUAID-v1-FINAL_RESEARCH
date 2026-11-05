> Current benchmark instructions: [Visible tasks v3](BENCHMARK_VISIBLE_TASKS_V3.md). Contacts and earlier map/route proxy instructions below are superseded. Rebuild and reinstall the benchmark APK.

# EVACUAID implementation handoff — 2026-11-02

## Versioned status

Work branch: \`codex/evacuaid-shared-server-variants\` from main \`e2ad2e9\`.
Source files implemented; this change set has **not** been built or installed on Android devices. The previously recorded October 16 build applies to a different source state. The existing backend had earlier local FastAPI testing. This 2026-11-02 Phase 1 follow-up passed seven local pytest checks on an equivalent source mirror. Fresh clean-checkout/CI tests, Android compilation, and real device-to-server networking remain unverified.

## What has been implemented

- Shared \`server/\` FastAPI backend with SQLite per-session fixture state, idempotent synthetic SOS POST, newest-three alert GET, health endpoint and secret-protected test reset.
- \`UnoptimizedEVACUAID/\`: new \`ResearchBackend.kt\`; SOS and Alerts in Services use real HTTP requests to the research backend. Contacts stay non-callable local fixtures. Existing map and OSRM routing remain.
- \`UnoptimizedEVACUAID/benchmarks/run.py\`: resets two fixture alerts for SOS, and resets + creates third fixture alert for alert-list timing, isolating sessions by device/task/repetition. Does not emit any actual dispatch.
- \`OptimizedEVACUAID/\`: duplicated self-contained Android app project with separate applicationId, app label and benchmark variant. Compared with baseline, the visible Services result list is composed lazily using \`LazyColumn\`. This is a candidate treatment and is not proof of speedup.
- \`benchmarks/paired.json\`: a convenient four-task, two-variant **pilot** plan. The map case measures the first map draw/commit, not all tiles or usable GPS, so do not call this a full final study.

## Phase 1 backend follow-up — 2026-11-02

- `server/main.py`: Added `Cache-Control: no-store` responses, restricted incoming SOS fields and request identifiers, rejected nonfinite coordinates, and returned HTTP 409 when a second distinct SOS was sent before resetting the session. Same-request retries remain idempotent.
- `server/tests/test_server.py`: Added five tests covering caching headers, fixed SOS workload and reset behavior, invalid requests, unconfigured reset secret and newest-first alert order. There are now seven tests in the suite; an equivalent local source copy passed all seven. Clean GitHub checkout tests remain pending.
- `server/README.md`: Documented those changes and research-only deployment limits.
- No Android source, build configuration, map, or application ID was modified in this follow-up. The unoptimized candidate on main remains unchanged. The existing optimized project on this branch is not part of this Phase 1 follow-up.
- This server is **not** an operational emergency service; the alert and SOS endpoints do not have production authentication. Use a restricted research network only.

## Required validation before formal collection

1. Create a secret in \`EVACUAID_RESET_KEY\` on the test laptop; run backend on a private LAN with firewall restrictions. Android physical-device builds must point to that laptop's LAN IP using \`-PresearchServerUrl=http://LAN_IP:8000\`. Emulator builds default to \`http://10.0.2.2:8000\`.
2. Run \`python -m pytest -q server/tests\` from repository root and confirm tests pass. Check host \`GET /health\`.
3. Compile **both** projects with their own \`gradlew.bat testDebugUnitTest assembleDebug assembleBenchmark lintDebug lintBenchmark\`. Check generated package IDs and record SHA-256 hashes. Android JDK 21 / configured SDK prerequisites apply.
4. On the **same** phone, install both benchmark APKs. Confirm both can reach the same backend; SOS returns acknowledged, Alerts fetches the preloaded third alert, and no phone/SMS/real emergency contact occurs. Check offline errors.
5. Run \`connectedDebugAndroidTest\` where possible. Confirm permission transitions, route errors, navigation, map display and UI on each variant. Fix anything that fails in **both** variants before measured comparisons.
6. Validate start/end events and Apptim/trace agreement. Use \`python UnoptimizedEVACUAID/benchmarks/run.py plan --config benchmarks/paired.json --device DEVICE_SERIAL\`. For real runs, use \`run --config benchmarks/paired.json --device DEVICE_SERIAL --out benchmark-results/DEVICE_SESSION\`; the server reset secret must remain in the computer environment.
7. Record per-attempt \`session_id\`, device, task, variant, versioned APK, outcome, start/end timestamps and raw logs. Do not replace failures with fabricated timeouts or claim research significance without data.

## Limitations

- No APK or attached build artifact is supplied by GitHub source commits.
- The backend runs on the user's test computer or explicitly provisioned private host; committing source does not deploy a server.
- A safe synthetic coordinate is sent, not a user's actual GPS fix. Mapping and location remain separate existing app features.
- Public OSRM provider and unverified center inventory remain unavailable as authoritative emergency route evidence.
- The optimized candidate has only a bounded lazy-list implementation difference; three-row lists may have no meaningful benefit. Do not assert it is faster.
- Real Apptim integration, map tile-completion metrics, and iRespond workflow equivalence are not validated.
