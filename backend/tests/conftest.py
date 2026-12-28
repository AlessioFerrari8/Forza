"""Shared fixtures: the app on an in-memory SQLite db"""

from __future__ import annotations

from collections.abc import Iterator

import pytest
from fastapi.testclient import TestClient

from app.config import Settings
from app.main import create_app


def make_settings(**overrides) -> Settings:
    # _env_file=None: a local backend/.env must not change the tests
    base = {"database_url": "sqlite://", "off_contact": "test@example.com",
            "jwt_secret": "only-for-tests-0123456789-abcdefghijklmnop",
            # a light hash: with the real cost every test would wait
            "argon2_time_cost": 1, "argon2_memory_kib": 8192, "argon2_parallelism": 1}
    return Settings(_env_file=None, **{**base, **overrides})

@pytest.fixture
def settings() -> Settings:
    return make_settings()


@pytest.fixture
def app(settings: Settings):
    return create_app(settings)


@pytest.fixture
def client(app) -> Iterator[TestClient]:
    with TestClient(app) as c:
        yield c
