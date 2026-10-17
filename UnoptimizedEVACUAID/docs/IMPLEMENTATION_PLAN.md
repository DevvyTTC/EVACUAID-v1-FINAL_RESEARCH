# EVACUAID remediation plan and initial evidence

Initial source: `579b3c74a4376ab70099ae1ae75b8bce5e786774`; clean `main` before work.
Working branch: `codex/evacuaid-remediation`. No commits or remote writes authorized.
This describes the initial authorization. The user subsequently explicitly requested
that all task changes and the handoff report be pushed to GitHub; branch commits/push
are now authorized. No PR or merge was requested.
The only earlier commit (`d812eee`) contains README.md, not an Android baseline.

## Scope extracted from the manuscript

Chapters 1 and 3 define an Android, simulated earthquake study (up to intensity 5),
measuring client-side response time in milliseconds for SOS, alerts, contacts and
map/route tasks. The intended manipulation is thread management and lazy loading.
Traffic, other hazards, real disaster operations and government response efficiency
are excluded. Online navigation during signal interference is ambiguous; offline
routing is outside this implementation's required scope. No real SOS will be sent.

The primary causal contrast is the two EVACUAID implementations. iRespond is an
external comparator with uncontrolled implementation and content. Device is a
repeated-measures block; trials on one device are not independent devices.

Controls to specify: equivalent tasks/layout/assets/data, build and compilation
settings, device state, order, network/fixture conditions and timing endpoints.
Original analysis proposes ordinary one-way ANOVA/Tukey without device effects;
an adviser-reviewed paired or repeated-measures alternative is needed.

## Dependency order

1. Record original build failure, source/history evidence and discrepancies.
2. Extract testable routing/location policies; fix permission/lifecycle/overlays.
3. Implement local SOS simulation, alert/contact fixtures and map diagnostics.
4. Preserve historical source; do not construct a synthetic baseline without approval.
5. Add trace/draw events, repeatable trial tools, failure retention and device guide.
6. Correct technical wording; keep substantial research proposals explicitly pending.
7. Run accessible checks and review the entire diff against scope and equivalence.

## Initial discrepancy table (line numbers refer to the initial source)

| Evidence | Verified discrepancy | Planned disposition |
|---|---|---|
| MapScreen.kt 140-193 | Both route services failing returns start/end line | Explicit unavailable state, injected transport tests |
| MainActivity.kt 105-121; MapScreen.kt 229-343 | Empty callback, competing osmdroid/native location, effect not keyed to permission | Observable permission and one lifecycle-owned source |
| MapScreen.kt 289-303 | Last known fix selected only by accuracy | Monotonic age/accuracy policy and expiry |
| MapScreen.kt 69-91 | IDs 4/6 share school name, disagree on address/coordinates | Preserve records, flag conflicts, exclude unresolved identities from navigation |
| MapScreen.kt 345-356 | Requests run even with hidden route | Visibility/movement/expiry/retry policy and deterministic request-count replay |
| MapScreen.kt 385 onward | Clears/recreates overlays on routine changes | Stable marker/polyline objects |
| MainActivity.kt 54-59; SettingsScreen.kt 169 | Config I/O and recursive cache deletion on UI callback | Background I/O; MapView stays on UI thread |
| HelpScreen.kt | Placeholder cards; no SOS/alert/contact workflows | Local simulations and fixed versioned datasets |
| Theme.kt; SettingsScreen.kt | Root reads preference without observable update | Root theme state |
| Manuscript 1000 vs 1006/1022 | Six vs five devices | Five devices/five trials provisional by user instruction; confirmation pending |
| Comprehensive report 81 vs manuscript 1022 | Six vs five trials | Adjustable configuration; historical discrepancy retained |
| Manuscript 1019-1021 | Combines process launch/touch, tiles and route | Separate diagnostics; primary outcome change pending adviser approval |
| Manuscript 1024/1027/1041 | Reset implies independence; fixed order; ordinary ANOVA | Technical correction plus proposed blocked protocol |
| app_progress.txt | Wrong package, accepted null, unsupported gains | Mark historical claims unverified and correct technical statements |

## Pre-existing validation limitations

First `gradlew.bat testDebugUnitTest assembleDebug lintDebug` fails before compilation:
cannot create wrapper lock under `C:\.gradle`. With project-local GRADLE_USER_HOME,
the restricted environment denies dependency download (`SocketException: Permission
denied: getsockopt`). An authorized network retry is in progress. Java 26 is installed;
project daemon requests Java 21. Android SDK was not found in standard locations.

No timing/allocation/frame improvement has been measured. Existing coroutine IO and
lazy Compose lists are evidence of implementation, not proof of an optimization effect.
