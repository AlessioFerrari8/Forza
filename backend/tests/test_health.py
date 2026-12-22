from fastapi.testclient import TestClient

from app.config import APP_VERSION
from app.main import create_app
from tests.conftest import make_settings


def test_health(client):
    r = client.get("/v1/health")
    assert r.status_code == 200
    assert r.json() == {"status": "ok", "db": "ok", "version": APP_VERSION}


def test_docs_only_in_development(client):
    assert client.get("/docs").status_code == 200


def test_no_docs_in_production():
    with TestClient(create_app(make_settings(env="production"))) as c:
        assert c.get("/docs").status_code == 404
        assert c.get("/v1/health").status_code == 200
