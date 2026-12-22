"""Settings from env variables (prefix FORZA_) or from backend/.env."""

from __future__ import annotations

from typing import Literal

from pydantic_settings import BaseSettings, SettingsConfigDict

APP_VERSION = "0.5"


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_prefix="FORZA_",
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    # in production there is no /docs page
    env: Literal["development", "production"] = "development"
    database_url: str = "sqlite:///./forza.db"
