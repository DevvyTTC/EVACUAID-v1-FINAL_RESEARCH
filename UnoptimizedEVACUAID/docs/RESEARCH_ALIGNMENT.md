# Research alignment and approval record

## Current source authority and feature slice - 18 October 2026

Latest researcher source is the January 2027 PDF (44 pages), SHA-256
`42fe134a4f8b2ed4786777a2fea47ab4dc02d6aef0982b216f41ef4cb7b0d601`.
The two referenced flowcharts and tester feedback are unavailable in this task's
attachments/workspace. Their specific content has not been reviewed; the bounded
implementation brief supplies the dedicated-screen engineering requirements.

The PDF's own terminology remains: lazy loading/thread management; iRespond
positive control; EVACUAID experimental and baseline groups; four response-time
tasks; five Android 16 phones and five trials, totaling 300 planned recordings;
one-way ANOVA/Tukey as proposed analysis. The older six-phone/six-trial wording
belongs to historical sources. Five/five is not proof of adviser approval.

Engineering authorization covers dedicated local feature journeys and injected
sources. Callback-to-visible-content-frame diagnostic definitions are versioned
v2, pending research approval; they do not silently replace manuscript touch-down
or combined tile/route outcomes. See [BENCHMARK_CONTRACT.md](BENCHMARK_CONTRACT.md).

| Decision / proposal | Source | Status / owner |
|---|---|---|
| SOS stays a labeled local simulation; actual dispatch/SMS/live alerts require separate operational scope | PDF pp.7,10,13,21 (PDF 14,17,20,28); current brief | Local UI authorized; manuscript outcome wording: team/adviser |
| Define alert fetch versus fixture presentation and contact viewport completion | Printed p.21 (PDF 28) | Diagnostic implementation only; research endpoint: adviser |
| Input callback versus touch-down; frame commitment versus display presentation | Printed p.21 (PDF 28) | v2 diagnostics explicit; primary definitions pending adviser |
| Preserve combined map tiles + route outcome until formally amended | Printed p.21 (PDF 28) | Separate probes preserved; no substitute primary approved |
| Obtain baseline provenance and controlled intervention; no artificial jank baseline | Printed p.19 (PDF 26) | Researcher/adviser; no variants constructed |
| Decide iRespond comparability and positive-control terminology | Printed pp.6,19,21 (PDF 13,26,28) | Proposal to use external comparator; not an adopted manuscript change |
| Account for repeated devices, order, cache/compilation and four-outcome multiplicity/failures | Printed pp.22-25 (PDF 29-32) | One-way ANOVA/Tukey remain the paper's proposal; analysis revision pending adviser |
| Define limited offline support versus live routing dependency | Printed pp.7,14 (PDF 14,21) | Packaged fixtures work offline; offline navigation/live feed not implemented; scope decision pending |
| Restore/version implementation-era text edits from a verified source | Main already contains those edits | Do not restore from main. Future source comparison must include the latest researcher PDF; no manuscript edits in this slice |
| Safety tips/facilities and links to map | Brief; absent flowcharts/feedback | Follow-up only; exact source-dependent journeys pending researcher |

The historical table below records previous implementation-era edits/proposals.
Its words "corrected" describe changes made then, not researcher/adviser acceptance
of those changes. Preserve useful corrections as a separate accept/reject record;
do not treat the tracked .txt as equivalent to the new PDF or silently rewrite it.
Historical references to a duplicated literature paragraph are not a finding about
the latest PDF's rewritten push/offline/cache literature sections.

## Historical alignment record - 16 October 2026

This is an implementation/review record, not an approved experimental protocol.
The manuscript remains authoritative for scope. User decisions on 15–16 October
2026: use **five devices and five trials provisionally**, keep the conflicting
counts flagged, keep the primary map metric proposal pending, and implement
separate diagnostics. No baseline reconstruction or hypothesis change was approved.

## Findings and wording

Locations below refer to lines in manuscript commit `579b3c7`, so they remain
traceable after editorial notes are inserted. Historical reports are not measurements.

| Original location/wording | Issue | Correction or proposed wording | Approval |
|---|---|---|---|
| Ch. 1, 893: navigation “during signal interference” | Online OSRM/tiles need connectivity; no offline engine | State online availability limitations; clarify whether interference is an experimental condition. Offline routing remains out of scope. | Scope interpretation pending |
| Ch. 1, 881–884: three-app null vs before/after alternative | Primary causal contrast and external comparison are mixed | Primary question: within-device difference between equivalent EVACUAID variants. External iRespond results are contextual. Preserve original hypothesis until reviewed. | Hypothesis revision pending |
| Ch. 3, 992: iRespond “positive control” | Its implementation, datasets and server behavior are uncontrolled | “External comparator.” No claim about its internals or absence of optimization. | Technical terminology corrected |
| Ch. 3, 992: baseline “simulates standard performance jank” | Artificial degradation would bias the experiment; no original baseline in Git | Obtain earlier source or approve a clearly labeled reconstructed comparison with ordinary bounded local work. No sleeps/freezes. | Baseline pending |
| Ch. 3, 1000: six phones; 1006/1022: five | Internal contradiction | Five devices provisional per user; retain conflict in editorial note. | Final count pending |
| Ch. 3, 1022: five trials; comprehensive report 81: six | Historical conflict, not a six-trial statement in the manuscript | Five trials provisional; config remains adjustable. | Final count pending |
| Ch. 3, 1000/1006: Apptim automatically measures task duration | Metrics require explicit event boundaries | Resource metrics and custom event times are distinct. Validate installed Apptim event capture on a device. | Instrument verification pending |
| Ch. 3, 1012: “SOS Sent” | Implies a delivery that never happened | “SOS simulation recorded on this device. Nothing was sent.” | Corrected; simulation authorized |
| Ch. 3, 1013/1015: fetch and “final render” | Local client task differs from network fetch; lazy lists do not draw offscreen items | Label local alert-list viewport rendering; define viewport/scroll policy and exact frame endpoint. | Endpoint wording pending |
| Ch. 3, 1019–1021: process launch/touch through tiles+route | Multiple start events; network and client rendering conflated | Separate startup, map UI readiness, live request completion and route-overlay frame commitment. Proposed primary: touch to fixture-overlay frame commitment. | Primary change explicitly pending |
| Ch. 3, 1022/1024/1028: independent trials | Same-device trials share hardware/runtime; resets cannot remove dependence | “Repeated trials,” with device blocking and uncertainty based on devices. | Technical wording corrected; method pending |
| Ch. 3, 1024: force-stop/trim-caches establish cold/i.i.d. state | Neither clears all persistent compilation/state; cache trim is system-wide | Distinguish cold process from cold storage; record compilation/cache policy; remove trim command. | Corrected |
| app_progress.txt: `com.mshs.evacuaid` | Not the Gradle application ID | `com.application.unoptimizedevacuaid`; source namespace remains different | Corrected |
| Ch. 3, 1027: fixed app order | Time/order may confound variant | Seeded randomized/counterbalanced order within device, task and repetition; save actual order. | Proposal; collector uses provisional diagnostic order |
| Ch. 3, 1041–1048: one-way ANOVA/Tukey | Pooling repeated observations ignores device effects | See proposed analysis below; original section is marked unapproved | Method selection pending |
| app_progress.txt: accept H0; infer hardware masking | Nonsignificance establishes neither equivalence nor cause | Fail to reject H0; report interval/limitations without assigning a cause | Corrected |
| Progress documents: eliminated jank/leaks; benchmark ready | No device traces, comparative results or baseline | Historical claims explicitly marked unverified; current handoff controls status | Corrected status |

No incorrect ADB package was found in the original manuscript itself; that error
was in `app_progress.txt`. Likewise “accept H0” and six trials were in the notes,
not the manuscript. These distinctions prevent invented findings.

## Proposed analysis for adviser review

For each task and device, summarize valid repeated trials for each EVACUAID
variant using a prespecified statistic (for example the arithmetic mean, with
median as a descriptive sensitivity summary). Compute each device's optimized
minus baseline difference in milliseconds. Analyze those paired device-level
differences, rather than treating 25 repeated runs as 25 independent phones.
Report individual device values, an absolute difference, a relative change with
its denominator identified, and a confidence interval consistent with the design.
Five provisional devices provide very limited precision and weak normality diagnostics.

A paired t analysis of device means is one accessible option if its assumptions
are defensible. A paired randomization procedure or a suitably specified repeated-
measures/mixed-effects model is an alternative, not an automatic fallback selected
after inspecting p-values. A mixed model could include variant and order as fixed
effects and a device intercept; small device counts constrain inference. A three-app
secondary comparison requires device-aware analysis too. Apptim measurements for
iRespond must have comparable externally observable endpoints; never send a real SOS.

Choose the primary contrast, per-task multiplicity policy (four outcomes), summary
statistic, failure handling, confidence level and method **before** formal collection.
Shapiro–Wilk on pooled raw trials does not validate paired differences or residuals.
Keep every attempted trial. Report unavailable/error/timeout rates separately;
do not enter fabricated timeout latencies or silently remove unsuccessful tasks.
Any rerun is an additional labeled attempt, not a replacement for the failed row.

## Baseline options and comparability

| Candidate | Provenance | Functional equivalence | Status |
|---|---|---|---|
| Historical snapshot `579b3c7` | Only Android snapshot; already uses IO routing and Compose lazy layouts | Missing three benchmark actions; unsafe route fallback; different behavior | Archival reference, **invalid causal baseline** |
| Genuine earlier source | Not present in local or origin history | Must receive the same correctness and feature fixes | Preferred, pending source |
| Reconstructed eager/shared-code variant | Would be newly designed | Could share datasets/layouts and correctness code; only bounded loading/thread policies differ | Requires explicit approval; not built |
| Current remediated candidate | Shared source on working branch | Four workflows exist; simulations are labeled | Functional/diagnostic candidate, **not an approved optimized treatment** |

Correctness changes (no fabricated routes, permissions, freshness, safe state,
lifecycle cleanup) must be present in BOTH eventual variants. Route suppression,
marker reuse and retries also affect work count and must be held constant unless
explicitly included as experimental factors. A bundled treatment only estimates
the bundle; isolating thread management from lazy loading would require an additional
design decision. No independently drifting duplicate apps or synthetic baseline were created.

## Evidence sources checked

These technical sources support the review; they are not invented additions to the
manuscript's incomplete bibliography. Existing academic citations were retained,
not certified. Complete references and the copied SOS paragraph under “Real Time
Alert Feeds and Caching” (original 958–959) still require author correction.

- [Apptim metrics](https://docs.apptim.com/guides/metrics): resource metrics and custom events; Android network counters are device-wide.
- [Apptim Events](https://docs.apptim.com/guides/apptim-events): explicit event instrumentation; installed-tool integration remains untested.
- [Android Macrobenchmark metrics](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics): startup, frame and trace metrics are distinct.
- [Android Macrobenchmark setup](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview): build/compilation/startup control.
- [Frame commit callbacks](https://developer.android.com/reference/android/view/ViewTreeObserver#registerFrameCommitCallback(java.lang.Runnable)): submitted frame buffer, not proof of physical display presentation.
- [Android Location](https://developer.android.com/reference/android/location/Location): elapsed-realtime fix timestamps.
- [OSRM API](https://project-osrm.org/docs/v5.24.0/api/): status, geometry and distance fields.

Official Muntinlupa records found during the identity search include a
[2014 school-renaming ordinance](https://muntinlupacity.gov.ph/wp-content/uploads/2023/02/no.-14-035-filinvest-alabang-elementary-school.pdf)
and the [city GIS portal](https://cgis.muntinlupacity.gov.ph/). Neither established
which of the two supplied coordinate/address records was correct, nor present
shelter operation. IDs 4 and 6 retain their original fields, are labeled as
conflicting, and cannot be selected for routing until verified. Other records
remain explicitly unverified prototype data.
