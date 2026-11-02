"""Research-only EVACUAID backend: simulated SOS acknowledgements and a shared alert feed."""
from __future__ import annotations

import hmac
import os
import re
import sqlite3
import threading
from contextlib import contextmanager
from datetime import datetime, timezone
from pathlib import Path
from typing import Literal
from uuid import uuid4

from fastapi import FastAPI, Header, HTTPException, Query, Request
from pydantic import BaseModel, ConfigDict, Field

DB_PATH = Path(os.environ.get("EVACUAID_DB_PATH", "./data/evacuaid.sqlite3"))
DB_LOCK = threading.RLock()
SESSION_RE = re.compile(r"^[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}$")
SEED_ALERTS = (
    ("fixture-1", "Earthquake drill — simulation", "Intensity V scenario. TEST DATA, not an official warning.", "2026-01-01T00:00:01Z"),
    ("fixture-2", "Practice assembly — simulation", "Practice reviewing your designated meeting point. TEST DATA.", "2026-01-01T00:00:02Z"),
)
app = FastAPI(title="EVACUAID Research Test Backend", version="1.0", description="Simulations only; never contacts emergency services.")


@app.middleware("http")
async def prevent_cached_research_responses(request: Request, call_next):
    """Require fresh HTTP responses for both Android benchmark conditions."""
    response = await call_next(request)
    response.headers["Cache-Control"] = "no-store"
    return response


def require_session(value: str) -> str:
    if not SESSION_RE.fullmatch(value):
        raise HTTPException(status_code=422, detail="Invalid research session identifier")
    return value


@contextmanager
def db():
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    connection = sqlite3.connect(DB_PATH, timeout=10, isolation_level=None)
    connection.row_factory = sqlite3.Row
    try:
        connection.execute("PRAGMA busy_timeout=10000")
        connection.execute("""CREATE TABLE IF NOT EXISTS alerts (
            session_id TEXT NOT NULL, id TEXT NOT NULL,
            title TEXT NOT NULL, detail TEXT NOT NULL,
            created_at TEXT NOT NULL, sequence INTEGER NOT NULL,
            PRIMARY KEY (session_id, id)
        )""")
        connection.execute("""CREATE TABLE IF NOT EXISTS requests (
            session_id TEXT NOT NULL, request_id TEXT NOT NULL,
            alert_id TEXT NOT NULL,
            PRIMARY KEY (session_id, request_id)
        )""")
        yield connection
    finally:
        connection.close()


def seed(connection: sqlite3.Connection, session: str) -> None:
    count = connection.execute("SELECT COUNT(*) FROM alerts WHERE session_id=?", (session,)).fetchone()[0]
    if count == 0:
        connection.executemany(
            "INSERT INTO alerts(session_id,id,title,detail,created_at,sequence) VALUES(?,?,?,?,?,?)",
            [(session, *entry, index) for index, entry in enumerate(SEED_ALERTS, start=1)],
        )


class SosRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")  # Reject unexpected fields, including personal identifiers.
    session_id: str = Field(default="manual", max_length=64)
    request_id: str = Field(min_length=1, max_length=100, pattern=r"^[a-zA-Z0-9][a-zA-Z0-9._-]{0,99}$")
    scenario: Literal["earthquake-drill-v1"] = "earthquake-drill-v1"
    latitude: float = Field(ge=-90, le=90, allow_inf_nan=False)
    longitude: float = Field(ge=-180, le=180, allow_inf_nan=False)
    location_source: Literal["synthetic"] = "synthetic"


@app.get("/health")
def health():
    return {"status": "ok", "service": "evacuaid-test-only"}


@app.post("/api/v1/test/reset")
def reset(session_id: str = Query(default="manual"), x_test_reset_key: str | None = Header(default=None)):
    session = require_session(session_id)
    expected = os.environ.get("EVACUAID_RESET_KEY")
    if not expected:
        raise HTTPException(status_code=503, detail="Reset disabled until a key is configured")
    if x_test_reset_key is None or not hmac.compare_digest(x_test_reset_key, expected):
        raise HTTPException(status_code=403, detail="Invalid reset key")
    with DB_LOCK, db() as connection:
        connection.execute("BEGIN IMMEDIATE")
        try:
            connection.execute("DELETE FROM requests WHERE session_id=?", (session,))
            connection.execute("DELETE FROM alerts WHERE session_id=?", (session,))
            seed(connection, session)
            connection.execute("COMMIT")
        except Exception:
            connection.execute("ROLLBACK")
            raise
    return {"status": "reset", "session_id": session, "seeded_alert_count": 2}


@app.post("/api/v1/sos")
def sos(request: SosRequest):
    session = require_session(request.session_id)
    with DB_LOCK, db() as connection:
        connection.execute("BEGIN IMMEDIATE")
        try:
            seed(connection, session)
            previous = connection.execute(
                "SELECT alert_id FROM requests WHERE session_id=? AND request_id=?",
                (session, request.request_id),
            ).fetchone()
            if previous:
                alert_id = previous[0]
            else:
                count = connection.execute(
                    "SELECT COUNT(*) FROM alerts WHERE session_id=?", (session,)
                ).fetchone()[0]
                if count >= 3:
                    raise HTTPException(status_code=409, detail="Test session already has one SOS; reset before another trial")
                alert_id = "sim-" + uuid4().hex
                sequence = connection.execute(
                    "SELECT COALESCE(MAX(sequence), 0) + 1 FROM alerts WHERE session_id=?", (session,)
                ).fetchone()[0]
                now = datetime.now(timezone.utc).isoformat()
                connection.execute(
                    "INSERT INTO alerts VALUES(?,?,?,?,?,?)",
                    (session, alert_id, "Simulated SOS received", "TEST ONLY — no real emergency dispatch. Synthetic location provided.", now, sequence),
                )
                connection.execute(
                    "INSERT INTO requests VALUES(?,?,?)", (session, request.request_id, alert_id)
                )
            connection.execute("COMMIT")
        except Exception:
            connection.execute("ROLLBACK")
            raise
    return {"acknowledged": True, "status": "simulated", "alert_id": alert_id, "session_id": session, "dispatched": False}


@app.get("/api/v1/alerts")
def alerts(session_id: str = Query(default="manual"), limit: int = Query(default=3, ge=1, le=3)):
    session = require_session(session_id)
    with DB_LOCK, db() as connection:
        connection.execute("BEGIN IMMEDIATE")
        try:
            seed(connection, session)
            rows = connection.execute(
                "SELECT id,title,detail,created_at FROM alerts WHERE session_id=? ORDER BY sequence DESC LIMIT ?",
                (session, limit),
            ).fetchall()
            connection.execute("COMMIT")
        except Exception:
            connection.execute("ROLLBACK")
            raise
    return {"session_id": session, "alerts": [dict(row) for row in rows], "count": len(rows), "simulation": True}
