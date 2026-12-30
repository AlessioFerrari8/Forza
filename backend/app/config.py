"""Settings from env variables (prefix FORZA_) or from backend/.env."""

from __future__ import annotations

from typing import Literal

from pydantic import Field, SecretStr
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

    # signs the access tokens. No default: without it the server must not start
    jwt_secret: SecretStr = Field(min_length = 32)
    access_token_ttl_s: int = Field(900, ge = 60, le = 3600)
    refresh_token_ttl_days: int = Field(60, ge = 1, le = 365)

    # cost of 1 password hash: 64 MiB of memory make guessing experience
    argon2_time_cost: int = Field(3, ge = 1)
    argon2_memory_kib: int = Field(65536, ge = 8192)
    argon2_parallelism: int = Field(4, ge = 1)

    # requests per client IP on /v1/foods, in a sliding window
    rate_limit_enabled: bool = True
    # sign in, sign up and password checks: per IP and, for the login, per email too
    rate_limit_auth_requests: int = Field(10, ge = 1)
    rate_limit_auth_window_s: int = Field(60, ge = 1)
    rate_limit_lookup_requests: int = Field(60, ge = 1)
    rate_limit_lookup_window_s: int = Field(60, ge = 1)

    # records in one sync answer, and the most a phone can send in one request
    sync_page_size: int = Field(500, ge = 1, le = 5000)
    sync_max_push: int = Field(1000, ge = 1)
    # biggest request accepted: 1000 records with long notes stay well below
    max_body_bytes: int = Field(8 * 1024 * 1024, ge = 1024)

    # OFF - Open Food Facts
    off_base_url: str = "https://world.openfoodfacts.org"
    # text search is a separate service (search-a-licious): the old /cgi/search.pl is limited
    off_search_url: str = "https://search.openfoodfacts.org"
    # an email: OFF asks every app to say who is calling
    off_contact: str = ""
    off_timeout_s: float = Field(8.0, gt = 0, le = 60)
    off_cache_ttl_days: int = Field(30, ge = 1)
    off_negative_cache_ttl_hours: int = Field(24, ge = 0)

    @property
    def off_user_agent(self) -> str:
        contact = self.off_contact.strip()
        return f"Forza/{APP_VERSION} ({contact})" if contact else f"Forza/{APP_VERSION}"
