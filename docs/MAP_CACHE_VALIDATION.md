# Map cache validation candidate — 2026-11-28

Base: 9eb8bf6d2f5eba10594300398b36dd97c8049d9e (November 26 patched ZIP). Earlier APKs reported 9fceb72 but the source ZIP directory was 9eb8; the actual local source cannot be independently established by the label.

Both variants now include tile_states in map benchmark events: total, up_to_date, expired, scaled, not_found, done. A successful event carries the snapshot of the qualifying draw; timeout carries the last available state. No per-frame log writes. Strict all-up-to-date and frame-commit criteria, 28-second deadline, viewport, and optimization treatments are unchanged.

Optional candidate collection config: benchmarks/formal-cache-preflight.json. It preserves 24 warmups and 40 formal slots. One separate online preflight for each planned map attempt is recorded in cache-preflights.csv and evidence; then force-stop, usual 60-second cooldown and cache-only measurement. A failed preflight aborts without substituting any trial; setup errors abort collection. Host health checks before each warmup and formal launch occur outside timing. The old formal.json remains unchanged. The preflight does not guarantee persistent tile freshness. Do not override provider expiration or accept expired/scaled/missing tiles to manufacture a pass.

Before formal use: obtain adviser approval for the revised preparation policy; install both APKs from this exact new commit using the commit SHA as build ID; validate online->60 s cold cache-only launches on both builds over at least five pairs, inspect tile counts, then pilot all four tasks. Confirm preflight timing and backend health, and keep server/Marks logs. If cache still fails, use the tile-state evidence to investigate and consider a licensed local tile fixture as a separate protocol revision. Preserve prior interrupted collections. Never combine or replace original formal attempts with diagnostics.

Runner tests use a simulated device; they do not establish physical phone success. Do not treat this branch as a validated build until CI and device testing pass.
