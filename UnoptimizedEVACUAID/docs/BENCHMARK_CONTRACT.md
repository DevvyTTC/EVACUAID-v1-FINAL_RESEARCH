# Feature-screen diagnostic contract - phase 0 / 18 October 2026

Start: private fork `mikumikudayoo/test`, main `058149c12359b40ec2e082cf8385d0166d20d81d`.
Local working branch: `codex/evacuaid-feature-screens`. The existing `origin`
still points at the upstream repository; main was fetched directly from the fork.
Publication update: the continuation brief explicitly authorizes commits, pushes
to the private fork and a draft PR targeting `main`. No merge or shutdown is authorized.

Authority: researcher PDF *EVACUAID ... Designed for Optimal Response Time*,
January 2027, SHA-256 `42fe134a4f8b2ed4786777a2fea47ab4dc02d6aef0982b216f41ef4cb7b0d601`.
References below give printed pages (PDF page in parentheses). The two flowcharts
and tester feedback are **unavailable** in the supplied attachments/workspace;
their filenames/content cannot be verified. Requested behavior below comes from
the 18 October implementation brief, not a claimed reading of those sources.
The tracked manuscript and unrelated school documents will remain untouched.

| Requirement / classification | Manuscript | Flowchart / feedback | Starting implementation | This slice | Verification | Remaining decision / owner |
|---|---|---|---|---|---|---|
| SOS trigger latency - confirmed requirement | p.21 (28): SOS touch-down to rendered banner | Missing; brief specifies prepared screen then explicit action | Inline Services result | Dedicated SOS; local ready/processing/result/error; opening is setup | State/duplicate/cancel and UI tests; device timing pending | Official input/frame boundary and simulation wording: team/adviser |
| Emergency alert fetch time - confirmed requirement | p.21 (28): Alerts tab to final list | Missing; dedicated list requested by brief | Inline three-entry fixture | Dedicated destination; load/populated/empty/error; no live fetch | Injected-source and navigation tests | Fixture loading versus network fetch semantics: team/adviser |
| Emergency directory load time - confirmed requirement | p.21 (28): Contacts tab to final cards | Missing; dedicated cards requested by brief | Inline non-callable samples | Dedicated destination with labeled samples and state handling | Source and UI tests | Verified directory content and official endpoint: team |
| Map and route render time - confirmed requirement | p.21 (28): process launch/map touch to complete tiles + route | Missing | Separate readiness/overlay/live probes | Preserve probes and routing policies | Existing regression tests plus in-flight transitions | Combined endpoint and primary map outcome: adviser; still unresolved |
| Dedicated navigation/back - engineering choice | No exact app back-stack specified | Missing; brief requires Help -> feature -> Help | Results replace menu body | Navigation Compose using existing Navigation version; preserve Map/Help/Settings | Navigation/back/revisit tests | Flowchart-specific branches: source review pending |
| Local versus optional test backend - engineering choice | Simulation scope p.7 (14); operational descriptions pp.10,13-14 (17,20-21) conflict | Missing; brief authorizes local only | Direct TaskFixtures imports | Narrow suspend sources; local completion/unavailable/acknowledged result types; no backend implementation | Deterministic fixtures and injected success/empty/error/cancel tests | Backend service approval/security/retention: team; future scope |
| Actual work timed - engineering choice | Thread management/lazy loading pp.3-4 (10-11) | Missing | Fixture list construction inside composable | Sources invoked only after action/activation; fixed list construction + mapping and UI included; no parsing/network invented | Loader call counts and state tests | Treatment operational definition/baseline: adviser |
| Input boundary - proposed research clarification | p.21 (28): touch-down for three tasks | Missing | Pointer observer; some click activation | Feature v2 starts at onClick activation callback using elapsedRealtimeNanos; no hardware-input claim | Timer tests and metadata/collector validation | Adopt callback start or require touch-down: adviser |
| Result frame - proposed research clarification | p.21 (28): visual/final render | Missing | First result viewport frame commit | SOS result text or designated first visible populated card draws before frame commit; empty/error separate statuses | Stale-token/unit tests; device alignment pending | Physical presentation/whole-list/viewport definition: adviser |
| Recreation/cancellation - engineering choice | Not operationally specified | Missing | Partial cancellation | No saved timing tokens; navigation/background cancels; restored screen loads unmeasured; repeated visits create fresh attempts | Request/timer/UI restoration tests | Physical lifecycle QA: developer/tester |
| Scenario isolation - engineering choice | Client-side scope p.7 (14) | Missing | Benchmark initializes map configuration for all tasks | Shared app chrome starts on Help; no map during features; optional Map tab synthetic with GPS/tiles/routes disabled; separate map probes retained | Source-path checks and UI tests | Instrument overhead and Apptim cross-validation: tester/adviser |
| Five Android 16 devices / five trials - confirmed manuscript wording | pp.20-23 (27-30), 300 planned recordings | Missing | Adjustable provisional 5/5; six diagnostic cases, one candidate | Retain provisional status; version diagnostics, not research group count | Config/collector tests | Final approval, phone inventory: researcher/adviser |
| Three groups and selected techniques - confirmed requirement | pp.3-6,19 (10-13,26) | Missing | One remediated candidate; old snapshot already IO/lazy | No baseline or approved optimized designation | No treatment variants added | Baseline provenance, controlled factors, iRespond comparability: adviser |
| Statistics/reset/order - unresolved decision | pp.22-25 (29-32): fixed order, i.i.d. claim, one-way ANOVA/Tukey | Missing | Diagnostic seeded shuffle and explicit compilation policy | Document discrepancy; preserve pending proposals | Collector metadata/tests | Repeated-device model, multiplicity/failures, preparation/order: adviser |
| Safety guidelines, hotlines, facilities/map links - confirmed continuation requirement | Safety/navigation scope p.7 (14) | Original sources missing; current brief expressly requests these features | Prototype center selection/map exists | Dedicated offline reference destinations; source-linked government hotlines and earthquake guidance; existing prototype pins open map with explicit return; conflicting IDs 4/6 remain disabled | Host source/fixture-isolation and selection-guard tests pass; navigation tests compiled, device execution unavailable | Coordinate/identity/operating-status verification and flowchart-specific branches: team |

Version: `evacuaid-diagnostics-v2`; feature scenarios use deterministic local inputs.
New callback-to-frame feature results must not be pooled with v1 pointer-to-frame
inline Services results. Map probe names retain their meaning; neither version
claims the paper's combined tile-and-route endpoint. Startup remains separate.

Apptim has not been cross-validated with these events. All timing is diagnostic
pending researcher approval; no device results or speedup are established here.
The verification column names the relevant coverage, not a claim that device
checks executed. Consult the handoff/evidence for executed host checks versus
compiled, unexecuted instrumentation tests.
See the updated guide/handoff for final implemented boundaries and actual checks.
