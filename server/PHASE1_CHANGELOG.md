# EVACUAID Phase 1 follow-up — detailed change log

**Date:** November 2, 2026
**Repository:** `mikumikudayoo/test`
**Development branch:** `codex/evacuaid-shared-server-variants`
**Before this follow-up:** `4b66caa386cdf4ce8049559d45b02123f398eaf1`
**Scope:** Shared simulation server only. No Android application, APK or production server deployment was modified.

## Individual changes, by file

### `server/main.py`
1. Added the `Request` import to support response middleware.
2. Added the `ConfigDict` import for SOS input rules.
3. Added an HTTP middleware called `prevent_cached_research_responses`. It sets `Cache-Control: no-store` on every response, including alert requests, so HTTP clients are instructed not to reuse previously fetched alert responses.
4. Added `model_config = ConfigDict(extra="forbid")` to `SosRequest`. Additional fields such as personal names are rejected (HTTP 422), instead of silently ignored.
5. Added a character-pattern rule to `request_id`: it must start with a letter or digit and thereafter contain only letters, digits, dots, underscores or hyphens. Length remains 1–100 characters.
6. Added `allow_inf_nan=False` to latitude validation. Existing -90 to 90 bounds remain unchanged.
7. Added `allow_inf_nan=False` to longitude validation. Existing -180 to 180 bounds remain unchanged.
8. Added a check before inserting a distinct simulated SOS: when the selected test session already contains three alerts, reject the new SOS with HTTP 409 and require a reset. A repeat of an already-accepted `request_id` remains idempotent and receives the same alert ID.

### `server/tests/test_server.py`
9. Added `test_cache_headers_on_health_and_alert_feed` for `no-store` headers.
10. Added `test_more_than_one_distinct_sos_requires_reset`: new SOS rejected with 409; same-ID retry succeeds; protected reset restores two alerts; next unique SOS succeeds.
11. Added `test_forbids_extra_fields_and_malformed_identifiers`: checks bad request IDs, unexpected private-data fields and non-synthetic location labels return 422.
12. Added `test_rejects_missing_reset_secret`: reset returns 503 if the test key is not configured.
13. Added `test_alert_limit_and_order`: three alert IDs appear newest first; requested limit=1 is respected.
14. Kept the earlier two tests unchanged, including session separation, reset key checking, duplicate-request behavior and invalid input checks.

### `server/README.md`
15. Added the one-SOS-per-session rule, what HTTP 409 means and the need to reset between test sequences.
16. Added a note about the `no-store` response header.
17. Added input restrictions and explicitly disallowed personal data / real GPS location in this Phase 1 version.
18. Added verification evidence explaining that local tests do not establish successful Android builds, device networking or live deployment.

### `docs/IMPLEMENTATION_STATUS.md`
19. Updated the older local test status to identify what was and was not verified in the present follow-up.
20. Added a dated Phase 1 section listing backend source changes and tests.
21. Added an explicit reminder that the backend may only run in an approved, restricted research environment; public-facing authentication is not implemented.

### `server/PHASE1_CHANGELOG.md`
22. Created this new tracking file to record every individual source and documentation change, plus test evidence and limitations.

## Local verification (not a device benchmark)

- Test command: `python -m pytest -q server/tests`
- Result: **7 passed** on a local mirror of the updated FastAPI source and test file.
- Additional check: Python compilation successful.
- Tests use FastAPI's in-process `TestClient` and temporary SQLite databases.
- A separate clean checkout and automated CI check have not yet been completed. No live server deployment, Android compilation, network connection from a phone, Apptim measurement or emergency dispatch was performed.

## Research implications

The research backend now enforces the intended fixed workload: each reset creates **two** simulated alerts, one new accepted SOS adds a **third**, a repeat of the same request does not add duplicates, and another distinct SOS needs a reset. Both app variants can use the same backend contract, although the existing Android builds still need functional verification.

The SOS payload accepts only **synthetic** coordinates, not actual phone GPS fixes. GPS sharing in research reports is a separate future phase requiring privacy and permission design. Keep both variants equivalent; do not treat test-only safeguards as an Android performance treatment.

## Exact source differences

The Git commit history is the authoritative line-by-line record, including imports, whitespace, test assertions and messages. All edits here are confined to the development branch:

- `server/main.py` commit `08e22c2d4d4d14ad86f22d8bcc9de377013137c0`
- `server/tests/test_server.py` commit `80ad019039238ecd9cd3aaddbdcc269ed0c81809`
- `server/README.md` commit `2ef8612c798ea7faf0739b2cf243ca97a5d40884`
- `docs/IMPLEMENTATION_STATUS.md` commit `47a5b2de5527019143a9685435dcecf7612c4921`

See the full comparison: https://github.com/mikumikudayoo/test/compare/4b66caa386cdf4ce8049559d45b02123f398eaf1...codex/evacuaid-shared-server-variants
