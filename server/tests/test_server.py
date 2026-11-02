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
