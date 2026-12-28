"""The migrations must build exactly the tables described by the models"""

from pathlib import Path

import pytest
from alembic import command
from alembic.autogenerate import compare_metadata
from alembic.config import Config
from alembic.migration import MigrationContext
from sqlalchemy import create_engine, inspect

import app.models  # noqa: F401  registers the tables
from app.db import Base

BACKEND = Path(__file__).resolve().parents[1]

@pytest.fixture
def url(tmp_path, monkeypatch) -> str:
    value = f"sqlite:///{tmp_path / 'test.db'}"
    monkeypatch.setenv("FORZA_DATABASE_URL", value)
    monkeypatch.setenv("FORZA_JWT_SECRET", "x" * 32)
    return value

def config() -> Config:
    return Config(str(BACKEND / "alembic.ini"))

def test_upgrade_matches_the_models(url):
    command.upgrade(config(), "head")
    engine = create_engine(url)
    with engine.connect() as conn:
        diff = compare_metadata(MigrationContext.configure(conn), Base.metadata)
    engine.dispose()
    assert diff == []

def test_downgrade_removes_everything(url):
    command.upgrade(config(), "head")
    command.downgrade(config(), "base")
    engine = create_engine(url)
    tables = inspect(engine).get_table_names()
    engine.dispose()
    assert tables == ["alembic_version"]


def test_tokens_can_expire_at_the_same_time(url):
    # compare_metadata doesn't see an extra UNIQUE on SQLite
    command.upgrade(config(), "head")
    engine = create_engine(url)
    unique = [c["column_names"] for c in inspect(engine).get_unique_constraints("refresh_tokens")]
    engine.dispose()
    assert unique == [["token_hash"]]
