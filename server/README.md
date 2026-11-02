# Shared EVACUAID research server

This is one **two-purpose, two-client** FastAPI service: both Android variants post synthetic SOS reports and retrieve the same three-alert feed. There are **no SMS, 911, push, real contact, or emergency dispatch integrations**. The SOS coordinates are labeled **synthetic** and the service does not store users' actual GPS coordinates.

## Launch on a development machine

Requires Python 3.11+.

```powershell
cd server
python -m pip install -r requirements.txt
$env:EVACUAID_RESET_KEY = "replace-with-a-random-local-secret"
python -m uvicorn main:app --host 127.0.0.1 --port 8000
```

Use `http://10.0.2.2:8000` for the Android emulator (host loopback). For a physical phone **on a trusted private LAN only**, explicitly bind to `0.0.0.0`, restrict firewall inbound to that LAN, and build each Android variant with `-PresearchServerUrl=http://LAN_IP:8000`. Never expose this unauthenticated research app publicly. Production use would require TLS, authentication, authorization, and security review.

## Contract

- `GET /health`: test-server health.
- `POST /api/v1/sos`: `{"session_id":"D1","request_id":"unique-per-attempt","scenario":"earthquake-drill-v1","latitude":14.39,"longitude":121.043,"location_source":"synthetic"}`. Returns `{"acknowledged":true,"status":"simulated","alert_id":"...","session_id":"D1","dispatched":false}`.
- `GET /api/v1/alerts?session_id=D1&limit=3`: newest three stored alerts (two deterministic seed records, then simulated SOS alert).
- `POST /api/v1/test/reset?session_id=D1` with header `X-Test-Reset-Key`: restores the selected session to exactly two seed alerts. **Keep the reset key on the testing computer, never in an APK.**
- A repeated `request_id` in one session is idempotent; separate sessions isolate concurrent device trials.
- A second **distinct** SOS before the session is reset returns **HTTP 409**; this keeps exactly two seed alerts plus one simulated SOS per timed trial.
- All API replies set `Cache-Control: no-store`, reducing unintended HTTP response reuse during alert-fetch timing.
- Unexpected SOS fields, invalid request IDs, and non-synthetic location sources are rejected; no personal identifying fields are accepted.
- SQLite persists in `data/evacuaid.sqlite3`; back up or reset deliberately.

## Tests

From the repository root, run `python -m pytest -q server/tests`. Before each formal SOS/alert trial, reset its session, confirm two alerts, POST one SOS, confirm one acknowledgement, then fetch three newest alerts. Use identical `session_id` for both EVACUAID variants in a paired trial **but reset that session before each variant**. Archive response status, ID, timestamps and failures as raw evidence.

**Phase 1 local checks (2026-11-02):** seven in-process pytest checks passed against a local mirror of the edited backend. The committed code still requires a clean checkout/CI run and end-to-end phone/server verification before formal data collection.

The server is a **prototype**. Working endpoints do not certify either Android build, device metrics, routing, or operational safety.
