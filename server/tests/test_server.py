from fastapi.testclient import TestClient
import server.main as backend


def test_sos_alerts_reset_and_isolation(monkeypatch, tmp_path):
    monkeypatch.setattr(backend, "DB_PATH", tmp_path / "test.db")
    monkeypatch.setenv("EVACUAID_RESET_KEY", "local-test-key")
    c = TestClient(backend.app)
    assert c.get("/health").json()["status"] == "ok"
    assert len(c.get("/api/v1/alerts?session_id=D1").json()["alerts"]) == 2
    payload = {"session_id":"D1","request_id":"trial-one","latitude":14.39,"longitude":121.043,"location_source":"synthetic"}
    first = c.post("/api/v1/sos", json=payload).json()
    assert first["acknowledged"] and not first["dispatched"]
    assert c.post("/api/v1/sos", json=payload).json()["alert_id"] == first["alert_id"]
    rows = c.get("/api/v1/alerts?session_id=D1").json()["alerts"]
    assert len(rows) == 3 and rows[0]["id"] == first["alert_id"]
    assert len(c.get("/api/v1/alerts?session_id=D2").json()["alerts"]) == 2
    assert c.post("/api/v1/test/reset?session_id=D1").status_code == 403
    assert c.post("/api/v1/test/reset?session_id=D1", headers={"X-Test-Reset-Key":"local-test-key"}).status_code == 200
    assert len(c.get("/api/v1/alerts?session_id=D1").json()["alerts"]) == 2


def test_invalid_input(monkeypatch, tmp_path):
    monkeypatch.setattr(backend, "DB_PATH", tmp_path / "invalid.db")
    c = TestClient(backend.app)
    assert c.get("/api/v1/alerts?session_id=bad!").status_code == 422
    assert c.post("/api/v1/sos", json={"request_id":"x","latitude":500,"longitude":0}).status_code == 422
    assert c.get("/api/v1/alerts?limit=500").status_code == 422


def test_cache_headers_on_health_and_alert_feed(monkeypatch, tmp_path):
    monkeypatch.setattr(backend, "DB_PATH", tmp_path / "cache.db")
    c = TestClient(backend.app)
    for path in ("/health", "/api/v1/alerts?session_id=C1"):
        assert c.get(path).headers["cache-control"] == "no-store"


def test_more_than_one_distinct_sos_requires_reset(monkeypatch, tmp_path):
    monkeypatch.setattr(backend, "DB_PATH", tmp_path / "limit.db")
    monkeypatch.setenv("EVACUAID_RESET_KEY", "local-test-key")
    c = TestClient(backend.app)
    payload = {"session_id":"S1","request_id":"trial1","latitude":14.39,"longitude":121.043,"location_source":"synthetic"}
    first = c.post("/api/v1/sos", json=payload)
    assert first.status_code == 200
    assert c.post("/api/v1/sos", json={**payload, "request_id":"trial2"}).status_code == 409
    assert c.post("/api/v1/sos", json=payload).json()["alert_id"] == first.json()["alert_id"]
    assert len(c.get("/api/v1/alerts?session_id=S1").json()["alerts"]) == 3
    assert c.post("/api/v1/test/reset?session_id=S1", headers={"X-Test-Reset-Key":"local-test-key"}).status_code == 200
    assert c.post("/api/v1/sos", json={**payload, "request_id":"trial2"}).status_code == 200


def test_forbids_extra_fields_and_malformed_identifiers(monkeypatch, tmp_path):
    monkeypatch.setattr(backend, "DB_PATH", tmp_path / "extra.db")
    c = TestClient(backend.app)
    payload = {"session_id":"S1","request_id":"trial-one","latitude":14.39,"longitude":121.043,"location_source":"synthetic"}
    for change in ({"name":"private info"}, {"request_id":"   "}, {"request_id":"new/invalid"}, {"location_source":"gps"}):
        assert c.post("/api/v1/sos", json={**payload, **change}).status_code == 422


def test_rejects_missing_reset_secret(monkeypatch, tmp_path):
    monkeypatch.setattr(backend, "DB_PATH", tmp_path / "unset.db")
    monkeypatch.delenv("EVACUAID_RESET_KEY", raising=False)
    c = TestClient(backend.app)
    assert c.post("/api/v1/test/reset?session_id=S1", headers={"X-Test-Reset-Key":"abc"}).status_code == 503


def test_alert_limit_and_order(monkeypatch, tmp_path):
    monkeypatch.setattr(backend, "DB_PATH", tmp_path / "order.db")
    c = TestClient(backend.app)
    payload = {"session_id":"A2","request_id":"trial-two","latitude":14.39,"longitude":121.043,"location_source":"synthetic"}
    sos = c.post("/api/v1/sos", json=payload)
    assert sos.status_code == 200
    data = c.get("/api/v1/alerts?session_id=A2&limit=3").json()
    assert data["count"] == 3
    assert [x["id"] for x in data["alerts"]] == [sos.json()["alert_id"], "fixture-2", "fixture-1"]
    assert c.get("/api/v1/alerts?session_id=A2&limit=1").json()["count"] == 1
