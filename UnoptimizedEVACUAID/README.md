# EVACUAID — unoptimized research baseline candidate

This eager candidate preserves map, routing, location and settings functionality. SOS sends a **simulated report with synthetic coordinates** to the shared research server, receives a server acknowledgement and generates a new server alert. Alerts retrieves the latest three test-server alerts. Contacts remain local non-callable fixtures.

**No real emergency services, hotlines, SMS or contacts are notified.** Prototype center data have not been validated as available evacuation shelters. This is not an operational disaster application.

## Connect and build

1. Start the root \`server/\` FastAPI service per its README.
2. Emulator base URL defaults to \`http://10.0.2.2:8000\`. For an authorized physical test phone on a trusted LAN, build with \`-PresearchServerUrl=http://LAN_IP:8000\` and restrict the server/firewall to that LAN.
3. From \`UnoptimizedEVACUAID/\`, run \`gradlew.bat testDebugUnitTest assembleDebug assembleBenchmark lintDebug lintBenchmark\`.
4. Open Services > Simulate SOS, followed by Fetch test alerts. An unavailable server must not be reported as an SOS success.
5. Reset the test session to two predefined alerts before every measured attempt. The secret stays on the testing computer; never embed it in an APK.

Package ID: \`com.application.unoptimizedevacuaid\`. Record \`-PbuildId=COMMIT\`, APK SHA-256 and raw evidence. Source editing is not proof of an Android build: current code requires fresh compile/device validation. Earlier October 16 results are not a validation of this revision.

See \`docs/BASELINE_CHANGELOG.md\`, \`docs/BENCHMARK_GUIDE.md\`, and \`server/README.md\` at repository root.
