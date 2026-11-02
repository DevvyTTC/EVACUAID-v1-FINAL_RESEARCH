# EVACUAID — optimized candidate

Duplicated **after** integrating the shared FastAPI server into \`UnoptimizedEVACUAID\`. This app has a separate Android application ID (\`com.application.optimizedevacuaid\`), build label (\`optimized-candidate\`), and app title so both candidates can be installed on the same Android device. The same server/API, synthetic SOS fixture, contacts, map, routing, and test configuration are used.

**Only source-level treatment introduced here:** eager rendering of SOS/alert/contact result rows in the baseline was replaced by \`LazyColumn\` viewport-driven row composition in this copy. Network operations and correctness-related background I/O remain identical in both. Because the result lists contain only three entries, no meaningful speed improvement is expected or claimed without actual measurement. Broader optimization techniques require an explicitly approved treatment definition.

Run exactly the same Gradle tasks as the baseline from this folder, passing the **same** \`-PresearchServerUrl=http://LAN_IP:8000\` (or using emulator default \`http://10.0.2.2:8000\`) and a versioned \`-PbuildId\`. This is a **candidate**, not a validated faster build. Compare only after compilation, emulator/device testing, instrumentation calibration and equivalent backend state checks.

The shared test backend is located at \`../server/\`; it must never contact actual emergency responders or store real user locations.
